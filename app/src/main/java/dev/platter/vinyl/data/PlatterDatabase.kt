package dev.platter.vinyl.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_crates")
data class UserCrateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "cover_art_uri")
    val coverArtUri: String? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "crate_track_cross_ref",
    primaryKeys = ["crate_id", "track_id"],
    foreignKeys = [
        ForeignKey(
            entity = UserCrateEntity::class,
            parentColumns = ["id"],
            childColumns = ["crate_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["crate_id"]),
        Index(value = ["track_id"])
    ]
)
data class CrateTrackCrossRef(
    @ColumnInfo(name = "crate_id")
    val crateId: Long,
    @ColumnInfo(name = "track_id")
    val trackId: Long,
    val position: Int = 0,
    @ColumnInfo(name = "added_at_ms")
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey
    @ColumnInfo(name = "track_id")
    val trackId: Long,
    @ColumnInfo(name = "added_at_ms")
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "track_id")
    val trackId: Long,
    @ColumnInfo(name = "last_played_at_ms")
    val lastPlayedAtMs: Long,
    @ColumnInfo(name = "play_count")
    val playCount: Int = 1
)

@Entity(tableName = "album_color_cache")
data class AlbumColorCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "album_id")
    val albumId: Long,
    @ColumnInfo(name = "dominant_color_argb")
    val dominantColorArgb: Int? = null,
    @ColumnInfo(name = "vibrant_color_argb")
    val vibrantColorArgb: Int? = null,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "artwork_fetch_cache")
data class ArtworkFetchCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "album_key")
    val albumKey: String,
    @ColumnInfo(name = "local_file_path")
    val localFilePath: String? = null,
    val status: String, // "FOUND" or "MISS"
    @ColumnInfo(name = "source_url")
    val sourceUrl: String? = null,
    @ColumnInfo(name = "checked_at_ms")
    val checkedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "listening_events",
    indices = [
        Index(value = ["track_id"]),
        Index(value = ["epoch_day"]),
        Index(value = ["session_id"]),
        Index(value = ["started_at_ms"])
    ]
)
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "track_id")
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "",
    @ColumnInfo(name = "started_at_ms")
    val startedAtMs: Long,
    @ColumnInfo(name = "duration_listened_ms")
    val durationListenedMs: Long = 0L,
    @ColumnInfo(name = "day_of_week")
    val dayOfWeek: Int, // 1=Mon..7=Sun
    @ColumnInfo(name = "hour_of_day")
    val hourOfDay: Int, // 0..23
    @ColumnInfo(name = "epoch_day")
    val epochDay: Long,
    @ColumnInfo(name = "session_id")
    val sessionId: Long = 0L
)

@Entity(tableName = "listening_sessions")
data class ListeningSessionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "session_id")
    val sessionId: Long = 0L,
    @ColumnInfo(name = "started_at_ms")
    val startedAtMs: Long,
    @ColumnInfo(name = "ended_at_ms")
    val endedAtMs: Long,
    @ColumnInfo(name = "total_listen_ms")
    val totalListenMs: Long = 0L,
    @ColumnInfo(name = "track_count")
    val trackCount: Int = 1
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "track_key")
    val trackKey: String,
    @ColumnInfo(name = "local_file_path")
    val localFilePath: String? = null,
    @ColumnInfo(name = "is_synced")
    val isSynced: Boolean = false,
    val status: String, // "FOUND" or "MISS"
    val source: String? = null,
    @ColumnInfo(name = "checked_at_ms")
    val checkedAtMs: Long = System.currentTimeMillis()
)

data class TrackPlayCountTuple(
    @ColumnInfo(name = "track_id")
    val trackId: Long,
    @ColumnInfo(name = "play_count")
    val playCount: Int
)

@Dao
interface UserCrateDao {
    @Query("SELECT * FROM user_crates ORDER BY created_at_ms DESC")
    fun observeAllCrates(): Flow<List<UserCrateEntity>>

    @Query("SELECT * FROM crate_track_cross_ref ORDER BY position ASC, added_at_ms ASC")
    fun observeAllCrossRefs(): Flow<List<CrateTrackCrossRef>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM crate_track_cross_ref WHERE crate_id = :crateId")
    suspend fun getNextPosition(crateId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrate(crate: UserCrateEntity): Long

    @Query("UPDATE user_crates SET name = :name, description = :description WHERE id = :crateId")
    suspend fun updateCrateDetails(crateId: Long, name: String, description: String)

    @Query("UPDATE user_crates SET cover_art_uri = :coverArtUri WHERE id = :crateId")
    suspend fun updateCrateCover(crateId: Long, coverArtUri: String?)

    @Query("DELETE FROM user_crates WHERE id = :crateId")
    suspend fun deleteCrateById(crateId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrackRef(ref: CrateTrackCrossRef): Long

    @Query("DELETE FROM crate_track_cross_ref WHERE crate_id = :crateId AND track_id = :trackId")
    suspend fun removeTrackFromCrate(crateId: Long, trackId: Long)
}

@Dao
interface FavoriteDao {
    @Query("SELECT track_id FROM favorite_tracks ORDER BY added_at_ms DESC")
    fun observeFavoriteTrackIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE track_id = :trackId)")
    suspend fun isFavorite(trackId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE track_id = :trackId")
    suspend fun removeFavorite(trackId: Long)

    @Transaction
    suspend fun toggleFavorite(trackId: Long): Boolean {
        return if (isFavorite(trackId)) {
            removeFavorite(trackId)
            false
        } else {
            addFavorite(FavoriteTrackEntity(trackId = trackId))
            true
        }
    }
}

@Dao
interface PlayHistoryDao {
    @Query("SELECT * FROM play_history ORDER BY last_played_at_ms DESC LIMIT :limit")
    fun observeRecent(limit: Int = 40): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history WHERE track_id = :trackId LIMIT 1")
    suspend fun getByTrackId(trackId: Long): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlayHistoryEntity)

    @Transaction
    suspend fun recordPlay(trackId: Long, playedAtMs: Long = System.currentTimeMillis()) {
        val existing = getByTrackId(trackId)
        if (existing == null) {
            upsert(PlayHistoryEntity(trackId = trackId, lastPlayedAtMs = playedAtMs, playCount = 1))
        } else {
            upsert(
                existing.copy(
                    lastPlayedAtMs = playedAtMs,
                    playCount = existing.playCount + 1
                )
            )
        }
    }
}

@Dao
interface AlbumColorCacheDao {
    @Query("SELECT * FROM album_color_cache")
    suspend fun getAll(): List<AlbumColorCacheEntity>

    @Query("SELECT * FROM album_color_cache WHERE album_id = :albumId LIMIT 1")
    suspend fun getByAlbumId(albumId: Long): AlbumColorCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AlbumColorCacheEntity)
}

@Dao
interface ArtworkFetchCacheDao {
    @Query("SELECT * FROM artwork_fetch_cache WHERE album_key = :albumKey LIMIT 1")
    suspend fun getByKey(albumKey: String): ArtworkFetchCacheEntity?

    @Query("SELECT * FROM artwork_fetch_cache WHERE status = 'FOUND'")
    suspend fun getAllFound(): List<ArtworkFetchCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ArtworkFetchCacheEntity)

    @Query("DELETE FROM artwork_fetch_cache WHERE status = 'MISS'")
    suspend fun clearMisses()
}

@Dao
interface ListeningStatsDao {
    @Query("SELECT * FROM listening_events ORDER BY started_at_ms ASC")
    fun observeAllEvents(): Flow<List<ListeningEventEntity>>

    @Query("SELECT * FROM listening_sessions ORDER BY started_at_ms DESC")
    fun observeAllSessions(): Flow<List<ListeningSessionEntity>>

    @Query("SELECT track_id, COUNT(*) AS play_count FROM listening_events GROUP BY track_id")
    fun observePlayCounts(): Flow<List<TrackPlayCountTuple>>

    @Query("SELECT * FROM listening_sessions ORDER BY ended_at_ms DESC LIMIT 1")
    suspend fun getLatestSession(): ListeningSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ListeningSessionEntity): Long

    @Query(
        "UPDATE listening_sessions SET ended_at_ms = :endedAtMs, " +
            "total_listen_ms = total_listen_ms + :deltaMs, " +
            "track_count = track_count + :trackDelta " +
            "WHERE session_id = :sessionId"
    )
    suspend fun updateSession(sessionId: Long, endedAtMs: Long, deltaMs: Long, trackDelta: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: ListeningEventEntity): Long

    @Query(
        "UPDATE listening_events SET duration_listened_ms = duration_listened_ms + :deltaMs " +
            "WHERE id = :eventId"
    )
    suspend fun addEventDuration(eventId: Long, deltaMs: Long)
}

@Dao
interface LyricsCacheDao {
    @Query("SELECT * FROM lyrics_cache WHERE track_key = :trackKey LIMIT 1")
    suspend fun getByKey(trackKey: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsCacheEntity)
}

@Database(
    entities = [
        UserCrateEntity::class,
        CrateTrackCrossRef::class,
        FavoriteTrackEntity::class,
        PlayHistoryEntity::class,
        AlbumColorCacheEntity::class,
        ArtworkFetchCacheEntity::class,
        ListeningEventEntity::class,
        ListeningSessionEntity::class,
        LyricsCacheEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class PlatterDatabase : RoomDatabase() {
    abstract fun userCrateDao(): UserCrateDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playHistoryDao(): PlayHistoryDao
    abstract fun albumColorCacheDao(): AlbumColorCacheDao
    abstract fun artworkFetchCacheDao(): ArtworkFetchCacheDao
    abstract fun listeningStatsDao(): ListeningStatsDao
    abstract fun lyricsCacheDao(): LyricsCacheDao

    companion object {
        private const val DB_NAME = "platter_vinyl.db"

        @Volatile
        private var instance: PlatterDatabase? = null

        fun getInstance(context: Context): PlatterDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PlatterDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
