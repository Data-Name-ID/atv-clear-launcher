package tv.dom.home

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import tv.dom.home.data.AppEntry
import tv.dom.home.data.Repository
import tv.dom.home.logic.Dir
import tv.dom.home.logic.MoveSession
import tv.dom.home.logic.TileOrder
import tv.dom.home.system.NetworkWatcher
import tv.dom.home.system.VpnController
import tv.dom.home.ui.Board
import tv.dom.home.ui.Notice
import tv.dom.home.ui.OkKey
import tv.dom.home.ui.Panel
import tv.dom.home.ui.Tab
import tv.dom.home.ui.TopButton
import tv.dom.home.ui.Ui

class HomeActivity : Activity(), Repository.Listener {
    private lateinit var repository: Repository
    private lateinit var board: Board
    private lateinit var network: NetworkWatcher
    private lateinit var vpn: VpnController
    private lateinit var panel: Panel
    private lateinit var menu: TileMenu
    private lateinit var settings: LauncherSettings
    private lateinit var notice: Notice
    private var moving: MoveSession? = null
    private val ok = OkKey()
    private var backDown = false
    private var onScreen = false

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = board.top.showTime(repository.prefs.clock)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Полей ввода здесь нет: стрелки идут сразу в «Дом», минуя клавиатуру.
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        repository = (application as DomApp).repository
        board = Board(this, repository::requestArt)
        vpn = VpnController(this, { network.vpnNow() }, board.top::showVpn) { toast(getString(R.string.vpn_failed)) }
        network = NetworkWatcher(this) { link, look, connected ->
            board.top.showLink(link, look)
            vpn.onState(connected)
        }
        panel = Panel(this) { open -> board.setCovered(if (open) Ui.px(Panel.WIDTH_DP) else 0) }
        menu = TileMenu(this, repository, panel, ::open, ::toast, ::startMove, ::showSettings)
        settings = LauncherSettings(this, repository, panel, ::chooseHome)
        notice = Notice(this)
        repository.listener = this
        render(state?.getString(FOCUS), if (state?.getBoolean(ALL_APPS) == true) Tab.ALL else Tab.MAIN)
        setContentView(FrameLayout(this).apply {
            addView(board)
            addView(notice, Notice.params())
            addView(panel, FrameLayout.LayoutParams(Ui.px(Panel.WIDTH_DP), MATCH_PARENT, Gravity.END))
        })
        // Всё, что не нужно первому кадру, делается после него.
        board.post {
            repository.refresh()
            Looper.myQueue().addIdleHandler { panel.prepare(); false }
            board.prepareGlow()
        }
    }

    override fun onStart() {
        super.onStart()
        onScreen = true
        repository.onScreen = true
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        registerReceiver(timeReceiver, filter)
        board.top.showTime(repository.prefs.clock)
        network.start()
        showSettingsHint()
    }

    /** Один раз при первом запуске: иначе о настройках лаунчера не догадаться. */
    private fun showSettingsHint() {
        if (repository.prefs.hintSeen) return
        repository.update { copy(hintSeen = true) }
        notice.show(getString(R.string.settings_hint), HINT_MS)
    }

    override fun onResume() {
        super.onResume()
        board.visibility = View.VISIBLE
        // Команда Happ на миг перекрывает экран и сюда же возвращает: пока VPN не готов, статус остаётся.
        if (!vpn.isWaiting) board.hideLaunch()
    }

    override fun onStop() {
        super.onStop()
        onScreen = false
        repository.onScreen = false
        unregisterReceiver(timeReceiver)
        network.stop()
        cancelLaunch()
        ok.reset()
        backDown = false
        finishMove(save = false)
        repository.trimArt(board.tileWidth)
    }

    /** Кнопка Home: закрыть всё, что открыто поверх плиток. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        cancelLaunch()
        ok.reset()
        panel.close()
        finishMove(save = false)
        // Окно в фокусе, значит Home нажали в самом «Доме». Из приложения возвращаемся туда, откуда его открыли.
        if (board.tab != Tab.MAIN && hasWindowFocus()) goHome()
    }

    override fun onDestroy() {
        vpn.release()
        if (repository.listener === this) repository.listener = null
        super.onDestroy()
    }

    /** Если система выгрузит лаунчер из памяти, фокус всё равно вернётся на то же приложение. */
    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        board.focusedPkg?.let { out.putString(FOCUS, it) }
        out.putBoolean(ALL_APPS, board.tab == Tab.ALL)
    }

    private fun render(focusPkg: String? = board.focusedPkg, tab: Tab = board.tab) {
        val prefs = repository.prefs
        Ui.animations = prefs.animations
        board.setGlow(prefs.glow)
        board.top.showTime(prefs.clock)
        board.setHappInstalled(repository.app(TileOrder.HAPP) != null)
        val switched = board.showTab(tab)
        val apps = repository.apps
        val main = tab == Tab.MAIN
        board.show(
            if (main) TileOrder.arrange(apps, prefs) else TileOrder.arrangeAll(apps),
            apps.associateBy { it.pkg }, prefs.columns, focusPkg,
            slide = onScreen && !switched,
            withAdd = main && apps.isNotEmpty(),
            marked = if (main) emptySet() else apps.filter { TileOrder.onMain(it, prefs) }.mapTo(HashSet()) { it.pkg },
        )
    }

    /** Фокус остаётся на вкладке: вниз от неё начинаются плитки. true, если вкладка сменилась. */
    private fun openTab(next: Tab): Boolean {
        if (next == board.tab) return false
        render(null, next)
        return true
    }

    private fun goHome() {
        val switched = openTab(Tab.MAIN)
        board.focus(board.nav.home(), Ui.animations && !switched)
    }

    override fun onContent() {
        // Пока плитка в руках, список приложений изменился: расстановка устарела.
        // Начатое нажатие OK относилось к ней, а не к плитке под фокусом.
        if (moving != null) {
            ok.reset()
            finishMove(save = false)
        } else render()
        panel.refresh()
    }

    override fun onArt(pkg: String, bitmap: Bitmap) =
        board.setArt(pkg, bitmap, repository.app(pkg)?.color ?: 0)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (ok.handle(event, ::click, ::longClick)) return true
        if (event.keyCode == KeyEvent.KEYCODE_MENU) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) menuKey()
            return true
        }
        val dir = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> Dir.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> Dir.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> Dir.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Dir.DOWN
            KeyEvent.KEYCODE_BACK -> {
                // Отпускание без своего нажатия осталось от закрывшегося приложения.
                val ours = backDown
                backDown = event.action == KeyEvent.ACTION_DOWN
                if (ours && event.action == KeyEvent.ACTION_UP && !event.isCanceled) back()
                return true
            }
            else -> return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN) arrow(dir, held = event.repeatCount > 0)
        return true
    }

    private fun arrow(dir: Dir, held: Boolean) {
        val session = moving
        when {
            panel.isOpen -> panel.move(dir, held)
            session == null -> board.move(dir)
            session.move(dir) -> showMoving(session)
        }
    }

    private fun back() = when {
        cancelLaunch() -> Unit // «Назад» отменяет запуск, который ждёт VPN.
        panel.isOpen -> panel.back()
        moving != null -> finishMove(save = false)
        else -> goHome()
    }

    private fun click() {
        cancelLaunch()
        if (panel.isOpen) return panel.click()
        if (moving != null) return finishMove(save = true)
        when (board.focusedButton) {
            TopButton.MAIN -> openTab(Tab.MAIN)
            TopButton.ALL -> openTab(Tab.ALL)
            TopButton.VPN -> vpn.press()
            TopButton.NETWORK -> open(Intent(Settings.ACTION_WIFI_SETTINGS), getString(R.string.wifi))
            TopButton.SETTINGS -> open(Intent(Settings.ACTION_SETTINGS), getString(R.string.settings))
            null -> if (board.addFocused) settings.showApps() else board.focusedPkg?.let(repository::app)?.let(::launch)
        }
    }

    private fun longClick() {
        cancelLaunch()
        if (panel.isOpen || moving != null) return
        when (board.focusedButton) {
            TopButton.VPN -> repository.app(TileOrder.HAPP)?.let(::launch)
            TopButton.SETTINGS -> showSettings()
            TopButton.MAIN, TopButton.ALL, TopButton.NETWORK -> Unit
            null -> showTileMenu()
        }
    }

    private fun showSettings() {
        notice.hide()
        settings.show()
    }

    private fun showTileMenu() {
        if (board.addFocused) return settings.showApps()
        board.focusedPkg?.let(repository::app)?.let { menu.show(it, onMain = board.tab == Tab.MAIN) }
    }

    /** Menu открывает то же, что и долгое OK, а открытую панель закрывает. */
    private fun menuKey() {
        ok.reset()
        if (panel.isOpen) panel.close() else longClick()
    }

    private fun startMove(app: AppEntry) {
        if (board.arrangement.find(app.pkg) == null) return
        val session = MoveSession(board.arrangement, app.pkg, repository.prefs.columns, board.favFirst)
        moving = session
        board.setMoving(true)
        notice.hold(getString(R.string.move_hint))
        showMoving(session)
    }

    private fun showMoving(session: MoveSession) =
        board.show(session.now, repository.apps.associateBy { it.pkg }, repository.prefs.columns, session.pkg, slide = true)

    private fun finishMove(save: Boolean) {
        val session = moving ?: return
        moving = null
        board.setMoving(false)
        notice.hide()
        val next = if (save) TileOrder.commit(session.now, repository.prefs) else repository.prefs
        // Без изменений в настройках экран сам не обновится, поэтому показываем прежнюю расстановку явно.
        if (next == repository.prefs) render(session.pkg) else repository.update { next }
    }

    /** Если для приложения выбран VPN, сначала переключает его и открывает приложение по факту переключения. */
    private fun launch(app: AppEntry) {
        val on = repository.prefs.vpn[app.pkg]
        if (on == null || !TileOrder.canSetVpn(app.pkg, repository.apps)) return start(app)
        vpn.ensure(on, {
            board.clearLaunchNote()
            start(app)
        }) {
            board.hideLaunch()
            toast(getString(if (on) R.string.vpn_not_on else R.string.vpn_not_off, app.label))
        }
        if (vpn.isWaiting) board.showLaunch(app.pkg, getString(if (on) R.string.launch_vpn_on else R.string.launch_vpn_off))
    }

    /** true, если запуск ждал VPN. Само переключение VPN доводится до конца. */
    private fun cancelLaunch(): Boolean {
        board.hideLaunch()
        return vpn.forget()
    }

    private fun start(app: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .setComponent(ComponentName(app.pkg, app.activity))
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (open(intent, app.label)) repository.update { TileOrder.markOpened(app, this) }
        else board.hideLaunch()
    }

    /** Системный экран выбора полупрозрачный: плитки под ним мешали бы читать. */
    private fun chooseHome() {
        if (open(Intent(Settings.ACTION_HOME_SETTINGS), getString(R.string.home_app))) board.visibility = View.INVISIBLE
    }

    /** Системные страницы открываются в задаче «Дома», чтобы «Назад» возвращал сюда, а не в корень настроек. */
    private fun open(intent: Intent, title: String): Boolean = try {
        startActivity(intent)
        true
    } catch (e: RuntimeException) {
        Log.w("Dom", "Не открыть $title", e)
        toast(getString(R.string.cannot_open, title))
        false
    }

    /** Плашка видна только в самом «Доме». Если на экране уже другое приложение, остаётся системное сообщение. */
    private fun toast(text: String) =
        if (onScreen) notice.show(text) else Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val FOCUS = "focus"
        const val ALL_APPS = "all"
        const val HINT_MS = 10_000L
    }
}
