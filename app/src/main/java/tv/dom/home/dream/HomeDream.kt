package tv.dom.home.dream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.service.dreams.DreamService
import tv.dom.home.DomApp
import tv.dom.home.ui.ClockText

/** Системная заставка «Дома». Каждый раз показывает случайную картину. */
class HomeDream : DreamService() {
    private var screen: DreamScreen? = null
    private val prefs get() = (application as DomApp).repository.prefs

    private val ticks = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = update()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        // По умолчанию у заставки урезанная глубина цвета, и небо идёт ступеньками.
        window.setFormat(PixelFormat.RGBA_8888)
        screen = DreamScreen(this, Scene.next(), prefs.animations).also(::setContentView)
        update()
        registerReceiver(ticks, IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
    }

    override fun onDetachedFromWindow() {
        unregisterReceiver(ticks)
        screen?.stop()
        screen = null
        super.onDetachedFromWindow()
    }

    private fun update() {
        screen?.update(ClockText.time(this, prefs.clock), ClockText.fullDate())
    }
}
