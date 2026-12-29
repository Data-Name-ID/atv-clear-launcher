package tv.dom.home.logic

/** Режим перемещения: стрелки двигают одну плитку, результат записывается только по OK. */
class MoveSession(start: Arrangement, val pkg: String, private val columns: Int, favFirst: Int) {
    var now: Arrangement = start
        private set
    var favFirst: Int = favFirst
        private set

    val pos: Pos get() = checkNotNull(now.find(pkg))

    /** true, если плитка сдвинулась. */
    fun move(dir: Dir): Boolean {
        val before = now
        val p = pos
        now = if (p.section == Section.FAV) moveInFavorites(p, dir) else moveInGrid(p, dir)
        val f = now.fav.indexOf(pkg)
        favFirst = GridNav.favWindow(favFirst, if (f >= 0) f else favFirst, now.fav.size, columns)
        return now != before
    }

    private fun moveInFavorites(p: Pos, dir: Dir): Arrangement =
        if (dir == Dir.DOWN) Arrangement(now.fav - pkg, now.grid.insert(p.index - favFirst))
        else now.copy(fav = now.fav.shift(p, dir))

    private fun moveInGrid(p: Pos, dir: Dir): Arrangement =
        if (dir == Dir.UP && p.index < columns) Arrangement(now.fav.insert(favFirst + p.index), now.grid - pkg)
        else now.copy(grid = now.grid.shift(p, dir))

    /** Внутри своего ряда или сетки плитка идёт туда же, куда пошёл бы фокус. */
    private fun List<String>.shift(from: Pos, dir: Dir): List<String> {
        val to = GridNav(1, now.fav.size, now.grid.size, columns, favFirst).move(from, dir)
        return if (to.section != from.section) this else toMutableList().apply { add(to.index, removeAt(from.index)) }
    }

    private fun List<String>.insert(at: Int): List<String> =
        toMutableList().apply { add(at.coerceIn(0, size), pkg) }
}
