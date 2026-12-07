package com.multiclone.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

enum class Compat { SUPPORTED, LIMITED, SELF, DEVICE_UNSUPPORTED }

object InstanceStatus {
    const val CONFIRMED = "CONFIRMED"
    const val PENDING = "PENDING"
    const val MISSING = "MISSING"
    const val PROFILE_UNAVAILABLE = "PROFILE_UNAVAILABLE"
}

@Entity(tableName = "apps", indices = [Index(value = ["packageName"], unique = true)])
data class AppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    /** Package name; the icon is loaded from PackageManager at display time. */
    val iconReference: String,
    val compatibilityStatus: String
)

@Entity(
    tableName = "instances",
    foreignKeys = [ForeignKey(
        entity = AppEntity::class, parentColumns = ["id"], childColumns = ["appId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("appId")]
)
data class InstanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appId: Long,
    val profileIdentifier: String,
    val instanceNumber: Int,
    val createdAt: Long,
    val lastLaunchedAt: Long?,
    val status: String
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val theme: String = "system",
    val language: String = "system",
    val notificationsEnabled: Boolean = false
)

@Dao
interface AppDao {
    @Query("SELECT * FROM apps ORDER BY appName COLLATE NOCASE")
    fun observeAll(): Flow<List<AppEntity>>

    @Query("SELECT * FROM apps")
    suspend fun all(): List<AppEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(app: AppEntity): Long

    @Query("DELETE FROM apps WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface InstanceDao {
    @Query("SELECT * FROM instances ORDER BY createdAt")
    fun observeAll(): Flow<List<InstanceEntity>>

    @Query("SELECT * FROM instances")
    suspend fun all(): List<InstanceEntity>

    @Query("SELECT COALESCE(MAX(instanceNumber), 0) FROM instances WHERE appId = :appId")
    suspend fun maxNumber(appId: Long): Int

    @Insert
    suspend fun insert(instance: InstanceEntity): Long

    @Query("UPDATE instances SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)

    @Query("UPDATE instances SET lastLaunchedAt = :time WHERE id = :id")
    suspend fun setLaunched(id: Long, time: Long)

    @Query("DELETE FROM instances WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun observe(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: SettingsEntity)
}

@Database(
    entities = [AppEntity::class, InstanceEntity::class, SettingsEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao
    abstract fun instanceDao(): InstanceDao
    abstract fun settingsDao(): SettingsDao
}
