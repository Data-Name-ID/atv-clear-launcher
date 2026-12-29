package tv.dom.home.data

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import tv.dom.home.logic.TileOrder
import java.io.File
import java.util.concurrent.Executors

/** Приложения, картинки и настройки. Живёт весь процесс, меняется только из главного потока. */
class Repository(context: Context) {
    interface Listener {
        /** Изменился список приложений или настройки. */
        fun onContent()
        fun onArt(pkg: String, bitmap: Bitmap)
    }

    private val main = Handler(Looper.getMainLooper())
    private val disk = Executors.newSingleThreadExecutor()
    private val decoder = Executors.newFixedThreadPool(2)
    private val source = AppSource(context)
    private val art = ArtStore(context)
    private val prefsFile = TextFile(File(context.filesDir, "prefs.txt"))
    private val appsFile = TextFile(File(context.filesDir, "apps.txt"))
    private val reload = Runnable { load() }
    private val writeApps = Runnable {
        val text = AppListCodec.encode(apps)
        disk.execute { appsFile.write(text) }
    }
    /** Ширина плитки, которая нужна сейчас. */
    @Volatile private var artWidth = 0

    var listener: Listener? = null
    /** «Дом» на экране. Когда его не видно, система может выгрузить процесс в любой момент, и запись не ждёт. */
    var onScreen = false
        set(value) {
            field = value
            if (!value && main.hasCallbacks(writeApps)) saveApps()
        }
    var prefs: Prefs = prefsFile.read()?.let(PrefsCodec::decode) ?: Prefs()
        private set
    var apps: List<AppEntry> = appsFile.read()?.let(AppListCodec::decode) ?: emptyList()
        private set

    fun app(pkg: String): AppEntry? = apps.firstOrNull { it.pkg == pkg }

    /** Меняет настройки, какими они стали к этой минуте, а не какими их помнит вызывающий. */
    fun update(change: Prefs.() -> Prefs) {
        val next = prefs.change()
        if (next == prefs) return
        prefs = next
        val text = PrefsCodec.encode(next)
        disk.execute { prefsFile.write(text) }
        listener?.onContent()
    }

    /** Перечитать приложения. Серия обновлений подряд сводится к одному запросу. */
    fun refresh(delayMs: Long = 0) {
        main.removeCallbacks(reload)
        main.postDelayed(reload, delayMs)
    }

    private fun load() = disk.execute {
        val fresh = source.load() ?: return@execute
        main.post { accept(fresh) }
    }

    private fun accept(fresh: List<AppEntry>) {
        val old = apps.associateBy { it.pkg }
        // Цвет считается вместе с картинкой, до её обновления остаётся прежний.
        val merged = fresh.map { it.copy(color = old[it.pkg]?.color ?: 0) }
        val adopted = TileOrder.adopt(merged, prefs)
        if (merged == apps && adopted == prefs) return
        apps = merged
        saveApps()
        if (adopted == prefs) listener?.onContent() else update { adopted }
    }

    /** Картинка придёт в [Listener.onArt]: из кэша, а если её там нет, будет нарисована. */
    fun requestArt(app: AppEntry, width: Int, height: Int) {
        artWidth = width
        // Пока запрос ждал очереди, размер плиток мог смениться: такая картинка уже не нужна.
        decoder.execute { if (width == artWidth) loadArt(app, width, height) }
    }

    private fun loadArt(app: AppEntry, width: Int, height: Int) {
        val cached = art.cached(app, width)
        if (cached != null && app.color != 0) {
            main.post { listener?.onArt(app.pkg, cached) }
        } else art.render(app, width, height) { bitmap, color ->
            main.post {
                setColor(app.pkg, color)
                listener?.onArt(app.pkg, bitmap)
            }
        }
    }

    fun trimArt(width: Int) {
        val now = apps
        if (now.isNotEmpty()) disk.execute { art.trim(now, width) }
    }

    private fun setColor(pkg: String, color: Int) {
        if (app(pkg)?.color == color) return
        apps = apps.map { if (it.pkg == pkg) it.copy(color = color) else it }
        saveApps()
    }

    /** При первом запуске цвета приходят один за другим: вся серия записывается один раз. */
    private fun saveApps() {
        main.removeCallbacks(writeApps)
        if (onScreen) main.postDelayed(writeApps, SAVE_DELAY_MS) else writeApps.run()
    }

    private companion object {
        const val SAVE_DELAY_MS = 500L
    }
}
