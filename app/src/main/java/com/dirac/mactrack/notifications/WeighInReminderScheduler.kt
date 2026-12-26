package com.dirac.mactrack.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalTime
import java.time.ZonedDateTime

internal fun nextDailyAlarm(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

// One alarm at a time: the receiver sets the next one. A repeating alarm counts 24-hour steps, so it
// would drift from the chosen time when the clocks change.
object WeighInReminderScheduler {
    private const val REQUEST_CODE = 2002
    private const val WINDOW_MS = 10 * 60 * 1000L

    fun schedule(context: Context, time: LocalTime) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val next = nextDailyAlarm(ZonedDateTime.now(), time)
        am.setWindow(AlarmManager.RTC, next.toInstant().toEpochMilli(), WINDOW_MS, pendingIntent(context))
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, REQUEST_CODE, Intent(context, WeighInReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
