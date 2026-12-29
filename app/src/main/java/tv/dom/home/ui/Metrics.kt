package tv.dom.home.ui

import android.graphics.Rect

/** Где что стоит на экране 1920x1080, в точках. */
class Metrics(val columns: Int, private val hasFavorites: Boolean) {
    val gap = Ui.px(if (columns == 4) 20 else 16)
    val tileW = (Ui.px(864) - gap * (columns - 1)) / columns
    val tileH = Math.round(tileW * 9 / 16f)
    val left = Ui.px(48)
    val firstLabel = Ui.px(86)
    val firstRow = Ui.px(116)
    val gridLabel = if (hasFavorites) firstRow + tileH + Ui.px(43) else firstLabel
    val gridTop = if (hasFavorites) gridLabel + Ui.px(30) else firstRow

    /** Между рядами сетки помещается рамка и название плитки в фокусе. */
    val pitch = tileH + Ui.px(34)

    fun tileX(column: Int) = left + column * (tileW + gap)
    fun gridBox(index: Int): Rect = box(tileX(index % columns), gridTop + index / columns * pitch)
    fun favBox(index: Int): Rect = box(tileX(index), firstRow)

    /** Прокрутка: ряд в фокусе встаёт на одну и ту же высоту, над ним виден предыдущий ряд. */
    fun scrollFor(index: Int, count: Int, screenH: Int): Int {
        val rows = (count + columns - 1) / columns
        val bottom = gridTop + rows * pitch + Ui.px(20)
        val rowTop = gridTop + index / columns * pitch
        return (rowTop - Ui.px(304)).coerceIn(0, maxOf(0, bottom - screenH))
    }

    private fun box(x: Int, y: Int) = Rect(x, y, x + tileW, y + tileH)
}
