package com.dirac.mactrack.notifications

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class LogReminderTapTest {
    @Test
    fun tappingTheReminderReusesTheOpenActivityAndKeepsTheDraft() {
        val app = ApplicationProvider.getApplicationContext<MacTrackApplication>()
        val builder = app.ingredientBuilder
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var original: Activity? = null
            scenario.onActivity {
                original = it
                builder.add("reminder-test", "Apple")
            }
            // The tap resumes MainActivity whether Android reuses it or stacks a second one.
            val resumed = NextResumed()
            app.registerActivityLifecycleCallbacks(resumed)
            try {
                openAppPendingIntent(app).send()
                assertTrue("The reminder did not open the app", resumed.latch.await(20, TimeUnit.SECONDS))
            } finally {
                app.unregisterActivityLifecycleCallbacks(resumed)
            }
            assertSame(original, resumed.activity)
            assertEquals(listOf("reminder-test"), builder.items.value.map { it.foodId })
        }
        builder.startTask(null)
    }

    private class NextResumed : Application.ActivityLifecycleCallbacks {
        val latch = CountDownLatch(1)

        @Volatile
        var activity: Activity? = null

        override fun onActivityResumed(activity: Activity) {
            if (activity is MainActivity && latch.count > 0) {
                this.activity = activity
                latch.countDown()
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}
