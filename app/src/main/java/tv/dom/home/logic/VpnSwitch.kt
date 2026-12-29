package tv.dom.home.logic

enum class VpnLook { OFF, CONNECTING, DISCONNECTING, ON }

/** Что делать, чтобы VPN пришёл в нужное состояние: уже готово, отправить команду или ждать. */
enum class VpnStep { READY, SEND, WAIT }

/**
 * Кнопка VPN. Включённой или выключенной её делает только настоящее состояние из системы,
 * нажатие лишь показывает ожидание. Время передаётся снаружи, поэтому всё проверяется тестами.
 */
class VpnSwitch {
    private var connected = false
    private var wanted: Boolean? = null
    private var pressedAt = 0L

    val look: VpnLook
        get() = when (wanted) {
            true -> VpnLook.CONNECTING
            false -> VpnLook.DISCONNECTING
            null -> if (connected) VpnLook.ON else VpnLook.OFF
        }

    /**
     * Что просить у Happ: true включить, false выключить, null нажатие не принято.
     * Повторное «включить» разорвало бы работающее соединение, поэтому оно никогда не отправляется.
     */
    fun press(now: Long): Boolean? {
        if (wanted != null) return null
        pressedAt = now
        return (!connected).also { wanted = it }
    }

    /** Шаг к состоянию [on]. Начатое переключение в другую сторону сначала доводится до конца. */
    fun toward(on: Boolean, now: Long): VpnStep = when {
        wanted != null -> VpnStep.WAIT
        connected == on -> VpnStep.READY
        else -> {
            press(now)
            VpnStep.SEND
        }
    }

    fun onState(nowConnected: Boolean) {
        connected = nowConnected
        if (wanted == nowConnected) wanted = null
    }

    /** true, если ожидание только что закончилось ничем: кнопка вернулась к настоящему состоянию. */
    fun expire(now: Long): Boolean {
        if (wanted == null || now - pressedAt < TIMEOUT_MS) return false
        wanted = null
        return true
    }

    /** Команду не удалось отправить. */
    fun cancel() { wanted = null }

    companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
