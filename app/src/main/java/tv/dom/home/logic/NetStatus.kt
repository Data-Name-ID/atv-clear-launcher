package tv.dom.home.logic

enum class Link { WIFI, ETHERNET, NONE }

enum class NetLook { ONLINE, CONNECTING, NO_INTERNET, OFFLINE }

/**
 * Что показать на кнопке сети. Android проверяет интернет через несколько секунд после подключения,
 * поэтому новая сеть сначала «подключается», а «без интернета» появляется, только если проверка не прошла.
 */
class NetStatus {
    private var link = Link.NONE
    private var id = 0L
    private var since = 0L
    private var wasOnline = false
    private var look = NetLook.OFFLINE

    /** [nowId] отличает одну сеть от другой: после смены Wi-Fi ожидание начинается заново. */
    fun update(nowLink: Link, nowId: Long, internet: Boolean, now: Long): NetLook {
        if (nowLink != link || nowId != id) {
            link = nowLink
            id = nowId
            since = now
            wasOnline = false
        }
        if (internet) wasOnline = true
        look = when {
            link == Link.NONE -> NetLook.OFFLINE
            internet -> NetLook.ONLINE
            wasOnline || now - since >= GRACE_MS -> NetLook.NO_INTERNET
            else -> NetLook.CONNECTING
        }
        return look
    }

    /** Через сколько спросить снова, даже если система промолчит. null, если ждать нечего. */
    fun recheckIn(now: Long): Long? =
        if (look == NetLook.CONNECTING) (GRACE_MS - (now - since)).coerceAtLeast(0) else null

    private companion object {
        const val GRACE_MS = 10_000L
    }
}
