package tv.dom.home.data

/** Приложение, у которого есть собственный экран запуска. */
data class AppEntry(
    val pkg: String,
    val activity: String,
    val label: String,
    /** Меняется при каждом обновлении: по нему устаревает картинка в кэше. */
    val updated: Long,
    /** Не меняется при обновлении, но меняется при удалении и новой установке. */
    val installed: Long,
    val system: Boolean,
    /** Цвет свечения, 0 пока не посчитан. */
    val color: Int = 0,
)
