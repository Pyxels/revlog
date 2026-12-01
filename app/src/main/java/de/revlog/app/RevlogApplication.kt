package de.revlog.app

import android.app.Application
import de.revlog.app.notification.ReminderWorker

class RevlogApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannel()
        container.watchReminders()
        ReminderWorker.schedule(this)
    }
}
