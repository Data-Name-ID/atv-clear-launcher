package tv.dom.home.dream

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import tv.dom.home.logic.Sky
import tv.dom.home.logic.Sky.Companion.mix
import java.util.Random
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** Море, острова вдали и дорожка света от солнца или луны. */
class SeaScene : Scene {
    private val random = Random(31)

    /** Блик дорожки: [down] от горизонта до низа экрана, [side] от середины дорожки. */
    private inner class Glint {
        val down = random.nextFloat().pow(1.5f)
        val side = (random.nextFloat() + random.nextFloat() + random.nextFloat()) / 1.5f - 1
        val speed = 0.6f + random.nextFloat() * 2.2f
        val phase = random.nextFloat() * SkyPainter.TURN
        val half = (5 + down * 58 * random.nextFloat() + down * 12) / 2 + 1
        val thick = (1.4f + down * 4.5f) / 2 + 0.5f
        val light = (0.9f - 0.45f * down) * (1 - abs(side) * 0.75f)
        val y = HORIZON + 4 + down * (Scene.HEIGHT - HORIZON)
        val offset = side * (42 + down * 330)
    }

    private inner class Wave {
        val down = random.nextFloat().pow(1.4f)
        val x = random.nextFloat() * Scene.WIDTH
        val phase = random.nextFloat() * SkyPainter.TURN
        val speed = 0.2f + random.nextFloat() * 0.5f
        val y = HORIZON + 5 + down * (Scene.HEIGHT - HORIZON)
        val half = 10 + down * 95
    }

    private val glints = Array(620) { Glint() }
    private val waves = Array(240) { Wave() }
    private val dash = Quads.dashSprite()
    private val glintQuads = Quads(glints.size, dash)
    private val waveQuads = Quads(waves.size, dash)
    private val far = RidgeLayer(646, 92, 3, 5, false, 12, bottom = HORIZON)
    private val close = RidgeLayer(662, 64, 4, 5, false, 90, bottom = HORIZON)
    private val air = SkyPainter(
        horizon = HORIZON.toFloat(), starsEnd = HORIZON.toFloat(), sunRadius = 62f, sunBase = HORIZON - 30f,
        sunStep = 17f, moonRadius = 58f, moonBase = HORIZON - 90f, moonRise = 380f,
    )
    private val water = Paint().apply { isDither = true }
    private var haze = 0
    private var pathX = 0f
    private var pathColor = 0
    private var pathLight = 0f

    override val clockOnRight get() = pathX < Scene.WIDTH / 2

    override fun tint(sky: Sky) {
        air.tint(sky)
        haze = sky.haze
        far.tint(mix(sky.haze, sky.middle, 0.45f), mix(sky.haze, sky.middle, 0.2f))
        close.tint(mix(sky.haze, sky.middle, 0.9f), mix(sky.haze, sky.middle, 0.6f))
        water.shader = LinearGradient(
            0f, HORIZON.toFloat(), 0f, Scene.HEIGHT.toFloat(),
            intArrayOf(mix(sky.haze, sky.middle, 0.45f), mix(sky.middle, sky.top, 0.45f), mix(sky.top, sky.near, 0.62f)),
            floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP,
        )
        val day = sky.sun > -3
        pathX = if (day) air.sunX else air.moonX
        pathColor = if (day) mix(0xFFF8E1, 0xFFB06E, (1 - sky.sun / 14).coerceIn(0f, 1f)) else 0xCDDEFF
        pathLight = if (day) ((sky.sun + 3) / 4).coerceIn(0f, 1f) else sky.moonAlpha
    }

    override fun draw(canvas: Canvas, time: Double) {
        air.draw(canvas, time)
        far.draw(canvas, time * 1.5 + 500)
        close.draw(canvas, time * 2.6)
        canvas.drawRect(0f, HORIZON.toFloat(), Scene.WIDTH.toFloat(), Scene.HEIGHT.toFloat(), water)
        for (i in waves.indices) {
            val w = waves[i]
            val x = ((w.x + time * (3 + w.down * 12)) % (Scene.WIDTH + 400)).toFloat() - 200
            val light = 0.1f * (0.5f + 0.5f * sin(time * w.speed + w.phase).toFloat())
            val thick = 1 + w.down * 1.5f
            waveQuads.put(i, x - w.half, w.y - thick, x + w.half, w.y + thick, Quads.alpha(haze, light))
        }
        waveQuads.draw(canvas)
        for (i in glints.indices) {
            val g = glints[i]
            val light = (0.5f + 0.5f * sin(time * g.speed + g.phase).toFloat()).pow(2.5f)
            val x = pathX + g.offset + sin(time * 0.5 + g.phase).toFloat() * 7
            glintQuads.put(i, x - g.half, g.y - g.thick, x + g.half, g.y + g.thick, Quads.alpha(pathColor, pathLight * light * g.light))
        }
        glintQuads.draw(canvas)
    }

    private companion object {
        const val HORIZON = 640
    }
}
