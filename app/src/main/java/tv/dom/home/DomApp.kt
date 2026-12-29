package tv.dom.home

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import tv.dom.home.data.Repository
import tv.dom.home.ui.Ui

class DomApp : Application() {
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        Ui.init(this)
        repository = Repository(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // Во время обновления пакет ненадолго исчезает: ждём сообщения о замене.
                val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                if (intent.action == Intent.ACTION_PACKAGE_REMOVED && replacing) return
                repository.refresh(REFRESH_DELAY_MS)
            }
        }, filter)
    }

    private companion object {
        const val REFRESH_DELAY_MS = 300L
    }
}
