package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.logic.SpringValue

class SpringValueTest {
    private fun SpringValue.run(dt: Float = 1 / 60f): Int {
        var n = 0
        while (step(dt)) assertTrue("не остановилась", ++n < 10_000)
        return n
    }

    @Test fun `приходит точно к цели без перелёта`() {
        val s = SpringValue()
        assertTrue(s.aim(440f))
        var before = s.value
        while (s.step(1 / 60f)) {
            assertTrue(s.value > before && s.value < 440.4f)
            before = s.value
        }
        assertEquals(440f, s.value, 0f)
        assertFalse(s.aim(440f))
    }

    @Test fun `путь не зависит от частоты кадров`() {
        val a = SpringValue().apply { aim(100f) }
        val b = SpringValue().apply { aim(100f) }
        repeat(6) { a.step(1 / 60f) }
        repeat(3) { b.step(1 / 30f) }
        assertEquals(a.value, b.value, 0.05f)
    }

    @Test fun `новая цель на ходу и мгновенный переход`() {
        val s = SpringValue()
        s.aim(500f)
        repeat(4) { s.step(1 / 60f) }
        s.aim(-200f)
        s.run()
        assertEquals(-200f, s.value, 0f)
        s.aim(900f)
        s.step(1 / 60f)
        s.jump(10f)
        assertFalse(s.step(1 / 60f))
        assertEquals(10f, s.value, 0f)
    }

    @Test fun `долгая задержка кадра не раскачивает`() {
        val s = SpringValue().apply { aim(300f) }
        s.step(2f)
        assertEquals(300f, s.value, 0.5f)
    }

    @Test fun `страница листается медленнее и тоже встаёт точно`() {
        val fast = SpringValue().apply { aim(1920f) }
        val page = SpringValue(SpringValue.PAGE).apply { aim(1920f) }
        repeat(6) { fast.step(1 / 60f); page.step(1 / 60f) }
        assertTrue(page.value < fast.value)
        page.run()
        assertEquals(1920f, page.value, 0f)
    }
}
