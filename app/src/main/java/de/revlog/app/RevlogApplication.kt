package de.revlog.app

import android.app.Application
import de.revlog.app.notification.ReminderWorker
import de.revlog.app.recording.RideRecordingService

class RevlogApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val startedAt = System.currentTimeMillis()
        container = AppContainer(this)
        container.sweepAttachments(startedAt)
        container.restoreRecording()
        container.startWhatsNew()
        container.watchFeedback()
        RideRecordingService.createChannel(this)
        container.notifier.createChannel()
        container.autoRideNotifier.createChannel()
        container.autoRides.watch()
        container.watchReminders()
        ReminderWorker.schedule(this)
    }
}
