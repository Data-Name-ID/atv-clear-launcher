package tv.dom.home.ui

import android.content.Context
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.widget.TextView
import java.util.Locale

/** Общие размеры, цвета и шрифт. Размеры в dp: на стике 1 dp равен 2 точкам. */
object Ui {
    const val PLATE = 0xFF1B1E26.toInt()
    const val TEXT = 0xFFF2F3F5.toInt()
    const val TEXT_DIM = 0xFFA9ADB8.toInt()
    /** Текст на светлой выбранной строке. */
    const val ON_LIGHT = 0xFF0B0D12.toInt()
    const val ON_LIGHT_DIM = 0xFF565C69.toInt()
    const val PILL = 0x1AFFFFFF

    /** Интерфейс только русский, и дата должна быть русской при любом языке системы. */
    val locale: Locale = Locale.forLanguageTag("ru-RU")

    var density = 2f
        private set
    lateinit var regular: Typeface
        private set
    lateinit var medium: Typeface
        private set
    lateinit var semibold: Typeface
        private set

    fun init(context: Context) {
        density = context.resources.displayMetrics.density
        regular = font(context, 400)
        medium = font(context, 500)
        semibold = font(context, 600)
    }

    /** Плавные движения включены. Общее для всех частей экрана, меняется в настройках. */
    var animations = true

    /** Скругление плитки, в точках. */
    val tileRadius: Float get() = 11f * density

    fun px(dp: Int): Int = Math.round(dp * density)

    private fun font(context: Context, weight: Int): Typeface =
        Typeface.Builder(context.assets, "fonts/golos.ttf")
            .setFontVariationSettings("'wght' $weight").setWeight(weight).build() ?: Typeface.DEFAULT

    fun label(context: Context, sizeDp: Float, font: Typeface, color: Int) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp)
        typeface = font
        setTextColor(color)
        includeFontPadding = false
    }

    fun line(context: Context, sizeDp: Float, font: Typeface, color: Int) =
        label(context, sizeDp, font, color).apply { isSingleLine = true }

    fun textLayout(text: String, sizePx: Float, font: Typeface, color: Int, width: Int, lines: Int): StaticLayout {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG)
        paint.textSize = sizePx
        paint.typeface = font
        paint.color = color
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxOf(1, width))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build()
    }
}
