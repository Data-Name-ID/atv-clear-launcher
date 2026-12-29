package tv.dom.home.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import tv.dom.home.R

/** Последняя плитка главного: открывает список, из которого на него добавляют приложения. */
class AddView(context: Context) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x12FFFFFF }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2.5f * Ui.density
        color = Ui.TEXT_DIM
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        outlineProvider = null
        contentDescription = context.getString(R.string.add_app)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val corner = Ui.tileRadius
        canvas.drawRoundRect(0f, 0f, w, h, corner, corner, fill)
        val arm = h * 0.13f
        canvas.drawLine(w / 2 - arm, h / 2, w / 2 + arm, h / 2, pen)
        canvas.drawLine(w / 2, h / 2 - arm, w / 2, h / 2 + arm, pen)
    }
}
