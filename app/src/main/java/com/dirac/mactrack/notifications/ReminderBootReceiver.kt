package com.dirac.mactrack.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dirac.mactrack.MacTrackApplication

// Android clears alarms at shutdown. Restore the schedule after unlock without posting a reminder now.
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as MacTrackApplication
        if (app.themeRepository.reminderEnabled.value) {
            ReminderScheduler.schedule(app)
        }
        if (app.themeRepository.weighInReminderEnabled.value) {
            WeighInReminderScheduler.schedule(app, app.themeRepository.weighInReminderTime.value)
        }
    }
}
