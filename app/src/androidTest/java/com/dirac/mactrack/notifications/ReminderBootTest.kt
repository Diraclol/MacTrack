package com.dirac.mactrack.notifications

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReminderBootTest {
    @Test
    fun bootOnlyRoutesToThePrivateSchedulerReceiver() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            pm.checkPermission(Manifest.permission.RECEIVE_BOOT_COMPLETED, context.packageName)
        )

        val boot = Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(context.packageName)
        val receivers = pm.queryBroadcastReceivers(boot, 0)
            .map { it.activityInfo }
            .filter { it.name.startsWith(context.packageName) }
        assertEquals(listOf(ReminderBootReceiver::class.java.name), receivers.map { it.name })
        assertFalse(receivers.single().exported)
    }
}
