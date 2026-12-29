package tv.dom.home.logic

import tv.dom.home.data.AppEntry
import tv.dom.home.data.Prefs

/** Что видно на экране: пакеты избранного и сетки по порядку. */
data class Arrangement(val fav: List<String>, val grid: List<String>) {
    fun find(pkg: String): Pos? {
        fav.indexOf(pkg).let { if (it >= 0) return Pos(Section.FAV, it) }
        grid.indexOf(pkg).let { if (it >= 0) return Pos(Section.GRID, it) }
        return null
    }
}

object TileOrder {
    const val HAPP = "su.happ.proxyutility"

    /** Happ управляется кнопкой VPN, поэтому на главном его по умолчанию нет. */
    private val OFF_MAIN_BY_DEFAULT = setOf(HAPP)

    private val BY_NAME = compareBy<AppEntry> { it.label.lowercase() }

    fun byName(apps: List<AppEntry>): List<AppEntry> = apps.sortedWith(BY_NAME)

    /** Есть ли приложение на главном. Новое появляется там само, остальное решает пользователь. */
    fun onMain(app: AppEntry, prefs: Prefs): Boolean =
        prefs.hidden[app.pkg] != app.installed && (app.pkg !in OFF_MAIN_BY_DEFAULT || app.pkg in prefs.shown)

    fun neverOpened(app: AppEntry, prefs: Prefs): Boolean = prefs.opened[app.pkg] != app.installed

    /** Вкладка «Все приложения»: всё, что установлено, по алфавиту. */
    fun arrangeAll(apps: List<AppEntry>) = Arrangement(emptyList(), byName(apps).map { it.pkg })

    /** Главный: избранное и приложения, которые на нём оставили. */
    fun arrange(apps: List<AppEntry>, prefs: Prefs): Arrangement {
        val visible = apps.filter { onMain(it, prefs) }
        val names = visible.mapTo(HashSet()) { it.pkg }
        val fav = prefs.favorites.filter { it in names }
        val favSet = fav.toSet()
        val place = prefs.order.withIndex().associate { it.value to it.index }
        val grid = visible.filterNot { it.pkg in favSet }
            .sortedWith(compareBy<AppEntry> { place[it.pkg] ?: Int.MAX_VALUE }.then(BY_NAME))
            .map { it.pkg }
        return Arrangement(fav, grid)
    }

    /** Дописывает новые приложения в конец порядка, чтобы они не прыгали при следующих установках. */
    fun adopt(apps: List<AppEntry>, prefs: Prefs): Prefs {
        val known = prefs.order.toSet()
        val added = byName(apps.filterNot { it.pkg in known }).map { it.pkg }
        return if (added.isEmpty()) prefs else prefs.copy(order = prefs.order + added)
    }

    /** Убранное с главного уходит и из избранного. */
    fun setOnMain(app: AppEntry, on: Boolean, prefs: Prefs): Prefs =
        if (!on) prefs.copy(
            hidden = prefs.hidden + (app.pkg to app.installed),
            shown = prefs.shown - app.pkg,
            favorites = prefs.favorites - app.pkg,
        ) else prefs.copy(
            hidden = prefs.hidden - app.pkg,
            shown = if (app.pkg in OFF_MAIN_BY_DEFAULT) prefs.shown + app.pkg else prefs.shown,
        )

    /** Избранное стоит на главном, поэтому добавление в избранное возвращает приложение и туда. */
    fun setFavorite(app: AppEntry, favorite: Boolean, prefs: Prefs): Prefs =
        if (!favorite) prefs.copy(favorites = prefs.favorites - app.pkg)
        else setOnMain(app, true, prefs).let { it.copy(favorites = it.favorites - app.pkg + app.pkg) }

    /** Правило VPN есть смысл выбирать, только когда Happ установлен, и не для него самого. */
    fun canSetVpn(pkg: String, apps: List<AppEntry>): Boolean = pkg != HAPP && apps.any { it.pkg == HAPP }

    /** null возвращает «не менять». */
    fun setVpn(pkg: String, on: Boolean?, prefs: Prefs): Prefs =
        prefs.copy(vpn = if (on == null) prefs.vpn - pkg else prefs.vpn + (pkg to on))

    fun markOpened(app: AppEntry, prefs: Prefs): Prefs =
        if (prefs.opened[app.pkg] == app.installed) prefs
        else prefs.copy(opened = prefs.opened + (app.pkg to app.installed))

    /**
     * Записывает расстановку после перемещения. Убранные с главного и временно недоступные приложения
     * остаются на своих местах: видимые занимают в порядке те же ячейки, что и раньше.
     */
    fun commit(moved: Arrangement, prefs: Prefs): Prefs {
        val shown = (moved.fav + moved.grid).toSet()
        val gridSet = moved.grid.toSet()
        val next = moved.grid.iterator()
        val order = prefs.order.map { if (it in gridSet) next.next() else it } + next.asSequence()
        return prefs.copy(favorites = moved.fav + prefs.favorites.filterNot { it in shown }, order = order.distinct())
    }

    /** Сброс возвращает вид по умолчанию. Журнал запусков не настройка, он остаётся. */
    fun reset(apps: List<AppEntry>, prefs: Prefs): Prefs =
        adopt(apps, Prefs(opened = prefs.opened, hintSeen = prefs.hintSeen))
}
