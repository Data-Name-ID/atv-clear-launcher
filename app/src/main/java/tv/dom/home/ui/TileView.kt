package tv.dom.home.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.text.StaticLayout
import android.view.View
import tv.dom.home.data.AppEntry

/** Плитка: готовая картинка, а пока её нет, тёмная подложка с названием. [mark] это значок в углу. */
@SuppressLint("ViewConstructor")
class TileView(context: Context, app: AppEntry, private val mark: Drawable) : View(context) {
    private val plate = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Ui.PLATE }
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
    private val bounds = Rect()
    private var text: StaticLayout? = null
    private var art: Bitmap? = null

    /** Приложение стоит на главном: в углу есть значок. */
    private var marked = false
    /** Размер значка: 0 нет, 1 виден целиком. */
    private var markSize = 0f
    private var markMotion: ValueAnimator? = null

    /** Состояние запуска поверх картинки. */
    var badge: LaunchBadge? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Ширина картинки, которая запрошена или показана, 0 если никакая. */
    var artWidth = 0
    var app: AppEntry = app
        private set

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        outlineProvider = null
        contentDescription = app.label
    }

    fun setMarked(on: Boolean, animate: Boolean) {
        if (on == marked) return
        marked = on
        markMotion?.cancel()
        val to = if (on) 1f else 0f
        if (!animate) {
            markSize = to
            return invalidate()
        }
        markMotion = ValueAnimator.ofFloat(markSize, to).apply {
            duration = MARK_MS
            addUpdateListener {
                markSize = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun bind(next: AppEntry) {
        if (next == app) return
        // Старая картинка остаётся на экране, пока не готова новая.
        if (next.updated != app.updated || next.label != app.label) artWidth = 0
        app = next
        contentDescription = next.label
        text = null
        invalidate()
    }

    fun setArt(bitmap: Bitmap, color: Int) {
        app = app.copy(color = color)
        if (bitmap.width != artWidth) return
        art = bitmap
        invalidate()
    }

    fun dropArt() {
        artWidth = 0
        if (art == null) return
        art = null
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        text = null
    }

    override fun onDraw(canvas: Canvas) {
        drawTile(canvas)
        if (markSize > 0f) drawMark(canvas)
        val status = badge ?: return
        status.draw(canvas, width.toFloat(), height.toFloat())
        if (Ui.animations) postInvalidateOnAnimation()
    }

    private fun drawMark(canvas: Canvas) {
        val x = width - Ui.px(16)
        val y = Ui.px(16)
        val r = Ui.px(10) * markSize
        plate.color = MARK_BACK
        canvas.drawCircle(x.toFloat(), y.toFloat(), r, plate)
        plate.color = Ui.PLATE
        val half = Math.round(Ui.px(6) * markSize)
        mark.setBounds(x - half, y - half, x + half, y + half)
        mark.draw(canvas)
    }

    private fun drawTile(canvas: Canvas) {
        val bitmap = art
        if (bitmap != null) {
            if (bitmap.width == width) canvas.drawBitmap(bitmap, 0f, 0f, filter)
            else canvas.drawBitmap(bitmap, null, bounds.apply { set(0, 0, width, height) }, filter)
            return
        }
        val r = Ui.tileRadius
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, plate)
        val pad = height * 0.15f
        val label = text ?: Ui.textLayout(app.label, height * 0.14f, Ui.semibold, Ui.TEXT_DIM, (width - 2 * pad).toInt(), 2)
            .also { text = it }
        canvas.save()
        canvas.translate(pad, (height - label.height) / 2f)
        label.draw(canvas)
        canvas.restore()
    }

    private companion object {
        const val MARK_MS = 180L
        const val MARK_BACK = 0xD90B0D12.toInt()
    }
}
