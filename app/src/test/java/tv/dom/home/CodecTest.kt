package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.data.*

class CodecTest {
    private val prefs = Prefs(
        columns = 5, glow = false, animations = false, clock = ClockFormat.H12, favorites = listOf("a.b", "c.d"),
        order = listOf("c.d", "a.b", "e"), hidden = mapOf("e" to 123L), shown = setOf("x"),
        opened = mapOf("a.b" to 7L), vpn = mapOf("a.b" to true, "c.d" to false), hintSeen = true,
    )

    @Test fun `настройки читаются такими, какими записаны`() {
        assertEquals(prefs, PrefsCodec.decode(PrefsCodec.encode(prefs)))
        assertEquals(Prefs(), PrefsCodec.decode(PrefsCodec.encode(Prefs())))
        val empty = Prefs(favorites = emptyList())
        assertEquals(empty, PrefsCodec.decode(PrefsCodec.encode(empty)))
    }

    @Test fun `любой оборванный файл отвергается`() {
        val text = PrefsCodec.encode(prefs).trimEnd()
        for (n in 0 until text.length) assertNull("длина $n", PrefsCodec.decode(text.substring(0, n)))
    }

    @Test fun `мусор и недопустимые значения отвергаются`() {
        val good = PrefsCodec.encode(prefs)
        assertNull(PrefsCodec.decode("\u0000\u0001\u0002"))
        assertNull(PrefsCodec.decode(good.replace("columns=5", "columns=99")))
        assertNull(PrefsCodec.decode(good.replace("columns=5", "columns=x")))
        assertNull(PrefsCodec.decode(good.replace("clock=H12", "clock=?")))
        assertNull(PrefsCodec.decode(good.replace("hidden=e:123", "hidden=e")))
        assertNull(PrefsCodec.decode(good.replace("glow=false", "glow")))
    }

    @Test fun `список приложений переживает табуляцию в названии и повреждение`() {
        val app = AppEntry("p", "p.Main", "Имя\tс\nпереносом", 5, 4, true, -12345)
        val text = AppListCodec.encode(listOf(app))
        assertEquals(listOf(app.copy(label = "Имя с переносом")), AppListCodec.decode(text))
        assertTrue(AppListCodec.decode(text.dropLast(5)).isEmpty())
        assertTrue(AppListCodec.decode("").isEmpty())
        assertTrue(AppListCodec.decode(text.replace("-12345", "цвет")).isEmpty())
    }

    @Test fun `файл другой версии сохраняет известные настройки`() {
        val good = PrefsCodec.encode(prefs)
        assertEquals(prefs.copy(hintSeen = false), PrefsCodec.decode(good.replace("hintSeen=true\n", "")))
        val old = good.lines().filterNot { it.startsWith("vpn") }.joinToString("\n")
        assertEquals(prefs.copy(vpn = emptyMap()), PrefsCodec.decode(old))
        assertEquals(prefs, PrefsCodec.decode(good.replace("glow=", "old=1\nglow=")))
    }
}
