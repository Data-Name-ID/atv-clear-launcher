package tv.dom.home.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View

/** Единственная рамка фокуса: переезжает между плитками и кнопками, меняя размер и скругление. */
class FrameView(context: Context) : View(context) {
    private val stroke = 2f * Ui.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = NORMAL
    }
    private val x = Spring { translationX = it }
    private val y = Spring { translationY = it }
    private val w = Spring { invalidate() }
    private val h = Spring { invalidate() }
    private val r = Spring { invalidate() }

    /** [box] это сама плитка или кнопка, рамка ложится снаружи с зазором. */
    fun moveTo(box: Rect, radius: Float, gap: Int, animate: Boolean) {
        val out = gap + stroke
        x.to(box.left - out, animate)
        y.to(box.top - out, animate)
        w.to(box.width() + 2 * out, animate)
        h.to(box.height() + 2 * out, animate)
        r.to(radius + gap + stroke / 2, animate)
    }

    /** Страница под рамкой прокрутилась на [dy], а на экране рамка осталась там же. */
    fun shift(dy: Float) = y.to(y.value + dy, false)

    fun setMoving(moving: Boolean) {
        paint.color = if (moving) MOVING else NORMAL
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val half = stroke / 2
        canvas.drawRoundRect(half, half, w.value - half, h.value - half, r.value, r.value, paint)
    }

    private companion object {
        const val NORMAL = 0xFFFFFFFF.toInt()
        const val MOVING = 0xFFF5C542.toInt()
    }
}
