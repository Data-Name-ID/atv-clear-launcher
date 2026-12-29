package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.dream.Scene
import tv.dom.home.logic.Ridge
import tv.dom.home.logic.Sky
import java.time.LocalDateTime
import java.util.Random
import kotlin.math.abs

class SkyTest {
    private fun at(month: Int, day: Int, hour: Int, minute: Int = 0) = Sky.at(LocalDateTime.of(2026, month, day, hour, minute))

    @Test fun `зимой в пять вечера темно, летом светло`() {
        assertTrue(at(12, 29, 17).sun < -5)
        assertTrue(at(6, 21, 17).sun > 25)
        assertEquals(0f, at(12, 29, 12).stars, 0f)
        assertEquals(1f, at(12, 29, 23).stars, 0f)
    }

    @Test fun `цвета меняются без скачков весь год`() {
        for (month in 1..12) {
            var last: Sky? = null
            for (m in 0 until 1440) {
                val sky = at(month, 15, m / 60, m % 60)
                last?.let { for (shift in listOf(0, 8, 16)) {
                    fun part(c: Int) = c shr shift and 0xFF
                    assertTrue(abs(part(sky.haze) - part(it.haze)) <= 6 && abs(part(sky.top) - part(it.top)) <= 6)
                } }
                assertTrue(sky.moonX.isFinite() && sky.moonHeight >= -0.001f)
                last = sky
            }
        }
    }

    @Test fun `фаза луны совпадает с настоящей`() {
        // Новолуние 12 августа 2026 (солнечное затмение), полнолуние 28 августа 2026 (лунное затмение).
        val new = at(8, 12, 18).moonPhase
        assertTrue(new < 0.03f || new > 0.97f)
        assertEquals(0.5f, at(8, 28, 4).moonPhase, 0.03f)
    }

    @Test fun `снег только в холодные месяцы`() {
        assertTrue(at(12, 29, 12).snow && at(2, 1, 12).snow)
        assertFalse(at(7, 1, 12).snow)
    }

    @Test fun `хребет сходится на краях`() {
        for (sharp in listOf(true, false)) {
            val h = Ridge.heights(5, 6, sharp, Random(1))
            assertEquals(0f, h.min(), 0.0001f)
            assertEquals(1f, h.max(), 0.0001f)
            val steepest = (1 until h.size).maxOf { abs(h[it] - h[it - 1]) }
            assertTrue(abs(h.first() - h.last()) <= steepest)
        }
    }

    @Test fun `картина не повторяется два раза подряд, а выпадают все`() {
        val random = Random(1)
        var last = -1
        val seen = HashSet<Int>()
        repeat(200) {
            val next = Scene.pick(4, last, random)
            assertTrue(next in 0..3 && next != last)
            seen += next
            last = next
        }
        assertEquals(4, seen.size)
    }
}
