package tv.dom.home.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.provider.Settings
import android.util.Log

/** Спрашивает у системы приложения с экраном запуска. Вызывать в фоне. */
class AppSource(private val context: Context) {
    private val pm: PackageManager = context.packageManager

    /** null, если система не ответила: тогда на экране остаётся прежний список. */
    fun load(): List<AppEntry>? = try {
        val found = LinkedHashMap<String, ResolveInfo>()
        // Экран для ТВ важнее обычного, поэтому он ищется первым.
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (info in pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))) {
                if (info.activityInfo.exported) found.putIfAbsent(info.activityInfo.packageName, info)
            }
        }
        found.remove(context.packageName)
        settingsPackage()?.let(found::remove)
        found.values.mapNotNull(::entry).ifEmpty { null }
    } catch (e: RuntimeException) {
        Log.w("Dom", "Не получен список приложений", e)
        null
    }

    private fun settingsPackage(): String? =
        pm.resolveActivity(Intent(Settings.ACTION_SETTINGS), PackageManager.ResolveInfoFlags.of(0))?.activityInfo?.packageName

    private fun entry(info: ResolveInfo): AppEntry? {
        val activity = info.activityInfo
        val pkg = activity.packageName
        return try {
            val packageInfo = pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            val label = try {
                AppListCodec.oneLine(info.loadLabel(pm).toString().trim())
            } catch (e: RuntimeException) {
                Log.w("Dom", "Нет названия у $pkg", e)
                ""
            }
            AppEntry(
                pkg = pkg,
                activity = activity.name,
                label = label.ifEmpty { pkg },
                updated = packageInfo.lastUpdateTime,
                installed = packageInfo.firstInstallTime,
                system = activity.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            )
        } catch (_: PackageManager.NameNotFoundException) {
            null // удалили, пока шёл запрос
        }
    }
}
