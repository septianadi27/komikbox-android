package id.septianadi27.komikbox.data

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

enum class ReadingStatus(val raw: String, val label: String) {
    READING("reading", "Sedang dibaca"),
    READ_LATER("later", "Baca nanti"),
    COMPLETED("completed", "Selesai"),
    DROP("drop", "Berhenti");

    companion object {
        fun from(raw: String?): ReadingStatus = entries.firstOrNull { it.raw == raw } ?: READING
    }
}

enum class DownloadState(val raw: String) { QUEUED("queued"), DOWNLOADING("downloading"), DONE("done"), FAILED("failed") }

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val mangaId: String,
    val title: String,
    val coverUrl: String?,
    val statusRaw: String = ReadingStatus.READING.raw,
    val latestChapterNumber: Double? = null,
    val latestChapterId: String? = null,
    val seenChapterNumber: Double? = null,
    val totalChapters: Int? = null,
    val muted: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val status: ReadingStatus get() = ReadingStatus.from(statusRaw)
    val hasUpdate: Boolean get() = !muted && latestChapterNumber != null && seenChapterNumber != null && latestChapterNumber > seenChapterNumber
}

@Entity(tableName = "progress")
data class ProgressEntity(
    @PrimaryKey val chapterId: String,
    val mangaId: String,
    val mangaTitle: String,
    val coverUrl: String?,
    val chapterNumber: Double,
    val totalChapters: Int? = null,
    val pageIndex: Int = 0,
    val pageOffset: Float = 0f,
    val pageCount: Int = 0,
    val completed: Boolean = false,
    val nextChapterId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val chapterId: String,
    val mangaId: String,
    val mangaTitle: String,
    val chapterNumber: Double,
    val totalChapters: Int? = null,
    val quality: String = "normal",
    val pageCount: Int = 0,
    val byteSize: Long = 0,
    val pageWidths: String = "",
    val pageHeights: String = "",
    val stateRaw: String = DownloadState.QUEUED.raw,
    val error: String? = null,
    val orderedChapterIds: String = "",
    val downloadedAt: Long = System.currentTimeMillis()
) {
    val state: DownloadState get() = DownloadState.entries.firstOrNull { it.raw == stateRaw } ?: DownloadState.QUEUED
}

@Entity(tableName = "searches")
data class SearchEntity(
    @PrimaryKey val query: String,
    val at: Long = System.currentTimeMillis()
)

@Dao
interface LibraryDao {
    @Query("SELECT * FROM bookmarks ORDER BY updatedAt DESC") fun bookmarks(): Flow<List<BookmarkEntity>>
    @Query("SELECT * FROM bookmarks WHERE mangaId = :id") suspend fun bookmark(id: String): BookmarkEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBookmark(item: BookmarkEntity)
    @Query("DELETE FROM bookmarks WHERE mangaId = :id") suspend fun deleteBookmark(id: String)

    @Query("SELECT * FROM progress ORDER BY updatedAt DESC") fun progress(): Flow<List<ProgressEntity>>
    @Query("SELECT * FROM progress WHERE chapterId = :id") suspend fun progressRow(id: String): ProgressEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProgress(item: ProgressEntity)
    @Query("DELETE FROM progress WHERE chapterId = :id") suspend fun deleteProgress(id: String)
    @Query("DELETE FROM progress") suspend fun deleteAllProgress()

    @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC") fun downloads(): Flow<List<DownloadEntity>>
    @Query("SELECT * FROM downloads WHERE chapterId = :id") suspend fun downloadRow(id: String): DownloadEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putDownload(item: DownloadEntity)
    @Query("DELETE FROM downloads WHERE chapterId = :id") suspend fun deleteDownload(id: String)

    @Query("SELECT * FROM searches ORDER BY at DESC LIMIT 20") fun searches(): Flow<List<SearchEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSearch(item: SearchEntity)
    @Query("DELETE FROM searches WHERE query = :q") suspend fun deleteSearch(q: String)
    @Query("DELETE FROM searches") suspend fun clearSearches()
}

@Database(entities = [BookmarkEntity::class, ProgressEntity::class, DownloadEntity::class, SearchEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LibraryDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "komikbox.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
