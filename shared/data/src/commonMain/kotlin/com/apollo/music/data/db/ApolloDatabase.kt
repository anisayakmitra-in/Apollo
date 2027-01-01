package com.apollo.music.data.db

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.EqProfile
import com.apollo.music.core.model.OutputDeviceType
import com.apollo.music.core.model.PinType
import com.apollo.music.core.model.PinnedItem
import com.apollo.music.core.model.Track
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val durationMs: Long,
    val uri: String,
    val artworkUri: String?,
    val sourceId: String,
    val codec: String,
    val bitDepth: Int,
    val sampleRateHz: Int,
    val bitrateKbps: Int,
    val isLossless: Boolean,
    val trackNumber: Int,
    val year: Int,
    val folderPath: String,
    val dateAddedEpochMs: Long,
    val playCount: Int,
    val lastPlayedEpochMs: Long,
    val replayGainDb: Float?,
    val isLiked: Boolean
) {
    fun toModel(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        durationMs = durationMs,
        uri = uri,
        artworkUri = artworkUri,
        sourceId = sourceId,
        quality = AudioQualityInfo(
            codec = codec,
            bitDepth = bitDepth,
            sampleRateHz = sampleRateHz,
            bitrateKbps = bitrateKbps,
            isLossless = isLossless
        ),
        trackNumber = trackNumber,
        year = year,
        folderPath = folderPath,
        dateAddedEpochMs = dateAddedEpochMs,
        playCount = playCount,
        lastPlayedEpochMs = lastPlayedEpochMs,
        replayGainDb = replayGainDb,
        isLiked = isLiked
    )

    companion object {
        fun fromModel(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumArtist = track.albumArtist,
            durationMs = track.durationMs,
            uri = track.uri,
            artworkUri = track.artworkUri,
            sourceId = track.sourceId,
            codec = track.quality.codec,
            bitDepth = track.quality.bitDepth,
            sampleRateHz = track.quality.sampleRateHz,
            bitrateKbps = track.quality.bitrateKbps,
            isLossless = track.quality.isLossless,
            trackNumber = track.trackNumber,
            year = track.year,
            folderPath = track.folderPath,
            dateAddedEpochMs = track.dateAddedEpochMs,
            playCount = track.playCount,
            lastPlayedEpochMs = track.lastPlayedEpochMs,
            replayGainDb = track.replayGainDb,
            isLiked = track.isLiked
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val createdAtEpochMs: Long
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId", "position"])
data class PlaylistTrackEntity(
    val playlistId: String,
    val trackId: String,
    val position: Int
)

@Entity(tableName = "pinned_items")
data class PinnedItemEntity(
    @PrimaryKey val id: String,
    val type: String,
    val targetId: String,
    val title: String,
    val subtitle: String,
    val artworkUri: String?,
    val pinnedAtEpochMs: Long
) {
    fun toModel(): PinnedItem = PinnedItem(
        id = id,
        type = runCatching { PinType.valueOf(type) }.getOrDefault(PinType.TRACK),
        targetId = targetId,
        title = title,
        subtitle = subtitle,
        artworkUri = artworkUri,
        pinnedAtEpochMs = pinnedAtEpochMs
    )
}

@Entity(tableName = "device_eq_profiles")
data class DeviceEqProfileEntity(
    @PrimaryKey val deviceKey: String,
    val deviceName: String,
    val deviceType: String,
    val enabled: Boolean,
    val preampDb: Float,
    val bandGainsCsv: String,
    val replayGainEnabled: Boolean,
    val limiterEnabled: Boolean
) {
    fun toModel(): EqProfile {
        val gains = bandGainsCsv.split(",").mapNotNull { it.trim().toFloatOrNull() }
        val normalized = if (gains.size == 10) gains else List(10) { gains.getOrElse(it) { 0f } }
        return EqProfile(
            deviceKey = deviceKey,
            deviceName = deviceName,
            deviceType = runCatching { OutputDeviceType.valueOf(deviceType) }.getOrDefault(OutputDeviceType.SPEAKER),
            enabled = enabled,
            preampDb = preampDb,
            bandGainsDb = normalized,
            replayGainEnabled = replayGainEnabled,
            limiterEnabled = limiterEnabled
        )
    }

    companion object {
        fun fromModel(profile: EqProfile): DeviceEqProfileEntity = DeviceEqProfileEntity(
            deviceKey = profile.deviceKey,
            deviceName = profile.deviceName,
            deviceType = profile.deviceType.name,
            enabled = profile.enabled,
            preampDb = profile.preampDb,
            bandGainsCsv = profile.bandGainsDb.joinToString(","),
            replayGainEnabled = profile.replayGainEnabled,
            limiterEnabled = profile.limiterEnabled
        )
    }
}

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val rawLrc: String,
    val source: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "saved_sources")
data class SavedSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val baseUrl: String,
    val username: String,
    val password: String,
    val enabled: Boolean,
    val priorityOrder: Int = 0
)

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAll(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isLiked = :liked WHERE id = :trackId")
    suspend fun setLiked(trackId: String, liked: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedEpochMs = :timestampMs WHERE id = :trackId")
    suspend fun recordPlay(trackId: String, timestampMs: Long)

    @Query("DELETE FROM tracks WHERE sourceId = :sourceId")
    suspend fun deleteBySource(sourceId: String)
}

@Dao
interface PinDao {
    @Query("SELECT * FROM pinned_items ORDER BY pinnedAtEpochMs DESC")
    fun observePins(): Flow<List<PinnedItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pin: PinnedItemEntity)

    @Query("DELETE FROM pinned_items WHERE id = :pinId")
    suspend fun delete(pinId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM pinned_items WHERE id = :pinId)")
    suspend fun exists(pinId: String): Boolean
}

@Dao
interface EqProfileDao {
    @Query("SELECT * FROM device_eq_profiles WHERE deviceKey = :deviceKey LIMIT 1")
    suspend fun getByDevice(deviceKey: String): DeviceEqProfileEntity?

    @Query("SELECT * FROM device_eq_profiles")
    fun observeAll(): Flow<List<DeviceEqProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: DeviceEqProfileEntity)
}

@Dao
interface LyricsCacheDao {
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun get(trackId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: LyricsCacheEntity)
}

@Dao
interface SavedSourceDao {
    @Query("SELECT * FROM saved_sources ORDER BY priorityOrder ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SavedSourceEntity>>

    @Query("SELECT * FROM saved_sources ORDER BY priorityOrder ASC")
    suspend fun getAll(): List<SavedSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(source: SavedSourceEntity)

    @Query("DELETE FROM saved_sources WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        PinnedItemEntity::class,
        DeviceEqProfileEntity::class,
        LyricsCacheEntity::class,
        SavedSourceEntity::class
    ],
    version = 3,
    exportSchema = true
)
@ConstructedBy(ApolloDatabaseConstructor::class)
abstract class ApolloDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun pinDao(): PinDao
    abstract fun eqProfileDao(): EqProfileDao
    abstract fun lyricsCacheDao(): LyricsCacheDao
    abstract fun savedSourceDao(): SavedSourceDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object ApolloDatabaseConstructor : RoomDatabaseConstructor<ApolloDatabase> {
    override fun initialize(): ApolloDatabase
}
