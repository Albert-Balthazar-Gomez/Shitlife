package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "save_slots")
data class SaveSlotEntity(
    @PrimaryKey val slotId: String = "primary",
    val characterName: String,
    val age: Int,
    val netWorth: Double,
    val isAlive: Boolean,
    val stateJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "hall_of_fame")
data class HallOfFameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val characterName: String,
    val age: Int,
    val netWorth: Double,
    val deathCause: String,
    val fame: Int,
    val karma: Int,
    val generation: Int,
    val achievementsCount: Int,
    val countryName: String,
    val recordedAt: Long = System.currentTimeMillis()
)

@Dao
interface SaveSlotDao {
    @Query("SELECT * FROM save_slots WHERE slotId = :slotId LIMIT 1")
    fun observeSaveSlot(slotId: String = "primary"): Flow<SaveSlotEntity?>

    @Query("SELECT * FROM save_slots WHERE slotId = :slotId LIMIT 1")
    suspend fun getSaveSlot(slotId: String = "primary"): SaveSlotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSaveSlot(entity: SaveSlotEntity)

    @Query("DELETE FROM save_slots WHERE slotId = :slotId")
    suspend fun deleteSaveSlot(slotId: String = "primary")
}

@Dao
interface HallOfFameDao {
    @Query("SELECT * FROM hall_of_fame ORDER BY netWorth DESC LIMIT 50")
    fun observeLeaderboard(): Flow<List<HallOfFameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: HallOfFameEntity)

    @Query("DELETE FROM hall_of_fame")
    suspend fun clearAll()
}

@Database(
    entities = [SaveSlotEntity::class, HallOfFameEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ShitLifeDatabase : RoomDatabase() {
    abstract fun saveSlotDao(): SaveSlotDao
    abstract fun hallOfFameDao(): HallOfFameDao

    companion object {
        @Volatile
        private var INSTANCE: ShitLifeDatabase? = null

        fun getInstance(context: Context): ShitLifeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShitLifeDatabase::class.java,
                    "shitlife.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
