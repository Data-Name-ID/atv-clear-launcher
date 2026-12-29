package tv.dom.home

import org.junit.Assert.*
import org.junit.Test
import tv.dom.home.logic.VpnLook.*
import tv.dom.home.logic.VpnStep.*
import tv.dom.home.logic.VpnSwitch

class VpnSwitchTest {
    private val vpn = VpnSwitch()

    @Test fun `цвет меняется по факту, а не по нажатию`() {
        assertEquals(OFF, vpn.look)
        assertEquals(true, vpn.press(0))
        assertEquals(CONNECTING, vpn.look)
        vpn.onState(true)
        assertEquals(ON, vpn.look)
        assertEquals(false, vpn.press(5))
        assertEquals(DISCONNECTING, vpn.look)
        vpn.onState(false)
        assertEquals(OFF, vpn.look)
    }

    @Test fun `пока жёлтая, нажатия не принимаются`() {
        vpn.press(0)
        assertNull(vpn.press(1))
        assertNull(vpn.press(14_999))
        assertEquals(CONNECTING, vpn.look)
    }

    @Test fun `через 15 секунд возвращается к настоящему состоянию`() {
        vpn.press(1000)
        assertFalse(vpn.expire(15_999))
        assertTrue(vpn.expire(16_000))
        assertEquals(OFF, vpn.look)
        assertFalse(vpn.expire(99_000))
        assertEquals(true, vpn.press(100_000))
    }

    @Test fun `отключение не сработало, кнопка снова зелёная`() {
        vpn.onState(true)
        vpn.press(0)
        vpn.onState(true) // система подтвердила прежнее состояние
        assertEquals(DISCONNECTING, vpn.look)
        assertTrue(vpn.expire(15_000))
        assertEquals(ON, vpn.look)
    }

    @Test fun `переключение в самом Happ видно сразу`() {
        vpn.onState(true)
        assertEquals(ON, vpn.look)
        vpn.onState(false)
        assertEquals(OFF, vpn.look)
    }

    @Test fun `запоздалое подключение после таймаута тоже видно`() {
        vpn.press(0)
        vpn.expire(15_000)
        vpn.onState(true)
        assertEquals(ON, vpn.look)
        assertFalse(vpn.expire(30_000))
    }

    @Test fun `приложению нужен VPN, команда уходит один раз`() {
        assertEquals(SEND, vpn.toward(true, 0))
        assertEquals(CONNECTING, vpn.look)
        assertEquals(WAIT, vpn.toward(true, 1))
        vpn.onState(true)
        assertEquals(READY, vpn.toward(true, 2))
        assertEquals(ON, vpn.look)
    }

    @Test fun `VPN уже такой, как нужно приложению`() {
        assertEquals(READY, vpn.toward(false, 0))
        vpn.onState(true)
        assertEquals(READY, vpn.toward(true, 1))
    }

    @Test fun `начатое включение доводится до конца, потом VPN выключается`() {
        vpn.press(0)
        assertEquals(WAIT, vpn.toward(false, 1))
        vpn.onState(true)
        assertEquals(SEND, vpn.toward(false, 2))
        assertEquals(DISCONNECTING, vpn.look)
        vpn.onState(false)
        assertEquals(READY, vpn.toward(false, 3))
    }

    @Test fun `команда не отправилась`() {
        vpn.press(0)
        vpn.cancel()
        assertEquals(OFF, vpn.look)
        assertEquals(true, vpn.press(1))
    }
}
