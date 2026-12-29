package tv.dom.home.dream

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.TextSwitcher
import tv.dom.home.logic.Sky
import tv.dom.home.ui.Ui
import java.time.LocalDateTime
import java.util.Random
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.sin

/** Экран заставки: картина и часы поверх неё. Появляется плавно из чёрного, когда картина готова. */
@SuppressLint("ViewConstructor")
class DreamScreen(
    context: Context,
    make: () -> Scene,
    /** Анимации включены в настройках «Дома». Без них картина стоит и обновляется раз в минуту. */
    private val moving: Boolean,
    private val now: () -> LocalDateTime = LocalDateTime::now,
) : FrameLayout(context) {
    private var scene: Scene? = null
    private var running = true
    private var oddFrame = false

    /** Каждый раз картина начинается с другого места. */
    private var time = Random().nextInt(3600).toDouble()
    private var lastFrame = 0L

    private val picture = object : View(context) {
        override fun onDraw(canvas: Canvas) {
            scene?.draw(canvas, time)
        }
    }
    private val clock = TextSwitcher(context)
    private val date = Ui.line(context, 21f, Ui.regular, 0xD9FFFFFF.toInt())
    private val words = LinearLayout(context)

    private val frames = object : Choreographer.FrameCallback {
        override fun doFrame(nanos: Long) {
            if (!running) return
            Choreographer.getInstance().postFrameCallback(this)
            // Всё движется медленно: 30 кадров в секунду хватает, а стик меньше греется.
            oddFrame = !oddFrame
            if (oddFrame) return
            if (lastFrame != 0L) time += ((nanos - lastFrame) / 1e9).coerceAtMost(0.1)
            lastFrame = nanos
            drift()
            picture.invalidate()
        }
    }

    init {
        setBackgroundColor(BLACK)
        picture.alpha = 0f
        words.alpha = 0f
        addView(picture, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        words.orientation = LinearLayout.VERTICAL
        // Текст с тенью рисуется один раз, дальше двигается готовый слой.
        words.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        words.setPadding(Ui.px(24), Ui.px(24), Ui.px(24), Ui.px(24))
        clock.setFactory {
            Ui.line(context, 92f, Ui.medium, Ui.TEXT).also {
                it.fontFeatureSettings = "tnum"
                shade(it)
                it.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            }
        }
        if (moving) {
            clock.inAnimation = fade(0f, 1f)
            clock.outAnimation = fade(1f, 0f)
        }
        shade(date)
        words.clipToPadding = false
        words.clipChildren = false
        clock.clipChildren = false
        words.addView(clock, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        words.addView(date, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = Ui.px(4)
            leftMargin = Ui.px(4)
        })
        thread(name = "dream") {
            val ready = make()
            ready.tint(Sky.at(now()))
            post { if (running) show(ready) }
        }
    }

    /** Новая минута. */
    fun update(time: String, day: String) {
        val shown = (clock.currentView as TextView).text
        if (shown.isEmpty()) clock.setCurrentText(time) else if (shown.toString() != time) clock.setText(time)
        date.text = day
        scene?.tint(Sky.at(now()))
        picture.invalidate()
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frames)
        scene = null
    }

    private fun show(ready: Scene) {
        scene = ready
        // Сторона выбирается один раз: на ходу часы не перескакивают.
        val side = if (ready.clockOnRight) Gravity.END else Gravity.START
        date.gravity = side
        words.gravity = side
        addView(words, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or side).apply {
            setMargins(Ui.px(20), 0, Ui.px(24), Ui.px(6))
        })
        for (v in listOf(picture, words)) {
            if (moving) v.animate().alpha(1f).duration = APPEAR_MS else v.alpha = 1f
        }
        if (moving) Choreographer.getInstance().postFrameCallback(frames)
    }

    /** Часы плывут на несколько точек за минуты: глазу незаметно, а экран не выгорает. */
    private fun drift() {
        words.translationX = (sin(time / 71) * DRIFT).toFloat()
        words.translationY = (cos(time / 53) * DRIFT).toFloat()
    }

    private fun shade(view: TextView) = view.setShadowLayer(24f, 0f, 0f, 0x73000000)

    private fun fade(from: Float, to: Float): Animation = AlphaAnimation(from, to).apply { duration = CHANGE_MS }

    private companion object {
        const val BLACK = 0xFF000000.toInt()
        const val APPEAR_MS = 1400L
        const val CHANGE_MS = 700L
        const val DRIFT = 10
    }
}
