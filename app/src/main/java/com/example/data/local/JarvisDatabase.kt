package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CommandLogDao {
    @Query("SELECT * FROM encrypted_command_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeLogs(): Flow<List<EncryptedCommandLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entity: EncryptedCommandLogEntity): Long

    @Query("DELETE FROM encrypted_command_logs WHERE id = :id")
    suspend fun deleteLogById(id: Long)

    @Query("DELETE FROM encrypted_command_logs")
    suspend fun clearAllLogs()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM encrypted_memories ORDER BY createdAt DESC")
    fun observeMemories(): Flow<List<EncryptedMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(entity: EncryptedMemoryEntity): Long

    @Query("DELETE FROM encrypted_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM encrypted_memories")
    suspend fun clearAllMemories()
}

@Dao
interface SmartDeviceDao {
    @Query("SELECT * FROM smart_home_devices ORDER BY room ASC, name ASC")
    fun observeDevices(): Flow<List<SmartHomeDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(entity: SmartHomeDeviceEntity): Long

    @Update
    suspend fun updateDevice(entity: SmartHomeDeviceEntity)

    @Query("DELETE FROM smart_home_devices WHERE id = :id")
    suspend fun deleteDeviceById(id: Long)
}

@Database(
    entities = [
        EncryptedCommandLogEntity::class,
        EncryptedMemoryEntity::class,
        SmartHomeDeviceEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun commandLogDao(): CommandLogDao
    abstract fun memoryDao(): MemoryDao
    abstract fun smartDeviceDao(): SmartDeviceDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisDatabase? = null

        fun getInstance(context: Context): JarvisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "jarvis_encrypted_vault.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
