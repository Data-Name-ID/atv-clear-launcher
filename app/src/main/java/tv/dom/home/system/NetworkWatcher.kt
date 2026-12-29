package tv.dom.home.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import tv.dom.home.logic.Link
import tv.dom.home.logic.NetLook
import tv.dom.home.logic.NetStatus

/** Состояние сети и VPN из системы, без опроса. Все вызовы в главном потоке. */
class NetworkWatcher(context: Context, private val onChange: (link: Link, look: NetLook, vpn: Boolean) -> Unit) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val networks = HashMap<Network, NetworkCapabilities>()
    private val status = NetStatus()
    private val handler = Handler(Looper.getMainLooper())
    private val recheck = Runnable { report() }

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            networks[network] = capabilities
            report()
        }

        override fun onLost(network: Network) {
            networks.remove(network)
            report()
        }
    }

    fun start() {
        // Без снятия NOT_VPN система не сообщает о VPN.
        val request = NetworkRequest.Builder()
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_TRUSTED)
            .build()
        cm.registerNetworkCallback(request, callback, handler)
        // Первый ответ приходит через четверть секунды. Чтобы не показать неверное состояние, читаем его сразу.
        networks.clear()
        networks.putAll(readAll())
        report()
    }

    /** Включён ли VPN прямо сейчас, даже если наблюдение остановлено. */
    fun vpnNow(): Boolean = readAll().values.any { it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }

    @Suppress("DEPRECATION")
    private fun readAll(): Map<Network, NetworkCapabilities> =
        cm.allNetworks.mapNotNull { n -> cm.getNetworkCapabilities(n)?.let { n to it } }.toMap()

    fun stop() {
        cm.unregisterNetworkCallback(callback)
        handler.removeCallbacks(recheck)
    }

    private fun report() {
        val vpn = networks.values.any { it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }
        val real = networks.filterValues {
            !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        val ethernet = real.filterValues { it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) }
        val wifi = real.filterValues { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
        val (link, used) = when {
            ethernet.isNotEmpty() -> Link.ETHERNET to ethernet
            wifi.isNotEmpty() -> Link.WIFI to wifi
            else -> Link.NONE to emptyMap()
        }
        // Интернет проверяет сам Android, лаунчер в сеть не ходит.
        val checked = used.entries.firstOrNull { it.value.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) }
        val network = (checked ?: used.entries.firstOrNull())?.key
        val now = SystemClock.elapsedRealtime()
        val look = status.update(link, network?.networkHandle ?: 0, checked != null, now)
        handler.removeCallbacks(recheck)
        status.recheckIn(now)?.let { handler.postDelayed(recheck, it) }
        onChange(link, look, vpn)
    }
}
