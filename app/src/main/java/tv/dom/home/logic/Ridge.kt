package tv.dom.home.logic

import java.util.Random

/** Линия гор. Концы сходятся, поэтому хребет можно двигать по кругу без шва. */
object Ridge {
    const val WIDTH = 2880

    /** Высоты от 0 до 1. [peaks] вершин на всю длину, [sharp] даёт острые гребни вместо пологих холмов. */
    fun heights(peaks: Int, octaves: Int, sharp: Boolean, random: Random): FloatArray {
        val out = FloatArray(WIDTH)
        var strength = 1f
        for (octave in 0 until octaves) {
            val n = peaks shl octave
            val nodes = FloatArray(n) { random.nextFloat() }
            for (x in 0 until WIDTH) {
                val p = x.toFloat() / WIDTH * n
                val i = p.toInt()
                val t = smooth(p - i)
                val v = nodes[i % n] + (nodes[(i + 1) % n] - nodes[i % n]) * t
                out[x] += strength * if (sharp) 1 - Math.abs(2 * v - 1) else v
            }
            strength *= if (sharp) 0.46f else 0.42f
        }
        val low = out.min()
        val span = out.max() - low
        for (x in out.indices) out[x] = (out[x] - low) / span
        return out
    }

    fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
}
