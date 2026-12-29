package tv.dom.home.ui

import android.view.View
import android.view.ViewGroup

/** Как плитки переезжают, появляются и исчезают, когда меняется состав экрана. */
class TileMotion {
    /** Те же пружины, что у рамки: плитка и рамка вокруг неё едут вместе. */
    private class Place(view: View) {
        val x = Spring { view.translationX = it }
        val y = Spring { view.translationY = it }
    }

    private val places = HashMap<View, Place>()
    private val leaving = HashSet<View>()

    fun put(view: View, x: Int, y: Int, animate: Boolean) {
        val place = places.getOrPut(view) { Place(view) }
        place.x.to(x.toFloat(), animate)
        place.y.to(y.toFloat(), animate)
    }

    /** Плитка сменила родителя: её место сдвинулось на [dx], а на экране она осталась там же. */
    fun shift(view: View, dx: Float) {
        places[view]?.x?.let { it.to(it.value + dx, false) }
    }

    /** Убирает плитку сразу. */
    fun remove(view: View) {
        places.remove(view)?.let {
            it.x.to(it.x.value, false)
            it.y.to(it.y.value, false)
        }
        leaving -= view
        (view.parent as ViewGroup?)?.removeView(view)
    }

    /** Место для новой плитки освобождают соседи, поэтому она проявляется чуть позже. */
    fun appear(view: View) {
        view.alpha = 0f
        view.scaleX = SMALL
        view.scaleY = SMALL
        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(WAIT_MS).setDuration(SHOW_MS).start()
        view.animate().startDelay = 0
    }

    fun leave(view: View) {
        leaving += view
        view.translationZ = 0f
        view.animate().cancel()
        view.animate().alpha(0f).scaleX(SMALL).scaleY(SMALL).setDuration(LEAVE_MS)
            .withEndAction { remove(view) }.start()
    }

    /** Экран показан заново: исчезающим плиткам на нём не место. */
    fun finishLeaving() {
        for (view in leaving.toList()) {
            view.animate().cancel()
            remove(view)
        }
    }

    private companion object {
        const val SHOW_MS = 200L
        const val LEAVE_MS = 180L
        const val WAIT_MS = 70L
        const val SMALL = 0.8f
    }
}
