package tv.dom.home.dream

import android.graphics.Canvas
import java.util.Random
import kotlin.math.pow
import kotlin.math.sin

/** Снег. Место снежинки зависит только от времени, поэтому хранить полёт не нужно. */
class Snow {
    private class Flake(random: Random) {
        val near = random.nextFloat().pow(1.8f)
        val x = random.nextFloat() * Scene.WIDTH
        val y = random.nextFloat() * Scene.HEIGHT
        val size = 1.6f + near * 3.6f
        val fall = 24 + near * 62
        val sway = 14 + random.nextFloat() * 34
        val speed = 0.2f + random.nextFloat() * 0.5f
        val phase = random.nextFloat() * SkyPainter.TURN
        val color = Quads.alpha(0xEEF4FF, 0.24f + near * 0.42f)
    }

    private val flakes = Random(11).let { random -> Array(190) { Flake(random) } }
    private val quads = Quads(flakes.size, Quads.dotSprite())

    fun draw(canvas: Canvas, time: Double) {
        for (i in flakes.indices) {
            val f = flakes[i]
            val y = ((f.y + f.fall * time) % (Scene.HEIGHT + 20)).toFloat() - 10
            val x = (f.x + time * 7 + sin(time * f.speed + f.phase) * f.sway).mod(Scene.WIDTH.toDouble()).toFloat()
            quads.dot(i, x, y, f.size, f.color)
        }
        quads.draw(canvas)
    }
}
