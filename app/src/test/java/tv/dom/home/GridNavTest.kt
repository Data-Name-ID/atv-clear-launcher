package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.logic.*
import tv.dom.home.logic.Dir.*
import tv.dom.home.logic.Section.*

class GridNavTest {
    @Test fun `из любой позиции любая стрелка ведёт на существующее место`() {
        for (top in 2..3) for (columns in 4..6) for (fav in 0..8) for (grid in 0..14) for (first in 0..maxOf(0, fav - columns)) {
            val nav = GridNav(top, fav, grid, columns, first)
            val all = (0 until top).map { Pos(TOP, it) } + (0 until fav).map { Pos(FAV, it) } + (0 until grid).map { Pos(GRID, it) }
            for (p in all) for (d in Dir.entries) for (last in 0 until columns) {
                val to = nav.move(p, d, 2, last)
                assertTrue("$nav $p $d -> $to", to in all)
                if (d == LEFT || d == RIGHT) {
                    assertEquals(p.section, to.section)
                    if (p.section == GRID) assertEquals(p.index / columns, to.index / columns)
                }
            }
        }
    }

    @Test fun `до каждой плитки можно дойти стрелками`() {
        for (fav in 0..6) for (grid in 0..11) {
            val nav = GridNav(3, fav, grid, 4)
            val seen = hashSetOf(nav.home())
            val queue = ArrayDeque(seen)
            while (queue.isNotEmpty()) {
                val p = queue.removeFirst()
                val here = nav.copy(favFirst = if (p.section == FAV) GridNav.favWindow(0, p.index, fav, 4) else 0)
                for (d in Dir.entries) here.move(p, d).let { if (seen.add(it)) queue.add(it) }
            }
            assertEquals("избранных $fav, в сетке $grid", 3 + fav + grid, seen.size)
        }
    }

    @Test fun `вниз в неполный ряд ведёт на его последнюю плитку`() {
        assertEquals(Pos(GRID, 5), GridNav(3, 2, 6, 4).move(Pos(GRID, 3), DOWN))
        assertEquals(Pos(GRID, 5), GridNav(3, 2, 6, 4).move(Pos(GRID, 5), DOWN))
        assertEquals(Pos(FAV, 1), GridNav(3, 2, 6, 4).move(Pos(GRID, 3), UP))
    }

    @Test fun `столбец считается от видимого края избранного`() {
        val nav = GridNav(3, 8, 8, 4, favFirst = 3)
        assertEquals(Pos(GRID, 2), nav.move(Pos(FAV, 5), DOWN))
        assertEquals(Pos(FAV, 5), nav.move(Pos(GRID, 2), UP))
    }

    @Test fun `возврат из шапки в тот же столбец`() {
        val nav = GridNav(3, 4, 4, 4)
        assertEquals(Pos(TOP, 2), nav.move(Pos(FAV, 1), UP, tab = 2))
        assertEquals(Pos(FAV, 1), nav.move(Pos(TOP, 2), DOWN, lastColumn = 1))
    }

    @Test fun `окно избранного сдвигается только при выходе за край`() {
        assertEquals(0, GridNav.favWindow(0, 3, 8, 4))
        assertEquals(1, GridNav.favWindow(0, 4, 8, 4))
        assertEquals(2, GridNav.favWindow(2, 3, 8, 4))
        assertEquals(1, GridNav.favWindow(2, 1, 8, 4))
        assertEquals(0, GridNav.favWindow(3, 1, 2, 4))
    }

    @Test fun `после сокращения списка фокус на ближайшей плитке`() {
        assertEquals(Pos(GRID, 2), GridNav(3, 0, 3, 4).clamp(Pos(GRID, 7)))
        assertEquals(Pos(GRID, 0), GridNav(3, 0, 3, 4).clamp(Pos(FAV, 1)))
        assertEquals(Pos(TOP, 0), GridNav(3, 0, 0, 4).clamp(Pos(GRID, 1)))
    }
}
