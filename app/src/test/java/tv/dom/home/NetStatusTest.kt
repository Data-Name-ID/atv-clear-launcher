package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.logic.Link
import tv.dom.home.logic.NetLook
import tv.dom.home.logic.NetStatus

class NetStatusTest {
    private val net = NetStatus()

    @Test fun `сеть с интернетом сразу подключена`() {
        assertEquals(NetLook.ONLINE, net.update(Link.WIFI, 1, true, 0))
        assertNull(net.recheckIn(0))
    }

    @Test fun `новая сеть сначала подключается, потом без интернета`() {
        assertEquals(NetLook.CONNECTING, net.update(Link.WIFI, 1, false, 1_000))
        assertEquals(7_000L, net.recheckIn(4_000))
        assertEquals(NetLook.CONNECTING, net.update(Link.WIFI, 1, false, 10_999))
        assertEquals(NetLook.NO_INTERNET, net.update(Link.WIFI, 1, false, 11_000))
        assertNull(net.recheckIn(11_000))
        assertEquals(NetLook.ONLINE, net.update(Link.WIFI, 1, true, 12_000))
    }

    @Test fun `пропавший интернет виден без ожидания`() {
        net.update(Link.WIFI, 1, true, 0)
        assertEquals(NetLook.NO_INTERNET, net.update(Link.WIFI, 1, false, 100))
    }

    @Test fun `после обрыва ожидание начинается заново`() {
        net.update(Link.WIFI, 1, true, 0)
        assertEquals(NetLook.OFFLINE, net.update(Link.NONE, 1, false, 50_000))
        assertEquals(NetLook.CONNECTING, net.update(Link.WIFI, 1, false, 60_000))
        assertEquals(NetLook.CONNECTING, net.update(Link.ETHERNET, 1, false, 69_000))
        assertEquals(NetLook.CONNECTING, net.update(Link.ETHERNET, 1, false, 71_000))
    }

    @Test fun `другая сеть Wi-Fi тоже сначала подключается`() {
        net.update(Link.WIFI, 1, true, 0)
        assertEquals(NetLook.CONNECTING, net.update(Link.WIFI, 2, false, 60_000))
        assertEquals(NetLook.NO_INTERNET, net.update(Link.WIFI, 2, false, 70_000))
    }
}
