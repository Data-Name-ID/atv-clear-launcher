package tv.dom.home.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock

/** Поверх плитки, пока запуск ждёт VPN: затемнение, бегущий круг и что сейчас происходит. */
class LaunchBadge(private val title: String, var note: String) {
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SHADE }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    fun draw(canvas: Canvas, w: Float, h: Float) {
        val corner = Ui.tileRadius
        canvas.drawRoundRect(0f, 0f, w, h, corner, corner, shade)
        val r = h * 0.12f
        val y = h * 0.3f
        ring.strokeWidth = r * 0.24f
        ring.color = RING
        canvas.drawCircle(w / 2, y, r, ring)
        ring.color = Ui.TEXT
        val turn = if (Ui.animations) SystemClock.uptimeMillis() % TURN_MS * 360f / TURN_MS else 0f
        canvas.drawArc(w / 2 - r, y - r, w / 2 + r, y + r, turn - 90, 100f, false, ring)
        text(canvas, title, w / 2, h * 0.65f, h * 0.14f, true)
        text(canvas, note, w / 2, h * 0.83f, h * 0.12f, false)
    }

    private fun text(canvas: Canvas, text: String, x: Float, y: Float, size: Float, main: Boolean) {
        pen.textSize = size
        pen.typeface = if (main) Ui.semibold else Ui.medium
        pen.color = if (main) Ui.TEXT else Ui.TEXT_DIM
        canvas.drawText(text, x, y, pen)
    }

    private companion object {
        const val SHADE = 0xD90B0D12.toInt()
        const val RING = 0x33FFFFFF
        const val TURN_MS = 900L
    }
}
