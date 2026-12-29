package tv.dom.home

import android.app.Activity
import tv.dom.home.data.AppEntry
import tv.dom.home.data.ClockFormat
import tv.dom.home.data.Prefs
import tv.dom.home.data.Repository
import tv.dom.home.logic.TileOrder
import tv.dom.home.ui.Page
import tv.dom.home.ui.Panel
import tv.dom.home.ui.Row

/** Настройки лаунчера в боковой панели. Экран рядом меняется сразу. */
class LauncherSettings(
    private val activity: Activity,
    private val repository: Repository,
    private val panel: Panel,
    private val chooseHome: () -> Unit,
) {
    private val prefs get() = repository.prefs

    fun show() = panel.open(Page(text(R.string.launcher_settings)) {
        buildList {
            add(Row.choice(text(R.string.columns), Prefs.COLUMNS.map { it to "$it" }, prefs.columns,
                R.drawable.ic_columns, text(R.string.section_look)) { repository.update { copy(columns = it) } })
            add(Row.switch(text(R.string.glow), prefs.glow, R.drawable.ic_glow) { repository.update { copy(glow = it) } })
            add(Row.switch(text(R.string.animations), prefs.animations, R.drawable.ic_motion) {
                repository.update { copy(animations = it) }
            })
            add(Row.choice(text(R.string.clock), ClockFormat.entries.map { it to clockName(it) }, prefs.clock,
                R.drawable.ic_clock) { repository.update { copy(clock = it) } })

            val shown = repository.apps.count { TileOrder.onMain(it, prefs) }
            add(Row.link(text(R.string.apps_on_main), R.drawable.ic_visible, text(R.string.section_apps),
                activity.getString(R.string.count_of, shown, repository.apps.size), ::showApps))
            val rules = vpnApps()
            if (rules.isNotEmpty()) add(Row.link(text(R.string.vpn_apps), R.drawable.ic_shield,
                value = rules.count { it.pkg in prefs.vpn }.takeIf { it > 0 }?.toString().orEmpty(), open = ::showVpn))

            add(Row.link(text(R.string.home_app), R.drawable.ic_home, text(R.string.section_system)) {
                panel.close()
                chooseHome()
            })
            add(Row.link(text(R.string.reset), R.drawable.ic_reset, open = ::showReset))
        }
    })

    /** Сверху то, чего на главном нет, потом приложения, которые ни разу не открывали из «Дома»: их убирают чаще всего. */
    fun showApps() {
        // Что было не на главном при открытии списка: строки не должны прыгать от нажатий.
        val off = repository.apps.filterNot { TileOrder.onMain(it, prefs) }.mapTo(HashSet()) { it.pkg }
        panel.open(Page(text(R.string.apps_on_main), text(R.string.apps_on_main_note)) {
            val (toAdd, there) = TileOrder.byName(repository.apps).partition { it.pkg in off }
            val (never, used) = there.partition { TileOrder.neverOpened(it, prefs) }
            section(toAdd, R.string.can_add) +
                section(never, R.string.never_opened) +
                section(used, R.string.opened)
        })
    }

    private fun shownRow(app: AppEntry, section: String) =
        Row.switch(app.label, TileOrder.onMain(app, prefs), section = section, key = app.pkg) {
            repository.update { TileOrder.setOnMain(app, it, this) }
        }

    /** Те же правила, что и в меню плитки, но для всех приложений сразу. */
    private fun showVpn() = panel.open(Page(text(R.string.vpn_apps), text(R.string.vpn_apps_note)) {
        vpnApps().map { app ->
            Row.choice(app.label, TileMenu.vpnRules(activity), prefs.vpn[app.pkg], key = app.pkg) {
                repository.update { TileOrder.setVpn(app.pkg, it, this) }
            }
        }
    })

    private fun vpnApps() = TileOrder.byName(repository.apps.filter { TileOrder.canSetVpn(it.pkg, repository.apps) })

    private fun section(apps: List<AppEntry>, title: Int) =
        apps.mapIndexed { i, app -> shownRow(app, if (i == 0) text(title) else "") }

    private fun showReset() = panel.open(Page(text(R.string.reset), text(R.string.reset_note)) {
        listOf(
            Row(text(R.string.cancel)) { panel.back() },
            Row(text(R.string.reset_confirm), danger = true) {
                panel.back()
                repository.update { TileOrder.reset(repository.apps, this) }
            },
        )
    })

    private fun clockName(format: ClockFormat) = text(
        when (format) {
            ClockFormat.SYSTEM -> R.string.clock_system
            ClockFormat.H12 -> R.string.clock_12
            ClockFormat.H24 -> R.string.clock_24
        }
    )

    private fun text(id: Int) = activity.getString(id)
}
