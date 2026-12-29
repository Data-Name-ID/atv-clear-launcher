package tv.dom.home.logic

enum class Section { TOP, FAV, GRID }
enum class Dir { LEFT, RIGHT, UP, DOWN }
data class Pos(val section: Section, val index: Int)

/**
 * Куда ведёт стрелка. Влево и вправо фокус не покидает свой ряд, а на краю остаётся на месте.
 * [favFirst] это первая видимая плитка избранного: столбцы считаются от неё.
 */
data class GridNav(val top: Int, val fav: Int, val grid: Int, val columns: Int, val favFirst: Int = 0) {

    /** Первая плитка избранного, без избранного первая плитка сетки, без плиток кнопка сверху. */
    fun home(): Pos = when {
        fav > 0 -> Pos(Section.FAV, 0)
        grid > 0 -> Pos(Section.GRID, 0)
        else -> Pos(Section.TOP, 0)
    }

    /** Ближайшая существующая позиция, если список стал короче. */
    fun clamp(p: Pos): Pos = when (p.section) {
        Section.TOP -> Pos(Section.TOP, p.index.coerceIn(0, top - 1))
        Section.FAV -> if (fav > 0) Pos(Section.FAV, p.index.coerceIn(0, fav - 1)) else home()
        Section.GRID -> if (grid > 0) Pos(Section.GRID, p.index.coerceIn(0, grid - 1)) else home()
    }

    fun column(p: Pos): Int = when (p.section) {
        Section.TOP -> 0
        Section.FAV -> (p.index - favFirst).coerceIn(0, columns - 1)
        Section.GRID -> p.index % columns
    }

    /** Вверх из плиток ведёт на открытую вкладку [tab], вниз из шапки возвращает в столбец [lastColumn]. */
    fun move(p: Pos, dir: Dir, tab: Int = 0, lastColumn: Int = 0): Pos = when (p.section) {
        Section.TOP -> when (dir) {
            Dir.LEFT -> p.copy(index = maxOf(0, p.index - 1))
            Dir.RIGHT -> p.copy(index = minOf(top - 1, p.index + 1))
            Dir.UP -> p
            Dir.DOWN -> if (fav > 0) favAt(lastColumn) else if (grid > 0) gridAt(0, lastColumn) else p
        }
        Section.FAV -> when (dir) {
            Dir.LEFT -> p.copy(index = maxOf(0, p.index - 1))
            Dir.RIGHT -> p.copy(index = minOf(fav - 1, p.index + 1))
            Dir.UP -> Pos(Section.TOP, tab.coerceIn(0, top - 1))
            Dir.DOWN -> if (grid > 0) gridAt(0, column(p)) else p
        }
        Section.GRID -> {
            val row = p.index / columns
            val col = p.index % columns
            when (dir) {
                Dir.LEFT -> if (col > 0) p.copy(index = p.index - 1) else p
                Dir.RIGHT -> if (col < columns - 1 && p.index < grid - 1) p.copy(index = p.index + 1) else p
                Dir.UP -> when {
                    row > 0 -> p.copy(index = p.index - columns)
                    fav > 0 -> favAt(col)
                    else -> Pos(Section.TOP, tab.coerceIn(0, top - 1))
                }
                Dir.DOWN -> if ((row + 1) * columns < grid) gridAt(row + 1, col) else p
            }
        }
    }

    private fun favAt(col: Int) = Pos(Section.FAV, minOf(favFirst + col, fav - 1))
    private fun gridAt(row: Int, col: Int) = Pos(Section.GRID, minOf(row * columns + col, grid - 1))

    companion object {
        /** Сдвигает окно избранного ровно настолько, чтобы [index] был виден целиком. */
        fun favWindow(first: Int, index: Int, count: Int, columns: Int): Int {
            val last = maxOf(0, count - columns)
            val moved = if (index < first) index else if (index >= first + columns) index - columns + 1 else first
            return moved.coerceIn(0, last)
        }
    }
}
