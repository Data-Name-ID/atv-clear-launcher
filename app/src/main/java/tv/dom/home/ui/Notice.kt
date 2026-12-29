package tv.dom.home.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.TextView

/** Плашка внизу экрана: подсказки и короткие сообщения «Дома». */
@SuppressLint("ViewConstructor")
class Notice(context: Context) : TextView(context) {
    /** Подсказка, которая стоит, пока её не снимут. Короткое сообщение ненадолго её заменяет. */
    private var held: String? = null
    private val expire = Runnable { held?.let(::appear) ?: disappear() }

    init {
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f)
        typeface = Ui.medium
        setTextColor(Ui.TEXT)
        gravity = Gravity.CENTER
        maxWidth = Ui.px(560)
        setPadding(Ui.px(18), Ui.px(10), Ui.px(18), Ui.px(10))
        background = GradientDrawable().apply { setColor(0xF0262A35.toInt()); cornerRadius = Ui.px(20).toFloat() }
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        visibility = GONE
    }

    fun show(message: String, ms: Long = MESSAGE_MS) {
        appear(message)
        postDelayed(expire, ms)
    }

    fun hold(message: String) {
        held = message
        appear(message)
    }

    fun hide() {
        held = null
        removeCallbacks(expire)
        disappear()
    }

    private fun appear(message: String) {
        removeCallbacks(expire)
        text = message
        animate().cancel()
        if (visibility != VISIBLE && Ui.animations) {
            alpha = 0f
            translationY = Ui.px(12).toFloat()
        }
        visibility = VISIBLE
        if (Ui.animations) animate().alpha(1f).translationY(0f).setDuration(FADE_MS).withEndAction(null).start()
        else {
            alpha = 1f
            translationY = 0f
        }
    }

    private fun disappear() {
        if (visibility != VISIBLE) return
        animate().cancel()
        if (Ui.animations) animate().alpha(0f).setDuration(FADE_MS).withEndAction { visibility = GONE }.start()
        else visibility = GONE
    }

    companion object {
        private const val MESSAGE_MS = 4_000L
        private const val FADE_MS = 180L

        fun params() = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .apply { bottomMargin = Ui.px(27) }
    }
}
