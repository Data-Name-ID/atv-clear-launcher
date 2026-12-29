package tv.dom.home.logic

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Число на пружине без перелёта. Считается по точной формуле, поэтому путь не зависит от частоты кадров,
 * а при новой цели на ходу скорость сохраняется. Чем больше [speed], тем быстрее движение.
 */
class SpringValue(private val speed: Float = FAST) {
    var value = 0f
        private set
    private var target = 0f
    private var velocity = 0f

    /** false, если число уже стоит на этой цели. */
    fun aim(to: Float): Boolean {
        target = to
        return value != to || velocity != 0f
    }

    fun jump(to: Float) {
        target = to
        value = to
        velocity = 0f
    }

    /** Продвигает число на [dt] секунд. false, когда оно встало точно на цель. */
    fun step(dt: Float): Boolean {
        val a = value - target
        val b = velocity + speed * a
        val e = exp(-speed * dt)
        value = target + (a + b * dt) * e
        velocity = (b - speed * (a + b * dt)) * e
        if (abs(value - target) >= NEAR || abs(velocity) >= SLOW) return true
        jump(target)
        return false
    }

    companion object {
        val FAST = sqrt(700f)
        /** Для листания: страница проходит весь экран, и глаз должен успеть за ней. */
        const val PAGE = 14f
        private const val NEAR = 0.375f
        private const val SLOW = 23f
    }
}
