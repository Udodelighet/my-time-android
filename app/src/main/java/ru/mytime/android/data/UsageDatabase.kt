package ru.mytime.android.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity
data class RecordedSlice(@PrimaryKey val start: Long, val end: Long, val owner: String?)

@Entity
data class RecordedUnlock(@PrimaryKey val time: Long)

@Entity
data class ObservedApp(
    @PrimaryKey val packageName: String,
    val label: String,
    val category: String,
)

@Entity
data class ImportState(
    @PrimaryKey val id: Int = 0,
    val cursor: Long,
    val wallTime: Long,
    val elapsedTime: Long,
    val boot: Int,
    val floor: Long,
    val sawKeyguard: Boolean,
    val sampledScreen: Int? = null,
)

@Dao
interface UsageDao {
    @Query("SELECT * FROM ImportState WHERE id = 0")
    suspend fun state(): ImportState?

    @Query("SELECT * FROM ImportState WHERE id = 0")
    fun observeState(): Flow<ImportState?>

    @Query("SELECT * FROM RecordedSlice WHERE start < :end AND end > :start ORDER BY start")
    suspend fun slices(start: Long, end: Long): List<RecordedSlice>

    @Query("SELECT time FROM RecordedUnlock WHERE time >= :start AND time < :end ORDER BY time")
    suspend fun unlocks(start: Long, end: Long): List<Long>

    @Query("SELECT * FROM ObservedApp")
    suspend fun apps(): List<ObservedApp>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSlices(slices: List<RecordedSlice>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun putUnlocks(unlocks: List<RecordedUnlock>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putApps(apps: List<ObservedApp>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putState(state: ImportState)
}

@Database(
    entities = [RecordedSlice::class, RecordedUnlock::class, ObservedApp::class, ImportState::class],
    version = 2,
    exportSchema = true,
)
abstract class UsageDatabase : RoomDatabase() {
    abstract fun usage(): UsageDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ImportState` ADD COLUMN `sampledScreen` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ObservedApp` (" +
                        "`packageName` TEXT NOT NULL, `label` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, PRIMARY KEY(`packageName`))",
                )
            }
        }
    }
}
