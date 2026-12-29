package tv.dom.home.dream

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import tv.dom.home.logic.Ridge
import tv.dom.home.logic.Sky
import java.util.Random
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Город у воды. Вечером в окнах загорается и гаснет свет, всё это отражается в воде. */
class CityScene : Scene {
    private class House(val row: Int, val x: Float, val width: Float, val height: Float, val roof: Float, val shade: Float) {
        val top get() = SHORE - height
        val paint = Paint()
        val hasRoof get() = roof > 0.62f && row < 2
        val hasMast get() = roof > 0.82f && row < 2
    }

    private class Window(
        val x: Float, val y: Float, val width: Float, val height: Float, val color: Int,
        /** Порог: окна с меньшим числом светятся и поздно ночью. */
        val eager: Float,
        val period: Float, val shift: Float, val light: Float,
    )

    private val houses = listOf(
        row(0, 3, 90, 400, 60, 120), row(1, 8, 70, 470, 70, 150), row(2, 15, 40, 240, 90, 210),
    )
    private val windows: List<List<Window>> = Random(99).let { random -> houses.map { windowsOf(it, random) } }
    private val lights = Quads.solidSprite().let { solid -> windows.map { Quads(it.size, solid) } }
    private val beacons = houses[1].filter { it.hasMast }
    private val beaconQuads = Quads(beacons.size, Quads.glowSprite())
    private val air = SkyPainter(
        horizon = SHORE, starsEnd = 480f, starLight = 0.55f, meteors = false, sunRadius = 40f, sunBase = SHORE - 120,
        sunStep = 13f, moonRadius = 42f, moonBase = 440f, moonRise = 300f,
    )
    private val snow = Snow()
    private var snows = false
    private var night = 0f
    private var awake = 1f
    private val cityGlow = Paint().apply { isDither = true }
    private val depth = Paint().apply { isDither = true }
    private val bank = Paint()

    // Берег рисуется в отдельный слой и показывается дважды: прямо и отражением.
    private val shore = RenderNode("shore").apply {
        setPosition(0, 0, Scene.WIDTH, SHORE.toInt())
        setUseCompositingLayer(true, null)
    }
    private val mirror = RenderNode("mirror").apply {
        setPosition(0, SHORE.toInt(), Scene.WIDTH, Scene.HEIGHT)
        clipToBounds = true
    }
    private val ripple = RuntimeShader(RIPPLE)

    override fun tint(sky: Sky) {
        snows = sky.snow
        air.tint(sky)
        night = Ridge.smooth((3 - sky.sun) / 8)
        awake = when {
            sky.hour < 6 -> 0.21f
            sky.hour > 22.5f -> 0.41f
            else -> 0.75f
        }
        for (row in houses) for (h in row) {
            h.paint.color = Sky.mix(sky.atDepth(DEPTHS[h.row]), sky.haze, 0.02f + 0.12f * h.shade * (1 - h.row * 0.4f))
        }
        cityGlow.shader = SkyPainter.glow(1150f, SHORE, 760f, 0xFFAA6E, 0.26f * night)
        depth.shader = LinearGradient(0f, SHORE, 0f, Scene.HEIGHT.toFloat(),
            Quads.alpha(sky.near, 0.28f), Quads.alpha(sky.near, 0.86f), Shader.TileMode.CLAMP)
        bank.color = sky.near
    }

    override fun draw(canvas: Canvas, time: Double) {
        val w = Scene.WIDTH.toFloat()
        drawShore(shore.beginRecording(), time)
        shore.endRecording()

        ripple.setFloatUniform("phase", (time * 1.5 % SkyPainter.TURN).toFloat(), (time * 0.8 % SkyPainter.TURN).toFloat())
        mirror.setRenderEffect(RenderEffect.createRuntimeShaderEffect(ripple, "city"))
        val flipped = mirror.beginRecording()
        flipped.scale(1f, -1 / SQUASH)
        flipped.translate(0f, -SHORE)
        flipped.drawRenderNode(shore)
        mirror.endRecording()

        canvas.drawRenderNode(shore)
        canvas.drawRenderNode(mirror)
        canvas.drawRect(0f, SHORE, w, Scene.HEIGHT.toFloat(), depth)
        canvas.drawRect(0f, SHORE - 3, w, SHORE + 2, bank)
        if (snows) snow.draw(canvas, time)
    }

    private fun drawShore(canvas: Canvas, time: Double) {
        air.draw(canvas, time)
        if (night > 0) canvas.drawRect(390f, 0f, Scene.WIDTH.toFloat(), SHORE, cityGlow)
        for ((i, row) in houses.withIndex()) {
            for (h in row) {
                canvas.drawRect(h.x, h.top, h.x + h.width, SHORE, h.paint)
                if (h.hasRoof) canvas.drawRect(h.x + h.width * 0.28f, h.top - 18, h.x + h.width * 0.72f, h.top, h.paint)
                if (h.hasMast) canvas.drawRect(h.x + h.width / 2 - 2, h.top - 74, h.x + h.width / 2 + 2, h.top - 14, h.paint)
            }
            if (night > 0) drawWindows(canvas, i, time)
        }
        if (night > 0) {
            for ((i, h) in beacons.withIndex()) {
                val pulse = (0.5f + 0.5f * sin(time * 1.7 + h.shade * 9).toFloat()).pow(3)
                beaconQuads.dot(i, h.x + h.width / 2, h.top - 76, 24f, Quads.alpha(0xFF3C32, 0.9f * pulse * night))
            }
            beaconQuads.draw(canvas)
        }
    }

    private fun drawWindows(canvas: Canvas, row: Int, time: Double) {
        val list = windows[row]
        for (i in list.indices) {
            val o = list[i]
            val light = if (o.eager > awake) 0f else o.light * night * glow(((time + o.shift) % o.period / o.period).toFloat())
            lights[row].put(i, o.x, o.y, o.x + o.width, o.y + o.height, Quads.alpha(o.color, light))
        }
        lights[row].draw(canvas)
    }

    /** Свет в окне за один круг: загорается, горит, гаснет, немного темно. */
    private fun glow(c: Float) = when {
        c < 0.04f -> c / 0.04f
        c < 0.82f -> 1f
        c < 0.86f -> (0.86f - c) / 0.04f
        else -> 0f
    }

    private companion object {
        const val SHORE = 760f
        const val SQUASH = 1.75f
        val DEPTHS = floatArrayOf(0.34f, 0.62f, 0.9f)

        /** Рябь: каждая строка отражения сдвинута вбок, чем ближе, тем сильнее. */
        const val RIPPLE = """
            uniform shader city;
            uniform float2 phase;
            half4 main(float2 p) {
                float near = p.y / 320.0;
                float shift = sin(p.y * 0.21 + phase.x) * (1.0 + near * 9.0) + sin(p.y * 0.063 - phase.y) * (1.0 + near * 12.0);
                return city.eval(float2(clamp(p.x + shift, 1.0, 1919.0), p.y));
            }
        """

        fun row(index: Int, seed: Long, low: Int, high: Int, narrow: Int, wide: Int): List<House> = buildList {
            val random = Random(seed)
            var x = -20f
            while (x < Scene.WIDTH + 20) {
                val w = narrow + random.nextFloat() * (wide - narrow)
                // Самые высокие дома стоят вместе, правее середины.
                val centre = exp(-((x - 1180) / 520).pow(2))
                val h = low + (high - low) * (0.25f * random.nextFloat() + 0.75f * random.nextFloat() * (0.35f + 0.65f * centre))
                add(House(index, x, w, h, random.nextFloat(), random.nextFloat()))
                x += w + if (random.nextFloat() < 0.25f) random.nextFloat() * 26 else 0f
            }
        }

        fun windowsOf(row: List<House>, random: Random): List<Window> = buildList {
            for (h in row) {
                if (h.row == 0) continue
                val stepX = if (h.row == 1) 13 else 17
                val stepY = if (h.row == 1) 19 else 25
                val warm = random.nextFloat() < 0.72f
                var y = h.top + 20
                while (y < SHORE - 14) {
                    var x = h.x + 10
                    while (x < h.x + h.width - stepX) {
                        if (random.nextFloat() < 0.42f) {
                            val color = if (!warm) 0xBED8FF
                                else 0xFF0000 or (196 + random.nextInt(36) shl 8) or (118 + random.nextInt(51))
                            val light = (0.45f + random.nextFloat() * 0.55f) * if (h.row == 1) 0.75f else 1f
                            add(Window(x, y, stepX * 0.46f, stepY * 0.42f, color, random.nextFloat(),
                                20 + random.nextFloat() * 90, random.nextFloat() * 500, light))
                        }
                        x += stepX
                    }
                    y += stepY
                }
            }
        }
    }
}
