package tv.dom.home.system

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import tv.dom.home.logic.TileOrder
import tv.dom.home.logic.VpnLook
import tv.dom.home.logic.VpnStep
import tv.dom.home.logic.VpnSwitch

/** Связывает «Дом» с Happ: отправляет команды кнопки и приложений и следит за временем ожидания. */
class VpnController(
    private val activity: Activity,
    private val vpnNow: () -> Boolean,
    private val onLook: (VpnLook) -> Unit,
    private val onFailed: () -> Unit,
) {
    /** Приложение ждёт, пока VPN станет [on]. */
    private class Waiting(val on: Boolean, val ready: () -> Unit, val failed: () -> Unit)

    private val switch = VpnSwitch()
    private val handler = Handler(Looper.getMainLooper())
    private var waiting: Waiting? = null
    // Если «Дом» уже не на экране, о подключении никто не сообщил: перед сообщением об ошибке спрашиваем систему.
    private val timeout = Runnable { onState(vpnNow()) }

    fun onState(connected: Boolean) {
        switch.onState(connected)
        if (switch.look == VpnLook.ON || switch.look == VpnLook.OFF) handler.removeCallbacks(timeout)
        if (switch.expire(SystemClock.elapsedRealtime())) fail()
        onLook(switch.look)
        advance()
    }

    /** Вызывает [ready], когда VPN включён или выключен, как просили. Если он не переключился, вызывает [failed]. */
    fun ensure(on: Boolean, ready: () -> Unit, failed: () -> Unit) {
        waiting = Waiting(on, ready, failed)
        onState(vpnNow())
    }

    val isWaiting: Boolean get() = waiting != null

    /** Больше не ждать. Само переключение не отменяется. true, если кто-то ждал. */
    fun forget(): Boolean = (waiting != null).also { waiting = null }

    private fun advance() {
        val app = waiting ?: return
        when (switch.toward(app.on, SystemClock.elapsedRealtime())) {
            VpnStep.READY -> {
                waiting = null
                app.ready()
            }
            VpnStep.SEND -> send(app.on)
            VpnStep.WAIT -> Unit
        }
    }

    fun press() {
        send(switch.press(SystemClock.elapsedRealtime()) ?: return)
    }

    private fun send(connect: Boolean) {
        val command = if (connect) "happ://connect_without_ui" else "happ://disconnect_without_ui"
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(command))
                .setPackage(TileOrder.HAPP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            handler.postDelayed(timeout, VpnSwitch.TIMEOUT_MS)
        } catch (e: RuntimeException) {
            Log.w("Dom", "Happ не принял команду", e)
            switch.cancel()
            fail()
        }
        onLook(switch.look)
    }

    fun release() {
        waiting = null
        handler.removeCallbacks(timeout)
    }

    /** Приложение, которое ждало другого состояния, узнаёт о неудаче вместо общего сообщения. */
    private fun fail() {
        val app = waiting
        if (app == null || app.on == vpnNow()) return onFailed()
        waiting = null
        app.failed()
    }
}
