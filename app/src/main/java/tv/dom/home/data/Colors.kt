package tv.dom.home.data

import android.graphics.Bitmap
import android.graphics.Color

/** Цвет свечения: самый заметный насыщенный оттенок картинки. */
object Colors {
    private const val GRID = 24
    private const val HUES = 12

    /** Меньше этого цвета на картинке почти нет, например на чёрно-белой. */
    private const val MIN_WEIGHT = 0.3f
    const val NEUTRAL = 0xFF5A6684.toInt()

    fun vivid(source: Bitmap): Int {
        val small = Bitmap.createScaledBitmap(source, GRID, GRID, true)
        val pixels = IntArray(GRID * GRID)
        small.getPixels(pixels, 0, GRID, 0, 0, GRID, GRID)
        if (small !== source) small.recycle()
        val weight = FloatArray(HUES)
        val sum = Array(HUES) { FloatArray(3) }
        val hsv = FloatArray(3)
        for (p in pixels) {
            if (Color.alpha(p) < 128) continue
            Color.colorToHSV(p, hsv)
            val w = hsv[1] * hsv[1] * hsv[2]
            if (w < 0.05f) continue
            val bin = (hsv[0] / 360f * HUES).toInt().coerceIn(0, HUES - 1)
            weight[bin] += w
            sum[bin][0] += Color.red(p) * w
            sum[bin][1] += Color.green(p) * w
            sum[bin][2] += Color.blue(p) * w
        }
        val best = weight.indices.maxByOrNull { weight[it] } ?: return NEUTRAL
        val w = weight[best]
        if (w < MIN_WEIGHT) return NEUTRAL
        Color.colorToHSV(Color.rgb((sum[best][0] / w).toInt(), (sum[best][1] / w).toInt(), (sum[best][2] / w).toInt()), hsv)
        hsv[1] = hsv[1].coerceIn(0.45f, 0.85f)
        hsv[2] = hsv[2].coerceIn(0.65f, 0.9f)
        return Color.HSVToColor(hsv)
    }
}
