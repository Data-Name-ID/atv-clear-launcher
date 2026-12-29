package tv.dom.home.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import tv.dom.home.R
import tv.dom.home.data.ClockFormat
import tv.dom.home.logic.Link
import tv.dom.home.logic.NetLook
import tv.dom.home.logic.VpnLook

enum class TopButton { MAIN, ALL, VPN, NETWORK, SETTINGS }
enum class Tab(val button: TopButton) { MAIN(TopButton.MAIN), ALL(TopButton.ALL) }

/** Шапка: часы, дата и вкладки слева, кнопки справа. */
@SuppressLint("ViewConstructor")
class TopBar(context: Context, private val onMoved: () -> Unit) : LinearLayout(context) {
    private val clock = Ui.line(context, 22f, Ui.semibold, Ui.TEXT)
    private val date = Ui.line(context, 15f, Ui.regular, Ui.TEXT_DIM)
    private val views = LinkedHashMap<TopButton, TextView>()
    private var shownLink: Pair<Link, NetLook>? = null
    private var shownVpn: VpnLook? = null

    init {
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clock.fontFeatureSettings = "tnum"
        addView(clock)
        addView(date, params(Ui.px(12)))
        for (b in TopButton.entries) {
            if (b == TopButton.VPN) addView(View(context), LayoutParams(0, 1, 1f))
            val v = Ui.line(context, 13f, Ui.medium, BUTTON_TEXT)
            v.gravity = Gravity.CENTER_VERTICAL
            v.setPadding(Ui.px(14), 0, Ui.px(14), 0)
            v.compoundDrawablePadding = Ui.px(8)
            v.background = GradientDrawable().apply { setColor(Ui.PILL); cornerRadius = Ui.px(16).toFloat() }
            v.isFocusable = true
            v.isFocusableInTouchMode = true
            views[b] = v
            addView(v, params(Ui.px(if (b == TopButton.MAIN) 22 else if (b == TopButton.ALL) 4 else 9)).apply { height = Ui.px(32) })
        }
        views.getValue(TopButton.MAIN).setText(R.string.tab_main)
        views.getValue(TopButton.ALL).setText(R.string.all_apps)
        showTab(Tab.MAIN)
        views.getValue(TopButton.SETTINGS).apply {
            contentDescription = context.getString(R.string.settings)
            compoundDrawablePadding = 0
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_settings, 0, 0, 0)
        }
    }

    /** Кнопки, которые сейчас есть на экране, слева направо. */
    val buttons: List<TopButton> get() = views.entries.filter { it.value.visibility == VISIBLE }.map { it.key }

    fun view(button: TopButton): View = views.getValue(button)

    fun box(button: TopButton): Rect = view(button).let { Rect(left + it.left, top + it.top, left + it.right, top + it.bottom) }

    /** Открытая вкладка светлее, у другой нет подложки. */
    fun showTab(tab: Tab) {
        for (own in Tab.entries) {
            val v = views.getValue(own.button)
            v.isSelected = own == tab
            v.setTextColor(if (own == tab) Ui.TEXT else Ui.TEXT_DIM)
            (v.background as GradientDrawable).setColor(if (own == tab) TAB else 0)
        }
    }

    fun showTime(format: ClockFormat) {
        setText(clock, ClockText.time(context, format))
        setText(date, ClockText.shortDate())
    }

    /** Пока всё в порядке, виден только значок. Цвет и текст появляются, когда с сетью что-то не так. */
    fun showLink(link: Link, look: NetLook) {
        // Система сообщает и о мелочах вроде силы сигнала, а каждая замена значка пересчитывает раскладку.
        if (shownLink == link to look) return
        shownLink = link to look
        val name = context.getString(if (link == Link.ETHERNET) R.string.ethernet else R.string.wifi)
        val icon = when (link) {
            Link.WIFI -> R.drawable.ic_wifi
            Link.ETHERNET -> R.drawable.ic_ethernet
            Link.NONE -> R.drawable.ic_offline
        }
        val (text, color) = when (look) {
            NetLook.ONLINE -> R.string.net_online to BUTTON_TEXT
            NetLook.CONNECTING -> R.string.net_connecting to YELLOW
            NetLook.NO_INTERNET -> R.string.net_no_internet to YELLOW
            NetLook.OFFLINE -> R.string.offline to RED
        }
        val v = views.getValue(TopButton.NETWORK)
        val label = context.getString(text, name)
        val quiet = look == NetLook.ONLINE
        setText(v, if (quiet) "" else label)
        v.contentDescription = label
        v.compoundDrawablePadding = if (quiet) 0 else Ui.px(8)
        v.setTextColor(color)
        v.compoundDrawableTintList = ColorStateList.valueOf(color)
        v.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
    }

    fun setHappInstalled(installed: Boolean) {
        view(TopButton.VPN).visibility = if (installed) VISIBLE else GONE
    }

    /** Состояние видно и по цвету, и по тексту. */
    fun showVpn(look: VpnLook) {
        if (shownVpn == look) return
        shownVpn = look
        val (text, color) = when (look) {
            VpnLook.OFF -> R.string.vpn_off to RED
            VpnLook.CONNECTING -> R.string.vpn_connecting to YELLOW
            VpnLook.DISCONNECTING -> R.string.vpn_disconnecting to YELLOW
            VpnLook.ON -> R.string.vpn_on to GREEN
        }
        val v = views.getValue(TopButton.VPN)
        setText(v, context.getString(text))
        v.setTextColor(color)
        val dot = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color); setSize(Ui.px(8), Ui.px(8)) }
        v.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null)
    }

    private fun setText(view: TextView, text: String) {
        if (view.text.toString() != text) view.text = text
    }

    private fun params(start: Int) =
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = start }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        onMoved()
    }

    private companion object {
        const val BUTTON_TEXT = 0xFFD5D8DE.toInt()
        const val TAB = 0x33FFFFFF
        const val RED = 0xFFFF5A52.toInt()
        const val YELLOW = 0xFFF5C542.toInt()
        const val GREEN = 0xFF43D17C.toInt()
    }
}
