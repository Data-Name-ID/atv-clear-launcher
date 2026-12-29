package tv.dom.home.dream

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import tv.dom.home.logic.Sky
import tv.dom.home.logic.Sky.Companion.mix
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Небо со звёздами, солнцем и луной. Всё, что меняется раз в минуту, готовит [tint]. */
class SkyPainter(
    /** Небо рисуется до этой линии, дальше его закрывает земля. */
    private val horizon: Float,
    /** К этой линии звёзды гаснут. */
    private val starsEnd: Float,
    private val starLight: Float = 1f,
    private val meteors: Boolean = true,
    private val sunRadius: Float = 44f,
    private val sunBase: Float = 0f,
    private val sunStep: Float = 15f,
    private val moonRadius: Float = 46f,
    private val moonBase: Float = 0f,
    private val moonRise: Float = 370f,
) {
    private lateinit var sky: Sky
    private val back = Paint().apply { isDither = true }
    private val sunHalo = Paint().apply { isDither = true }
    private val moonHalo = Paint().apply { isDither = true }
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var moon: Bitmap? = null
    private var sunColor = 0
    private val sunShown get() = sky.sun > -6

    var sunX = 0f; private set
    var sunY = 0f; private set
    var moonX = 0f; private set
    private var moonY = 0f

    private val random = Random(7)
    private val stars = FloatArray(STARS * 6)
    private val dots = Quads(STARS, Quads.dotSprite())
    private val trail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.6f
        shader = LinearGradient(0f, 0f, -190f, -77f, 0xFFEBF2FF.toInt(), 0x00EBF2FF, Shader.TileMode.CLAMP)
    }

    init {
        for (i in 0 until STARS) {
            val s = 6 * i
            stars[s] = random.nextFloat() * Scene.WIDTH
            stars[s + 1] = random.nextFloat().pow(1.35f) * 760
            stars[s + 2] = 1f + random.nextFloat().pow(5) * 2f
            stars[s + 3] = (0.25f + random.nextFloat() * 0.75f) * (1 - (stars[s + 1] / starsEnd).coerceAtMost(1f).pow(3)) * starLight
            stars[s + 4] = 0.3f + random.nextFloat() * 1.1f
            stars[s + 5] = random.nextFloat() * TURN
        }
    }

    fun tint(next: Sky) {
        sky = next
        back.shader = LinearGradient(0f, 0f, 0f, horizon, intArrayOf(sky.top, sky.middle, sky.haze),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        sunX = sky.sunX * Scene.WIDTH
        sunY = sunBase - sky.sun * sunStep
        moonX = sky.moonX * Scene.WIDTH
        moonY = moonBase - moonRise * sky.moonHeight
        val low = (1 - sky.sun / 14).coerceIn(0f, 1f)
        sunColor = mix(0xFFFAE8, 0xFFB068, low)
        sunHalo.shader = glow(sunX, sunY, sunRadius * 13, mix(0xFFF4D6, 0xFF965A, low), 0.55f)
        moonHalo.shader = glow(moonX, moonY, moonRadius * 9, 0x96B9F0, 0.3f * sky.moonAlpha)
        if (moon == null) moon = moonDisc()
    }

    fun draw(canvas: Canvas, time: Double) {
        canvas.drawRect(0f, 0f, Scene.WIDTH.toFloat(), horizon, back)
        if (sky.stars > 0) {
            for (i in 0 until STARS) {
                val s = 6 * i
                val light = sky.stars * stars[s + 3] * (0.72f + 0.28f * sin(time * stars[s + 4] + stars[s + 5]).toFloat())
                dots.dot(i, stars[s], stars[s + 1], stars[s + 2], Quads.alpha(STAR, light))
            }
            dots.draw(canvas)
        }
        if (meteors && sky.stars > 0.5f) meteor(canvas, time)
        if (sunShown) drawSun(canvas)
        if (sky.moonAlpha > 0) drawMoon(canvas)
    }

    /** Раз в [METEOR_EVERY] секунд пролетает падающая звезда, каждый раз в другом месте. */
    private fun meteor(canvas: Canvas, time: Double) {
        val number = (time / METEOR_EVERY).toLong()
        val t = ((time - number * METEOR_EVERY) / 0.9).toFloat()
        if (t > 1) return
        random.setSeed(number * 91 + 5)
        val x = 300 + random.nextFloat() * 1200 + t * 420
        val y = 60 + random.nextFloat() * 200 + t * 170
        trail.alpha = (sin(PI * t) * 255).toInt()
        canvas.save()
        canvas.translate(x, y)
        canvas.drawLine(0f, 0f, -190f, -77f, trail)
        canvas.restore()
    }

    private fun drawSun(canvas: Canvas) {
        square(canvas, sunX, sunY, sunRadius * 13, sunHalo)
        disc.color = sunColor
        canvas.drawCircle(sunX, sunY, sunRadius, disc)
    }

    private fun drawMoon(canvas: Canvas) {
        square(canvas, moonX, moonY, moonRadius * 9, moonHalo)
        disc.color = Quads.alpha(-1, sky.moonAlpha)
        moon?.let { canvas.drawBitmap(it, moonX - it.width / 2f, moonY - it.height / 2f, disc) }
    }

    private fun square(canvas: Canvas, x: Float, y: Float, r: Float, paint: Paint) =
        canvas.drawRect(x - r, y - r, x + r, minOf(y + r, horizon), paint)

    /** Диск с настоящей фазой: освещённая часть это полукруг плюс или минус половина эллипса. */
    private fun moonDisc(): Bitmap {
        val r = moonRadius
        val size = (2 * r + 4).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.translate(size / 2f, size / 2f)
        canvas.rotate(-20f)
        ink.color = 0x297891BE
        canvas.drawCircle(0f, 0f, r, ink)
        val waxing = sky.moonPhase < 0.5f
        val edge = cos(TURN * sky.moonPhase)
        val rx = abs(edge) * r
        val lit = Path()
        lit.addArc(RectF(-r, -r, r, r), -90f, if (waxing) 180f else -180f)
        val bulge = if (waxing == edge > 0) -180f else 180f
        lit.arcTo(RectF(-rx, -r, rx, r), 90f, bulge)
        lit.close()
        ink.color = 0xFFE8EEFC.toInt()
        canvas.drawPath(lit, ink)
        canvas.clipPath(lit)
        ink.color = 0x339EB0D4
        for ((x, y, s) in SEAS) canvas.drawCircle(x * r, y * r, s * r, ink)
        return bitmap
    }

    companion object {
        const val TURN = (2 * PI).toFloat()
        private const val STARS = 430
        private const val STAR = 0xDFE8FF
        private const val METEOR_EVERY = 19
        private val SEAS = listOf(
            Triple(-0.3f, -0.3f, 0.3f), Triple(0.25f, -0.42f, 0.2f), Triple(0.34f, 0.12f, 0.26f),
            Triple(-0.12f, 0.38f, 0.22f), Triple(-0.52f, 0.16f, 0.16f),
        )

        /** Мягкий свет, который плавно сходит на нет к краю. */
        fun glow(x: Float, y: Float, r: Float, color: Int, alpha: Float) = RadialGradient(
            x, y, r,
            IntArray(7) { Quads.alpha(color, alpha * (1 - it / 6f).pow(2.2f)) },
            FloatArray(7) { it / 6f }, Shader.TileMode.CLAMP,
        )
    }
}
