package tv.dom.home.dream

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import tv.dom.home.logic.Ridge
import java.util.Random
import kotlin.math.max

/**
 * Один хребет или лес. Очертания рисуются один раз маской, а цвет накладывается при выводе:
 * так смена времени суток не требует перерисовки.
 */
class RidgeLayer(
    base: Int, height: Int, peaks: Int, octaves: Int, sharp: Boolean, seed: Long,
    tree: Int = 0, gap: Int = 0,
    /** Ниже этой линии слой закрыт следующим. */
    bottom: Int = Scene.HEIGHT,
) {
    private val top = base - height - tree - 6
    private val size = bottom - top
    private val mask = Bitmap.createBitmap(Ridge.WIDTH, size, Bitmap.Config.ALPHA_8)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { isDither = true }

    init {
        val random = Random(seed)
        val line = Ridge.heights(peaks, octaves, sharp, random)
        val canvas = Canvas(mask)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = Ridge.WIDTH.toFloat()
        fun y(x: Int) = base - line[x % Ridge.WIDTH] * height - top
        val path = Path()
        path.moveTo(0f, size.toFloat())
        for (x in 0..Ridge.WIDTH) path.lineTo(x.toFloat(), y(x))
        path.lineTo(w, size.toFloat())
        canvas.drawPath(path, ink)
        if (tree > 0) {
            // Деревья стоят рощами, между ними просветы.
            val groves = Ridge.heights(9, 3, false, random)
            var x = 0f
            while (x < w) {
                val thick = groves[x.toInt()]
                if (thick > 0.28f || random.nextFloat() > 0.75f) {
                    val h = tree * (0.42f + 0.58f * random.nextFloat()) * (0.55f + 0.45f * thick)
                    fir(path, h, random)
                    val foot = y(x.toInt()) + 5
                    // Дерево на краю нужно с обеих сторон, иначе по шву его разрежет.
                    for (shift in SEAM) {
                        canvas.save()
                        canvas.translate(x + shift * w, foot)
                        canvas.drawPath(path, ink)
                        canvas.restore()
                    }
                }
                x += gap * (0.5f + random.nextFloat())
            }
        }
        mask.prepareToDraw()
    }

    fun tint(upper: Int, lower: Int) {
        paint.shader = LinearGradient(0f, 0f, 0f, size.toFloat(), upper, lower, Shader.TileMode.CLAMP)
    }

    fun draw(canvas: Canvas, shift: Double) {
        val x = -(shift % Ridge.WIDTH).toFloat()
        part(canvas, x)
        if (x + Ridge.WIDTH < Scene.WIDTH) part(canvas, x + Ridge.WIDTH)
    }

    private fun part(canvas: Canvas, x: Float) {
        canvas.save()
        canvas.translate(x, top.toFloat())
        canvas.drawBitmap(mask, 0f, 0f, paint)
        canvas.restore()
    }

    /** Ель с корнем в нуле. */
    private fun fir(path: Path, h: Float, random: Random) {
        val w = h * 0.21f
        val tiers = max(4, (h / 11).toInt())
        fun wide(t: Float) = w * Math.pow(t.toDouble(), 0.8).toFloat() * (0.85f + random.nextFloat() * 0.3f)
        path.rewind()
        path.moveTo(0f, -h)
        for (i in 1..tiers) {
            val t = i.toFloat() / tiers
            val tip = wide(t)
            path.lineTo(tip, h * (t - 1))
            path.lineTo(tip * 0.5f, h * (t - 1) - h / tiers * 0.18f)
        }
        path.lineTo(w * 0.12f, 30f)
        path.lineTo(-w * 0.12f, 30f)
        for (i in tiers downTo 1) {
            val t = i.toFloat() / tiers
            val tip = wide(t)
            path.lineTo(-tip * 0.5f, h * (t - 1) - h / tiers * 0.18f)
            path.lineTo(-tip, h * (t - 1))
        }
        path.close()
    }

    private companion object {
        val SEAM = intArrayOf(-1, 0, 1)
    }
}
