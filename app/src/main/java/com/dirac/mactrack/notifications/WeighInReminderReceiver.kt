package com.dirac.mactrack.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.MainActivity
import com.dirac.mactrack.data.entity.WeightEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.time.LocalDate

private const val WEIGH_IN_CHANNEL_ID = "weigh_in_reminder"
private const val WEIGH_IN_NOTIFICATION_ID = 1002
private const val OPEN_WEIGHT_REQUEST_CODE = 2002

// Android allows a receiver about 10 seconds.
private const val DATABASE_TIMEOUT_MS = 8_000L

internal fun needsWeighIn(weights: List<WeightEntry>, today: LocalDate): Boolean =
    weights.none { it.date == today.toString() && it.isUsableOn(today) }

// Fired by WeighInReminderScheduler. Sets tomorrow's alarm, then reminds only if today has no weigh-in.
class WeighInReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as MacTrackApplication
        val settings = app.themeRepository
        if (!settings.weighInReminderEnabled.value) return
        WeighInReminderScheduler.schedule(app, settings.weighInReminderTime.value)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val weights = withTimeout(DATABASE_TIMEOUT_MS) { app.weightRepository.getAllWeights().first() }
                if (needsWeighIn(weights, LocalDate.now()) && settings.weighInReminderEnabled.value) notify(app)
            } catch (e: Exception) {
                Log.w("WeighInReminder", "Could not check today's weigh-in", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun notify(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(WEIGH_IN_CHANNEL_ID, "Weigh-in reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, OPEN_WEIGHT_REQUEST_CODE, MainActivity.openWeightIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, WEIGH_IN_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Time to weigh in")
            .setContentText("Tap to log today's weight.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(WEIGH_IN_NOTIFICATION_ID, notification)
    }
}
