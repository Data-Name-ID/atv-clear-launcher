package tv.dom.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.format.Formatter
import tv.dom.home.data.AppEntry
import tv.dom.home.data.Repository
import tv.dom.home.logic.TileOrder
import tv.dom.home.ui.Page
import tv.dom.home.ui.Panel
import tv.dom.home.ui.Row

/** Меню плитки по долгому OK или кнопке Menu. */
class TileMenu(
    private val activity: Activity,
    private val repository: Repository,
    private val panel: Panel,
    private val open: (Intent, String) -> Boolean,
    private val toast: (String) -> Unit,
    private val startMove: (AppEntry) -> Unit,
    private val showSettings: () -> Unit,
) {
    /** Если приложение удалили, пока меню открыто, строк нет и панель закрывается. */
    fun show(app: AppEntry, onMain: Boolean) = panel.open(Page(app.label, freeSpace()) {
        if (repository.app(app.pkg) == null) emptyList() else rows(app, onMain)
    })

    /** Переключатели меняются прямо в меню, остальные строки закрывают его. Двигать можно только на главном. */
    private fun rows(app: AppEntry, onMain: Boolean) = buildList {
        val prefs = repository.prefs
        if (!onMain) add(Row.switch(text(R.string.on_main), TileOrder.onMain(app, prefs), R.drawable.ic_home) {
            repository.update { TileOrder.setOnMain(app, it, this) }
        })
        add(Row.switch(text(R.string.in_favorites), app.pkg in prefs.favorites, R.drawable.ic_star) {
            repository.update { TileOrder.setFavorite(app, it, this) }
        })
        if (TileOrder.canSetVpn(app.pkg, repository.apps)) {
            add(Row.choice(text(R.string.vpn_apps), vpnRules(activity, R.string.turn_on, R.string.turn_off),
                prefs.vpn[app.pkg], R.drawable.ic_shield, below = true) {
                repository.update { TileOrder.setVpn(app.pkg, it, this) }
            })
        }
        if (onMain) {
            add(action(R.string.move, R.drawable.ic_move) { startMove(app) })
            add(action(R.string.off_main, R.drawable.ic_hide) {
                repository.update { TileOrder.setOnMain(app, false, this) }
                toast(activity.getString(R.string.off_main_toast, app.label))
            })
        }
        val target = Uri.fromParts("package", app.pkg, null)
        add(action(R.string.about_app, R.drawable.ic_info) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, target), app.label)
        })
        // Системные приложения удалить нельзя. Остальные удаляет сам Android после своего вопроса.
        if (!app.system) add(action(R.string.uninstall, R.drawable.ic_delete, danger = true) {
            open(Intent(Intent.ACTION_DELETE, target), app.label)
        })
        add(Row.link(text(R.string.launcher_settings), R.drawable.ic_settings, text(R.string.app_name), open = showSettings))
    }

    private fun action(title: Int, icon: Int, danger: Boolean = false, action: () -> Unit) =
        Row(text(title), icon, danger = danger) {
            panel.close()
            action()
        }

    private fun text(id: Int) = activity.getString(id)

    private fun freeSpace(): String = try {
        val stat = StatFs(Environment.getDataDirectory().path)
        activity.getString(R.string.free_space, Formatter.formatShortFileSize(activity, stat.availableBytes))
    } catch (_: IllegalArgumentException) {
        ""
    }

    companion object {
        /** Правила VPN с названиями, общие для меню плитки и настроек. */
        fun vpnRules(activity: Activity, on: Int = R.string.on, off: Int = R.string.off) = listOf(
            null to activity.getString(R.string.vpn_rule_keep),
            true to activity.getString(on),
            false to activity.getString(off),
        )
    }
}
