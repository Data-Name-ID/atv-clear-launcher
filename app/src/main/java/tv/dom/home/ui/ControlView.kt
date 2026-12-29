package tv.dom.home.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import android.view.View

/** Правая часть строки: переключатель, варианты или стрелка на следующую страницу. */
class ControlView(context: Context) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 13f * Ui.density
        typeface = Ui.medium
    }
    private var control: Control = Control.None
    /** Строка выбрана: фон светлый, рисуем тёмным. */
    private var light = false

    fun bind(next: Control, selected: Boolean) {
        visibility = if (next == Control.None) GONE else VISIBLE
        if (next != control) requestLayout()
        control = next
        light = selected
        invalidate()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = when (val c = control) {
            Control.None -> 0f
            is Control.Link -> pen.measureText(linkText(c))
            is Control.Switch -> SWITCH_W * Ui.density
            is Control.Options -> c.names.sumOf { chip(it).toDouble() }.toFloat()
        }
        if ((control as? Control.Options)?.below == true) {
            return setMeasuredDimension(MeasureSpec.getSize(widthSpec), Ui.px(HEIGHT))
        }
        setMeasuredDimension(Math.ceil(w.toDouble()).toInt(), Ui.px(if (control is Control.Switch) SWITCH_H else HEIGHT))
    }

    override fun onDraw(canvas: Canvas) {
        when (val c = control) {
            Control.None -> Unit
            is Control.Link -> text(canvas, linkText(c), 0f, if (light) Ui.ON_LIGHT else Ui.TEXT_DIM)
            is Control.Switch -> drawSwitch(canvas, c.on)
            is Control.Options -> drawOptions(canvas, c)
        }
    }

    private fun drawSwitch(canvas: Canvas, on: Boolean) {
        val strong = if (light) Ui.ON_LIGHT else Ui.TEXT
        val r = height / 2f
        fill.color = if (on) strong else if (light) 0x40000000 else 0x33FFFFFF
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, fill)
        fill.color = if (light) Ui.TEXT else if (on) Ui.ON_LIGHT else Ui.TEXT_DIM
        canvas.drawCircle(if (on) width - r else r, r, r - Ui.px(3), fill)
    }

    private fun drawOptions(canvas: Canvas, c: Control.Options) {
        val r = 8f * Ui.density
        fill.color = if (light) 0x14000000 else 0x14FFFFFF
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, fill)
        var x = 0f
        c.names.forEachIndexed { i, name ->
            val w = if (c.below) width / c.names.size.toFloat() else chip(name)
            val chosen = i == c.index
            if (chosen) {
                fill.color = if (light) Ui.ON_LIGHT else 0x3DFFFFFF
                canvas.drawRoundRect(x, 0f, x + w, height.toFloat(), r, r, fill)
            }
            text(canvas, name, x + (w - pen.measureText(name)) / 2, if (chosen) Ui.TEXT else if (light) Ui.ON_LIGHT_DIM else Ui.TEXT_DIM)
            x += w
        }
    }

    private fun text(canvas: Canvas, text: String, x: Float, color: Int) {
        pen.color = color
        canvas.drawText(text, x, (height - pen.ascent() - pen.descent()) / 2f, pen)
    }

    private fun chip(name: String) = pen.measureText(name) + 2 * CHIP_PAD * Ui.density

    private fun linkText(c: Control.Link) = if (c.value.isEmpty()) "›" else "${c.value}  ›"

    private companion object {
        const val HEIGHT = 28
        const val CHIP_PAD = 9
        const val SWITCH_W = 36
        const val SWITCH_H = 21
    }
}
