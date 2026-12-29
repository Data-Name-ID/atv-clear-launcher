package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.logic.*
import tv.dom.home.logic.Dir.*

class MoveSessionTest {
    private val start = Arrangement(listOf("f1", "f2"), listOf("a", "b", "c", "d", "e", "g"))

    @Test fun `по горизонтали плитка не покидает ряд`() {
        val m = MoveSession(start, "d", 4, 0)
        assertFalse(m.move(RIGHT))
        assertTrue(m.move(LEFT))
        assertEquals(listOf("a", "b", "d", "c", "e", "g"), m.now.grid)
    }

    @Test fun `между сеткой и избранным в обе стороны`() {
        val m = MoveSession(start, "b", 4, 0)
        assertTrue(m.move(UP))
        assertEquals(Arrangement(listOf("f1", "b", "f2"), listOf("a", "c", "d", "e", "g")), m.now)
        assertFalse(m.move(UP))
        assertTrue(m.move(DOWN))
        assertEquals(start, m.now)
    }

    @Test fun `вниз в неполный ряд`() {
        val m = MoveSession(start, "d", 4, 0)
        assertTrue(m.move(DOWN))
        assertEquals(listOf("a", "b", "c", "e", "g", "d"), m.now.grid)
        assertFalse(m.move(DOWN))
    }

    @Test fun `первая плитка в пустом избранном`() {
        val m = MoveSession(Arrangement(emptyList(), listOf("a", "b")), "b", 4, 0)
        assertTrue(m.move(UP))
        assertEquals(Arrangement(listOf("b"), listOf("a")), m.now)
    }

    @Test fun `никакие стрелки не теряют и не удваивают плитки`() {
        val all = (start.fav + start.grid).sorted()
        val random = java.util.Random(1)
        for (pkg in all) {
            val m = MoveSession(start, pkg, 4, 0)
            repeat(300) {
                m.move(Dir.entries[random.nextInt(4)])
                assertEquals(all, (m.now.fav + m.now.grid).sorted())
                assertTrue(m.pos.index >= 0)
            }
        }
    }

    @Test fun `в прокрученном избранном плитка встаёт в свой столбец`() {
        val six = Arrangement(listOf("1", "2", "3", "4", "5", "6"), listOf("a", "b"))
        val m = MoveSession(six, "b", 4, 2)
        assertTrue(m.move(UP))
        assertEquals(listOf("1", "2", "3", "b", "4", "5", "6"), m.now.fav)
        assertTrue(m.move(DOWN))
        assertEquals(six, m.now)
    }
}
