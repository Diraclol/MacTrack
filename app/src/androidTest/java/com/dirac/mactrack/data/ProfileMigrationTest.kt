package com.dirac.mactrack.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.repository.UserProfileRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileMigrationTest {
    @Test
    fun migrationPreservesProfileAndNameSurvivesReassessment() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "profile-migration-test.db"
        context.deleteDatabase(name)
        val path = context.getDatabasePath(name)
        path.parentFile!!.mkdirs()
        val schema = InstrumentationRegistry.getInstrumentation().context.assets
            .open("schema-v8.json").bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
            }
            old.execSQL("INSERT INTO user_profile VALUES (0, 'MALE', 30, 80.0, 180.0, 'MODERATE', 'MAINTAIN', 'MODERATE', 'MODERATE', 123, 20.0)")
            old.version = 8
        }
        val database = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_8_9, MIGRATION_9_10).build()
        try {
            val dao = database.userProfileDao()
            val original = dao.getProfileOnce()!!
            assertNull(original.name)
            assertEquals(80.0, original.weightKg, 0.0)
            assertEquals(20.0, original.bodyFatPct!!, 0.0)
            val repository = UserProfileRepository(dao)
            repository.setName("  Daniel  ")
            assertEquals("Daniel", dao.getProfileOnce()!!.name)
            repository.saveProfile(original.copy(age = 31, bodyFatPct = null))
            assertEquals("Daniel", dao.getProfileOnce()!!.name)
            assertEquals(20.0, dao.getProfileOnce()!!.bodyFatPct!!, 0.0)
            val backup = com.dirac.mactrack.data.backup.BackupManager(database)
            val exported = backup.exportJson()
            repository.setName("  ")
            assertNull(dao.getProfileOnce()!!.name)
            backup.importJson(exported)
            assertEquals("Daniel", dao.getProfileOnce()!!.name)
            val legacy = JSONObject(exported).apply { getJSONObject("profile").remove("name") }
            backup.importJson(legacy.toString())
            assertNull(dao.getProfileOnce()!!.name)
            assertEquals(31, dao.getProfileOnce()!!.age)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
