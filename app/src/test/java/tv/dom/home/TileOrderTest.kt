package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.data.AppEntry
import tv.dom.home.data.Prefs
import tv.dom.home.logic.*

class TileOrderTest {
    private fun app(pkg: String, installed: Long = 1, updated: Long = 1) =
        AppEntry(pkg, "$pkg.Main", pkg, updated, installed, false)

    private val apps = listOf("a", "b", "c", "d").map { app(it) }
    private val prefs = Prefs(favorites = listOf("c"), order = listOf("d", "b", "a", "c"))

    @Test fun `избранное отдельно, сетка по сохранённому порядку`() {
        assertEquals(Arrangement(listOf("c"), listOf("d", "b", "a")), TileOrder.arrange(apps, prefs))
    }

    @Test fun `новое приложение всегда появляется в конце сетки`() {
        val more = apps + app("0new")
        assertEquals(listOf("d", "b", "a", "0new"), TileOrder.arrange(more, prefs).grid)
        val adopted = TileOrder.adopt(more, prefs)
        assertEquals("0new", adopted.order.last())
        assertEquals(listOf("d", "b", "a", "0new", "00"), TileOrder.arrange(more + app("00"), adopted).grid)
    }

    @Test fun `скрытое уходит из сетки и из избранного`() {
        val p = TileOrder.setOnMain(app("c"), false, prefs)
        assertEquals(Arrangement(emptyList(), listOf("d", "b", "a")), TileOrder.arrange(apps, p))
        val back = TileOrder.setOnMain(app("c"), true, p)
        assertEquals(listOf("d", "b", "a", "c"), TileOrder.arrange(apps, back).grid)
    }

    @Test fun `обновление не возвращает скрытое, новая установка возвращает`() {
        val p = TileOrder.setOnMain(app("a", installed = 10, updated = 10), false, prefs)
        assertFalse(TileOrder.onMain(app("a", installed = 10, updated = 99), p))
        assertTrue(TileOrder.onMain(app("a", installed = 50, updated = 50), p))
    }

    @Test fun `Happ скрыт по умолчанию, но его можно вернуть и снова скрыть`() {
        val happ = app(TileOrder.HAPP)
        assertFalse(TileOrder.onMain(happ, Prefs()))
        val shown = TileOrder.setOnMain(happ, true, Prefs())
        assertTrue(TileOrder.onMain(happ, shown))
        assertFalse(TileOrder.onMain(happ, TileOrder.setOnMain(happ, false, shown)))
    }

    @Test fun `перемещение не сбивает скрытые и отсутствующие`() {
        val p = Prefs(favorites = listOf("gone", "c"), order = listOf("d", "hidden", "b", "gone", "a", "c"))
        val moved = TileOrder.commit(Arrangement(listOf("c", "d"), listOf("a", "b")), p)
        assertEquals(listOf("c", "d", "gone"), moved.favorites)
        assertEquals(listOf("d", "hidden", "a", "gone", "b", "c"), moved.order)
        assertEquals(Arrangement(listOf("c", "d"), listOf("a", "b")), TileOrder.arrange(apps, moved))
    }

    @Test fun `журнал запусков забывает удалённое приложение`() {
        val p = TileOrder.markOpened(app("a", installed = 5), Prefs())
        assertFalse(TileOrder.neverOpened(app("a", installed = 5, updated = 7), p))
        assertTrue(TileOrder.neverOpened(app("a", installed = 9), p))
        assertTrue(TileOrder.neverOpened(app("b"), p))
    }

    @Test fun `сброс возвращает вид по умолчанию и сохраняет журнал`() {
        val used = TileOrder.markOpened(app("a"), prefs.copy(columns = 6, hidden = mapOf("b" to 1L)))
        val r = TileOrder.reset(apps, used)
        assertEquals(4, r.columns)
        assertTrue(r.hidden.isEmpty())
        assertEquals(Prefs.DEFAULT_FAVORITES, r.favorites)
        assertFalse(TileOrder.neverOpened(app("a"), r))
    }

    @Test fun `правило VPN доступно только при установленном Happ и не для него самого`() {
        assertFalse(TileOrder.canSetVpn("a", apps))
        val withHapp = apps + app(TileOrder.HAPP)
        assertTrue(TileOrder.canSetVpn("a", withHapp))
        assertFalse(TileOrder.canSetVpn(TileOrder.HAPP, withHapp))
    }

    @Test fun `правило VPN меняется, снимается и сбрасывается`() {
        val p = TileOrder.setVpn("b", false, TileOrder.setVpn("a", true, prefs))
        assertEquals(mapOf("a" to true, "b" to false), p.vpn)
        assertEquals(mapOf("b" to false), TileOrder.setVpn("a", null, p).vpn)
        assertTrue(TileOrder.reset(apps, p).vpn.isEmpty())
    }

    @Test fun `вкладка всех приложений показывает всё по алфавиту, даже убранное с главного`() {
        val p = TileOrder.setOnMain(app("b"), false, prefs)
        assertFalse("b" in TileOrder.arrange(apps, p).grid)
        assertEquals(Arrangement(emptyList(), listOf("a", "b", "c", "d")), TileOrder.arrangeAll(apps.reversed()))
    }

    @Test fun `добавление в избранное возвращает на главный`() {
        val happ = app(TileOrder.HAPP)
        val p = TileOrder.setFavorite(happ, true, TileOrder.setFavorite(app("a"), true, TileOrder.setOnMain(app("a"), false, prefs)))
        assertEquals(listOf("c", "a", TileOrder.HAPP), TileOrder.arrange(apps + happ, p).fav)
        assertEquals(p, TileOrder.setFavorite(happ, true, p))
        assertTrue(TileOrder.onMain(app("a"), TileOrder.setFavorite(app("a"), false, p)))
    }
}
