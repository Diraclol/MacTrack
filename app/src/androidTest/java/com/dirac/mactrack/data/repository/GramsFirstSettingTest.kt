package com.dirac.mactrack.data.repository

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GramsFirstSettingTest {
    // A separate file, so the app's own settings are not touched.
    private val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            super.getSharedPreferences("grams_first_test", mode)
    }

    @Test
    fun gramsFirstIsOffByDefaultAndPersists() {
        context.getSharedPreferences("", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(ThemeRepository(context).gramsFirst.value)
        ThemeRepository(context).setGramsFirst(true)
        assertTrue(ThemeRepository(context).gramsFirst.value)
        context.deleteSharedPreferences("grams_first_test")
    }
}
