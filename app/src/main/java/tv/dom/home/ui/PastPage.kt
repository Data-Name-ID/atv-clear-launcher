package tv.dom.home.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Picture
import android.view.View

/**
 * Страница, которую перелистнули: запись её рисования, а не точек. Плитки с неё уже стоят на новой странице,
 * а запись держит только ссылки на их картинки, поэтому снимок ничего не стоит ни памяти, ни видеочипу.
 */
class PastPage(context: Context) : View(context) {
    private var picture: Picture? = null

    init {
        visibility = GONE
    }

    /** Запоминает [page] так, как она видна на экране, прокрученная на [scroll]. */
    fun take(page: View, scroll: Float) {
        val next = Picture()
        val canvas = next.beginRecording(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        canvas.translate(0f, scroll)
        page.draw(canvas)
        next.endRecording()
        picture = next
        visibility = VISIBLE
        invalidate()
    }

    fun clear() {
        if (picture == null) return
        picture = null
        visibility = GONE
    }

    override fun onDraw(canvas: Canvas) {
        picture?.let(canvas::drawPicture)
    }
}
