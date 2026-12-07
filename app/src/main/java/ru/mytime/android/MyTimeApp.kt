package ru.mytime.android

import android.app.Application
import android.content.Context
import androidx.room.Room
import ru.mytime.android.data.AppCatalog
import ru.mytime.android.data.SettingsStore
import ru.mytime.android.data.UsageDatabase
import ru.mytime.android.data.UsageImporter
import ru.mytime.android.data.UsageRepository

class MyTimeApp : Application() {
    val catalog by lazy { AppCatalog(this) }
    val settings by lazy { SettingsStore(this) }
    private val database by lazy {
        Room.databaseBuilder(this, UsageDatabase::class.java, "my-time.db")
            .addMigrations(UsageDatabase.MIGRATION_1_2)
            .build()
    }
    val importer by lazy { UsageImporter(this, database, catalog) }
    val repository by lazy { UsageRepository(database, catalog) }
}

val Context.myTimeApp: MyTimeApp get() = applicationContext as MyTimeApp
