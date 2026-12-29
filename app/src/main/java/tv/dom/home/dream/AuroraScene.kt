package tv.dom.home.dream

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import tv.dom.home.logic.Ridge
import tv.dom.home.logic.Sky
import kotlin.math.sin

/** Северное сияние над лесом. Здесь всегда ночь, настоящее время суток видно только на часах. */
class AuroraScene : Scene {
    private val far = RidgeLayer(830, 150, 5, 6, true, 77, bottom = 950)
    private val middle = RidgeLayer(940, 70, 4, 4, false, 80, tree = 80, gap = 13, bottom = 1070)
    private val near = RidgeLayer(1060, 80, 3, 3, false, 83, tree = 210, gap = 34)
    private val air = SkyPainter(horizon = 860f, starsEnd = 760f)
    private val curtains = listOf(
        Curtain(600f, 472f, 0f, 0.75f, intArrayOf(0x78FFBE, 0x46D2DC, 0x825AF0)),
        Curtain(472f, 384f, 2.4f, 0.5f, intArrayOf(0x5AF5C8, 0x5A96FA, 0xBE50DC)),
        Curtain(728f, 336f, 4.9f, 0.6f, intArrayOf(0x78FFBE, 0x46D2DC, 0x825AF0)),
    )

    override fun tint(sky: Sky) {
        air.tint(Sky.POLAR)
        far.tint(0xFF14304A.toInt(), 0xFF224E62.toInt())
        middle.tint(0xFF081624.toInt(), 0xFF0C2230.toInt())
        near.tint(Sky.POLAR.near, Sky.POLAR.near)
    }

    override fun draw(canvas: Canvas, time: Double) {
        air.draw(canvas, time)
        for (c in curtains) c.draw(canvas, time)
        far.draw(canvas, time * 1.5)
        middle.draw(canvas, time * 4)
        near.draw(canvas, time * 8)
    }

    /**
     * Занавес из узких полос. Соседние полосы сходятся краями, и видеоядро само сглаживает
     * переход между ними: размывать картинку не приходится.
     */
    private class Curtain(val low: Float, val tall: Float, val phase: Float, val light: Float, colors: IntArray) {
        private val corners = FloatArray((COLUMNS + 1) * 4)
        private val texture = FloatArray((COLUMNS + 1) * 4)
        private val shades = IntArray((COLUMNS + 1) * 2)
        private val triangles = ShortArray(COLUMNS * 6)
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(strip(colors), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            blendMode = BlendMode.PLUS
        }

        init {
            for (i in 0..COLUMNS) {
                texture[4 * i] = 2f
                texture[4 * i + 2] = 2f
                texture[4 * i + 3] = STRIP.toFloat()
            }
            for (i in 0 until COLUMNS) {
                val v = 2 * i
                for ((k, corner) in ORDER.withIndex()) triangles[6 * i + k] = (v + corner).toShort()
            }
        }

        fun draw(canvas: Canvas, time: Double) {
            for (i in 0..COLUMNS) {
                val x = i.toFloat() / COLUMNS
                val u = x * SkyPainter.TURN
                // Складки: полосы сдвигаются вбок, местами сгущаясь.
                val v = u + wave(u * 1.3 + time * 0.05 + phase) * 0.6f
                val y = low + wave(v * 1.1 + time * 0.07 + phase) * 104 +
                    wave(v * 2.7 - time * 0.11 + phase * 2) * 44 + wave(v * 6.1 + time * 0.17) * 14
                val patch = Ridge.smooth(0.5f + 0.5f * wave(v * 0.9 - time * 0.06 + phase * 1.7))
                val rays = 0.62f + 0.22f * wave(v * 17.0 + time * 0.5 + phase) + 0.16f * wave(v * 41.0 - time * 0.8)
                val h = tall * (0.72f + 0.28f * wave(v * 3.3 + time * 0.13 + phase))
                corners[4 * i] = x * Scene.WIDTH
                corners[4 * i + 1] = y - h
                corners[4 * i + 2] = x * Scene.WIDTH
                corners[4 * i + 3] = y
                val shade = Quads.alpha(-1, light * patch * rays)
                shades[2 * i] = shade
                shades[2 * i + 1] = shade
            }
            canvas.drawVertices(
                Canvas.VertexMode.TRIANGLES, corners.size, corners, 0, texture, 0, shades, 0,
                triangles, 0, triangles.size, paint,
            )
        }

        private fun wave(x: Double) = sin(x).toFloat()

        /** Сверху вниз: прозрачный край, верхний цвет, середина, яркая нижняя кромка. */
        private fun strip(c: IntArray): Bitmap {
            val bitmap = Bitmap.createBitmap(4, STRIP, Bitmap.Config.ARGB_8888)
            val paint = Paint()
            paint.shader = LinearGradient(
                0f, 0f, 0f, STRIP.toFloat(),
                intArrayOf(c[2], Quads.alpha(c[2], 0.28f), Quads.alpha(c[1], 0.5f), Quads.alpha(c[0], 0.95f), c[0]),
                floatArrayOf(0f, 0.35f, 0.66f, 0.9f, 1f), Shader.TileMode.CLAMP,
            )
            Canvas(bitmap).drawPaint(paint)
            return bitmap
        }
    }

    private companion object {
        const val COLUMNS = 480
        const val STRIP = 128
        val ORDER = intArrayOf(0, 1, 2, 1, 3, 2)
    }
}
