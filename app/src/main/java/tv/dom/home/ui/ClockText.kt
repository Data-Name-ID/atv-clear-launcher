package tv.dom.home.ui

import android.content.Context
import android.text.format.DateFormat
import tv.dom.home.data.ClockFormat
import java.text.SimpleDateFormat
import java.util.Date

/** Время и дата словами, одинаково для шапки и заставки. */
object ClockText {
    fun time(context: Context, format: ClockFormat): String {
        val h24 = when (format) {
            ClockFormat.SYSTEM -> DateFormat.is24HourFormat(context)
            ClockFormat.H12 -> false
            ClockFormat.H24 -> true
        }
        return text(if (h24) "HH:mm" else "h:mm")
    }

    fun shortDate() = text("EE, d MMMM")
    fun fullDate() = text("EEEE, d MMMM")

    private fun text(pattern: String) =
        SimpleDateFormat(pattern, Ui.locale).format(Date()).replaceFirstChar { it.titlecase(Ui.locale) }
}
