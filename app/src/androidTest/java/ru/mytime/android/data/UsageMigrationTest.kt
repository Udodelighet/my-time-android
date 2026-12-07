package ru.mytime.android.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UsageMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun preservesRecordedUsageAndAddsAppCatalog() {
        val filename = "migration-test"
        val context = instrumentation.targetContext
        context.deleteDatabase(filename)
        val file = context.getDatabasePath(filename)
        file.parentFile?.mkdirs()
        val path = "ru.mytime.android.data.UsageDatabase/1.json"
        val schema = instrumentation.context.assets.open(path).bufferedReader().use {
            JSONObject(it.readText()).getJSONObject("database")
        }
        val versionOne = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            val entities = schema.getJSONArray("entities")
            for (index in 0 until entities.length()) {
                val entity = entities.getJSONObject(index)
                versionOne.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (index in 0 until setup.length()) versionOne.execSQL(setup.getString(index))

            versionOne.execSQL("INSERT INTO RecordedSlice(start, end, owner) VALUES (10, 30, 'sample.app')")
            versionOne.execSQL("INSERT INTO RecordedUnlock(time) VALUES (12)")
            versionOne.execSQL("INSERT INTO ImportState(id,cursor,wallTime,elapsedTime,boot,floor,sawKeyguard) VALUES (0,30,31,20,1,0,1)")
            versionOne.version = 1
        } finally {
            versionOne.close()
        }

        val database = Room.databaseBuilder(context, UsageDatabase::class.java, filename)
            .addMigrations(UsageDatabase.MIGRATION_1_2)
            .build()
        try {
            runBlocking {
                val dao = database.usage()
                assertEquals(listOf(RecordedSlice(10, 30, "sample.app")), dao.slices(0, 40))
                assertEquals(listOf(12L), dao.unlocks(0, 40))
                assertEquals(30L, dao.state()?.cursor)
                assertNull(dao.state()?.sampledScreen)
                assertTrue(dao.apps().isEmpty())
                val app = ObservedApp("sample.app", "Sample", "STUDY")
                dao.putApps(listOf(app))
                assertEquals(listOf(app), dao.apps())
            }
        } finally {
            database.close()
        }
    }
}
