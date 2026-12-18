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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    VERIFYING,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val appId: String,
    val appName: String,
    val packageName: String,
    val developerName: String,
    val iconUrl: String,
    val versionName: String,
    val versionCode: Long,
    val downloadUrl: String,
    val expectedSha256: String,
    val actualSha256: String,
    val sha256Verified: Boolean,
    val metadataVerified: Boolean,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val localFilePath: String,
    val errorMessage: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    val downloadStatus: DownloadStatus
        get() = DownloadStatus.entries.firstOrNull { it.name == status } ?: DownloadStatus.QUEUED

    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE appId = :appId ORDER BY updatedAtMillis DESC LIMIT 1")
    fun observeLatestForApp(appId: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearCompleted()
}

@Database(
    entities = [DownloadEntity::class],
    version = 3,
    exportSchema = false
)
abstract class ApkWorldDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var instance: ApkWorldDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `local_accounts`")
                db.execSQL("DROP TABLE IF EXISTS `local_uploaded_apps`")
                db.execSQL("DROP TABLE IF EXISTS `local_reviews`")
                db.execSQL("DROP TABLE IF EXISTS `local_notifications`")
            }
        }

        fun getInstance(context: Context): ApkWorldDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApkWorldDatabase::class.java,
                    "apk_world.db"
                ).addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
