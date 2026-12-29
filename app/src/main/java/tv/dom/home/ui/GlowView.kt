package tv.dom.home.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import java.nio.ByteBuffer
import java.util.Random
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

/**
 * Мягкое пятно цвета приложения за плиткой в фокусе. Маска одна на все цвета, в неё заранее подмешан
 * шум: без него на почти чёрном фоне видны ступени градиента.
 */
class GlowView(context: Context) : View(context) {
    private var mask: Bitmap? = null
    private var prepared = false
    private val paint = Paint().apply { color = 0 }
    private val x = Spring { translationX = it }
    private val y = Spring { translationY = it }
    private var fade: ValueAnimator? = null
    private var target = 0

    /** Готовит маску в фоне, если свечение включено и её ещё нет. */
    fun prepare() {
        if (prepared || visibility != VISIBLE) return
        prepared = true
        thread(name = "glow") {
            val ready = buildMask()
            post {
                mask = ready
                invalidate()
            }
        }
    }

    fun moveTo(centerX: Int, centerY: Int, color: Int, animate: Boolean) {
        x.to(centerX - WIDTH / 2f, animate)
        y.to(centerY - HEIGHT / 2f, animate)
        val next = (color and 0xFFFFFF) or (STRENGTH shl 24)
        if (next == target) return
        target = next
        fade?.cancel()
        if (!animate) {
            tint(next)
            return
        }
        val from = if (paint.color ushr 24 == 0) next and 0xFFFFFF else paint.color
        fade = ValueAnimator.ofArgb(from, next).apply {
            duration = FADE_MS
            addUpdateListener { tint(it.animatedValue as Int) }
            start()
        }
    }

    private fun tint(color: Int) {
        paint.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        mask?.let { canvas.drawBitmap(it, 0f, 0f, paint) }
    }

    companion object {
        const val WIDTH = 1200
        const val HEIGHT = 760
        private const val STRENGTH = 0x70
        private const val FADE_MS = 260L
        private const val NOISE = 6f

        /** Около миллиона точек, поэтому считается в фоне. */
        private fun buildMask(): Bitmap {
            val bytes = ByteArray(WIDTH * HEIGHT)
            val random = Random(1)
            val noise = FloatArray(4096) { (random.nextFloat() - random.nextFloat()) * NOISE }
            for (py in 0 until HEIGHT) {
                val dy = (py + 0.5f) / HEIGHT * 2 - 1
                var seed = random.nextInt(4096)
                for (px in 0 until WIDTH) {
                    val dx = (px + 0.5f) / WIDTH * 2 - 1
                    val f = 1 - dx * dx - dy * dy
                    if (f <= 0) continue
                    val a = 255 * f * f
                    seed = (seed * 5 + 1237) and 4095
                    bytes[py * WIDTH + px] = max(0f, min(255f, a + noise[seed] * min(1f, a / 12))).toInt().toByte()
                }
            }
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ALPHA_8)
            bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
            return bitmap
        }
    }
}
