package tv.dom.home.data

enum class ClockFormat { SYSTEM, H12, H24 }

/** Всё, что выбрал пользователь, и журнал запусков. Неизменяемый: каждое изменение даёт новую копию. */
data class Prefs(
    val columns: Int = 4,
    val glow: Boolean = true,
    val animations: Boolean = true,
    val clock: ClockFormat = ClockFormat.SYSTEM,
    val favorites: List<String> = DEFAULT_FAVORITES,
    /** Порядок всех когда-либо виденных приложений, в том числе избранных и убранных с главного. */
    val order: List<String> = emptyList(),
    /** Убранные с главного: пакет и время его первой установки. Обновление это время не меняет, новая установка меняет. */
    val hidden: Map<String, Long> = emptyMap(),
    /** Приложения, которых на главном по умолчанию нет, но пользователь их добавил. */
    val shown: Set<String> = emptySet(),
    /** Журнал запусков из «Дома»: пакет и время его первой установки. */
    val opened: Map<String, Long> = emptyMap(),
    /** Что сделать с VPN перед запуском приложения: true включить, false выключить. Остальные VPN не трогают. */
    val vpn: Map<String, Boolean> = emptyMap(),
    val hintSeen: Boolean = false,
) {
    companion object {
        val COLUMNS = listOf(4, 5, 6)
        val DEFAULT_FAVORITES = listOf("com.android.vending")
    }
}

/** Текстовый вид настроек. */
object PrefsCodec {
    private val file = LineFile("dom-prefs 1")

    fun encode(p: Prefs): String = file.wrap(listOf(
        "columns=${p.columns}",
        "glow=${p.glow}",
        "animations=${p.animations}",
        "clock=${p.clock.name}",
        "favorites=${p.favorites.joinToString(",")}",
        "order=${p.order.joinToString(",")}",
        "hidden=${encodeMap(p.hidden)}",
        "shown=${p.shown.joinToString(",")}",
        "opened=${encodeMap(p.opened)}",
        "vpnOn=${p.vpn.filterValues { it }.keys.joinToString(",")}",
        "vpnOff=${p.vpn.filterValues { !it }.keys.joinToString(",")}",
        "hintSeen=${p.hintSeen}",
    ))

    /** null, если файл повреждён. */
    fun decode(text: String): Prefs? {
        val lines = file.unwrap(text) ?: return null
        val values = HashMap<String, String>()
        for (line in lines) {
            val eq = line.indexOf('=')
            if (eq <= 0) return null
            values[line.substring(0, eq)] = line.substring(eq + 1)
        }
        val base = Prefs()
        return try {
            Prefs(
                columns = values["columns"]?.toInt()?.also { require(it in Prefs.COLUMNS) } ?: base.columns,
                glow = values["glow"]?.toBooleanStrict() ?: base.glow,
                animations = values["animations"]?.toBooleanStrict() ?: base.animations,
                clock = values["clock"]?.let(ClockFormat::valueOf) ?: base.clock,
                favorites = values["favorites"]?.let(::decodeList) ?: base.favorites,
                order = values["order"]?.let(::decodeList) ?: base.order,
                hidden = values["hidden"]?.let(::decodeMap) ?: base.hidden,
                shown = values["shown"]?.let { decodeList(it).toSet() } ?: base.shown,
                opened = values["opened"]?.let(::decodeMap) ?: base.opened,
                vpn = values["vpnOn"].orEmpty().let(::decodeList).associateWith { true } +
                    values["vpnOff"].orEmpty().let(::decodeList).associateWith { false },
                hintSeen = values["hintSeen"]?.toBooleanStrict() ?: base.hintSeen,
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun encodeMap(m: Map<String, Long>) = m.entries.joinToString(",") { "${it.key}:${it.value}" }

    private fun decodeList(s: String) = s.split(',').filter { it.isNotEmpty() }.distinct()

    private fun decodeMap(s: String): Map<String, Long> = decodeList(s).associate {
        val colon = it.lastIndexOf(':')
        require(colon > 0)
        it.substring(0, colon) to it.substring(colon + 1).toLong()
    }
}
