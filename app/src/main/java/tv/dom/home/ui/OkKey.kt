package tv.dom.home.ui

import android.view.KeyEvent

/** Различает короткое и долгое OK. Отпускание без нажатия, начатого здесь, не считается. */
class OkKey {
    private var down = false

    fun handle(event: KeyEvent, onClick: () -> Unit, onLong: () -> Unit): Boolean {
        if (event.keyCode !in KEYS) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN ->
                if (event.repeatCount == 0) down = true
                else if (down && event.isLongPress) {
                    down = false
                    onLong()
                }
            KeyEvent.ACTION_UP -> if (down) {
                down = false
                if (!event.isCanceled) onClick()
            }
        }
        return true
    }

    fun reset() { down = false }

    private companion object {
        val KEYS = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)
    }
}
