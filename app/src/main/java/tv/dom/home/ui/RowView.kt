package tv.dom.home.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.RecyclerView
import tv.dom.home.R

/** Строка панели: над ней может стоять заголовок раздела, светлым выделяется только сама строка. */
@SuppressLint("ViewConstructor")
class RowView(context: Context) : LinearLayout(context) {
    private val section = Ui.label(context, 12.5f, Ui.medium, Ui.TEXT_DIM)
    private val icon = ImageView(context)
    private val name = Ui.label(context, 15f, Ui.medium, Ui.TEXT)
    private val control = ControlView(context)
    private val below = ControlView(context)
    private val back = GradientDrawable().apply { cornerRadius = Ui.px(10).toFloat() }

    init {
        orientation = VERTICAL
        layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        section.setPadding(Ui.px(12), Ui.px(10), Ui.px(12), Ui.px(5))
        name.maxLines = 2
        name.ellipsize = TextUtils.TruncateAt.END
        val line = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = Ui.px(32)
            addView(icon, LayoutParams(Ui.px(19), Ui.px(19)).apply { marginEnd = Ui.px(12) })
            addView(name, LayoutParams(0, WRAP_CONTENT, 1f))
            addView(control, LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = Ui.px(10) })
        }
        val body = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(Ui.px(12), Ui.px(6), Ui.px(12), Ui.px(6))
            background = back
            addView(line, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(below, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                marginStart = Ui.px(31) // под названием, а не под иконкой
                topMargin = Ui.px(4)
                bottomMargin = Ui.px(4)
            })
        }
        addView(section)
        addView(body, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    fun bind(row: Row, selected: Boolean) {
        section.text = row.section
        section.visibility = if (row.section.isEmpty()) GONE else VISIBLE
        val color = when {
            row.danger -> if (selected) DANGER_ON_LIGHT else DANGER
            selected -> Ui.ON_LIGHT
            else -> Ui.TEXT
        }
        icon.visibility = if (row.icon == 0) GONE else VISIBLE
        if (row.icon != 0) icon.setImageResource(row.icon)
        icon.imageTintList = ColorStateList.valueOf(color)
        name.text = row.title
        name.setTextColor(color)
        val wide = (row.control as? Control.Options)?.below == true
        control.bind(if (wide) Control.None else row.control, selected)
        below.bind(if (wide) row.control else Control.None, selected)
        back.setColor(if (selected) Ui.TEXT else 0)
        contentDescription = listOf(row.title, spoken(row.control)).filter { it.isNotEmpty() }.joinToString(", ")
        isSelected = selected
    }

    private fun spoken(control: Control) = when (control) {
        Control.None -> ""
        is Control.Link -> control.value
        is Control.Switch -> context.getString(if (control.on) R.string.on else R.string.off)
        is Control.Options -> control.names.getOrElse(control.index) { "" }
    }

    private companion object {
        const val DANGER = 0xFFFF7A73.toInt()
        const val DANGER_ON_LIGHT = 0xFFC2261E.toInt()
    }
}
