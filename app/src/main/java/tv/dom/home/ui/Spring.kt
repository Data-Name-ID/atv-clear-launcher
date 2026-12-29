package tv.dom.home.ui

import android.view.Choreographer
import tv.dom.home.logic.SpringValue

/** Плавно ведёт число к цели по кадрам экрана. Когда цель достигнута, кадры больше не запрашиваются. */
class Spring(speed: Float = SpringValue.FAST, private val apply: (Float) -> Unit) : Choreographer.FrameCallback {
    private val spring = SpringValue(speed)
    private var running = false
    private var last = 0L

    val value: Float get() = spring.value

    fun to(target: Float, animate: Boolean) {
        val frames = Choreographer.getInstance()
        if (!animate) {
            frames.removeFrameCallback(this)
            running = false
            spring.jump(target)
            apply(target)
        } else if (spring.aim(target) && !running) {
            running = true
            last = 0L
            frames.postFrameCallback(this)
        }
    }

    override fun doFrame(now: Long) {
        // Первый кадр сразу двигает картинку, иначе ответ на нажатие опоздал бы на кадр.
        val dt = if (last == 0L) FIRST_FRAME else (now - last) / 1e9f
        last = now
        running = spring.step(dt)
        if (running) Choreographer.getInstance().postFrameCallback(this)
        apply(spring.value)
    }

    private companion object {
        const val FIRST_FRAME = 1 / 60f
    }
}
