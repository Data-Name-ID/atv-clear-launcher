package tv.dom.home.ui

/** Что показано справа в строке панели. */
sealed interface Control {
    data object None : Control
    /** Текст и стрелка: строка открывает следующую страницу. */
    data class Link(val value: String) : Control
    data class Switch(val on: Boolean) : Control
    /** Все варианты видны сразу, выбранный выделен. */
    data class Options(
        val names: List<String>,
        val index: Int,
        /** Варианты стоят под названием на всю ширину: рядом с ним они бы не поместились. */
        val below: Boolean = false,
    ) : Control
}

/** Строка панели. [onSide] получает -1 или 1 от стрелок влево и вправо. */
class Row(
    val title: String,
    val icon: Int = 0,
    /** Заголовок раздела над строкой. Сам он не выбирается. */
    val section: String = "",
    val control: Control = Control.None,
    val danger: Boolean = false,
    /** По нему выбор остаётся на той же строке, если список изменился. */
    val key: String = title,
    val onSide: ((Int) -> Unit)? = null,
    val onClick: () -> Unit,
) {
    companion object {
        fun link(title: String, icon: Int = 0, section: String = "", value: String = "", open: () -> Unit) =
            Row(title, icon, section, Control.Link(value), onSide = { if (it > 0) open() }, onClick = open)

        /** Влево выключает, вправо включает, OK меняет на противоположное. */
        fun switch(title: String, on: Boolean, icon: Int = 0, section: String = "", key: String = title, set: (Boolean) -> Unit) =
            Row(title, icon, section, Control.Switch(on), key = key,
                onSide = { if ((it > 0) != on) set(it > 0) }, onClick = { set(!on) })

        /** Стрелки идут до крайнего варианта, OK перебирает по кругу. */
        fun <T> choice(
            title: String, options: List<Pair<T, String>>, now: T,
            icon: Int = 0, section: String = "", key: String = title, below: Boolean = false, set: (T) -> Unit,
        ): Row {
            val index = options.indexOfFirst { it.first == now }
            return Row(title, icon, section, Control.Options(options.map { it.second }, index, below), key = key,
                onSide = { by -> options.getOrNull(index + by)?.let { set(it.first) } },
                onClick = { set(options[(index + 1) % options.size].first) })
        }
    }
}
