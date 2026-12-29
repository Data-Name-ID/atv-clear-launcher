package tv.dom.home.dream

import android.graphics.Canvas
import tv.dom.home.logic.Sky

/** Горы в дымке и лес, медленно плывут мимо. */
class MountainScene : Scene {
    private class Plan(val layer: RidgeLayer, val depth: Float, val speed: Double)

    private val plans = listOf(
        Plan(RidgeLayer(610, 260, 4, 6, true, 21, bottom = 720), 0.1f, 1.2),
        Plan(RidgeLayer(710, 210, 5, 6, true, 35, bottom = 830), 0.3f, 2.4),
        Plan(RidgeLayer(800, 150, 6, 5, false, 48, bottom = 920), 0.52f, 4.0),
        Plan(RidgeLayer(905, 110, 5, 4, false, 53, tree = 44, gap = 9, bottom = 1070), 0.78f, 7.0),
        Plan(RidgeLayer(1035, 90, 4, 3, false, 67, tree = 150, gap = 26), 1f, 12.0),
    )
    private val air = SkyPainter(horizon = 700f, starsEnd = 620f, sunBase = 600f, moonBase = 520f)
    private val snow = Snow()
    private var snows = false

    override fun tint(sky: Sky) {
        snows = sky.snow
        air.tint(sky)
        for (p in plans) {
            val color = sky.atDepth(p.depth)
            p.layer.tint(color, if (p.depth == 1f) color else Sky.mix(color, sky.haze, 0.62f * (1 - p.depth * 0.55f)))
        }
    }

    override fun draw(canvas: Canvas, time: Double) {
        air.draw(canvas, time)
        for ((i, p) in plans.withIndex()) p.layer.draw(canvas, time * p.speed + i * 300)
        if (snows) snow.draw(canvas, time)
    }
}
