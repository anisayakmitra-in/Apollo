package com.apollo.music.data.repository

import com.apollo.music.core.model.EqProfile
import com.apollo.music.core.model.OutputDeviceInfo
import com.apollo.music.core.model.PinType
import com.apollo.music.core.model.PinnedItem
import com.apollo.music.core.model.Playlist
import com.apollo.music.core.model.Track
import com.apollo.music.data.db.DeviceEqProfileEntity
import com.apollo.music.data.db.ApolloDatabase
import com.apollo.music.data.db.PinnedItemEntity
import com.apollo.music.data.db.TrackEntity
import com.apollo.music.data.mix.SmartMixEngine
import com.apollo.music.data.source.MusicSourceRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(
    private val db: ApolloDatabase,
    private val sourceRegistry: MusicSourceRegistry
) {
    val tracks: Flow<List<Track>> = db.trackDao().observeAll().map { list -> list.map { it.toModel() } }

    val pins: Flow<List<PinnedItem>> = db.pinDao().observePins().map { list -> list.map { it.toModel() } }

    val smartMixes: Flow<List<Playlist>> = tracks.map { SmartMixEngine.buildMixes(it) }

    val eqProfiles: Flow<List<EqProfile>> = db.eqProfileDao().observeAll().map { list -> list.map { it.toModel() } }

    val savedSources: Flow<List<com.apollo.music.data.source.SavedSourceConfig>> =
        db.savedSourceDao().observeAll().map { list ->
            list.map { e ->
                com.apollo.music.data.source.SavedSourceConfig(
                    id = e.id,
                    name = e.name,
                    type = runCatching { com.apollo.music.data.source.RemoteSourceType.valueOf(e.type) }
                        .getOrDefault(com.apollo.music.data.source.RemoteSourceType.SUBSONIC),
                    baseUrl = e.baseUrl,
                    username = e.username,
                    password = e.password,
                    enabled = e.enabled,
                    priorityOrder = e.priorityOrder
                )
            }
        }

    suspend fun hydrateRemoteSources() {
        for (e in db.savedSourceDao().getAll()) {
            val cfg = com.apollo.music.data.source.SavedSourceConfig(
                id = e.id,
                name = e.name,
                type = runCatching { com.apollo.music.data.source.RemoteSourceType.valueOf(e.type) }
                    .getOrDefault(com.apollo.music.data.source.RemoteSourceType.SUBSONIC),
                baseUrl = e.baseUrl,
                username = e.username,
                password = e.password,
                enabled = e.enabled,
                priorityOrder = e.priorityOrder
            )
            val runtime = com.apollo.music.data.source.RemoteSourceFactory.create(cfg)
            if (e.enabled) sourceRegistry.register(runtime) else sourceRegistry.unregister(runtime.sourceId)
        }
    }

    suspend fun addRemoteSource(config: com.apollo.music.data.source.SavedSourceConfig) {
        db.savedSourceDao().upsert(
            com.apollo.music.data.db.SavedSourceEntity(
                id = config.id,
                name = config.name,
                type = config.type.name,
                baseUrl = config.baseUrl,
                username = config.username,
                password = config.password,
                enabled = config.enabled,
                priorityOrder = config.priorityOrder
            )
        )
        val runtime = com.apollo.music.data.source.RemoteSourceFactory.create(config)
        if (config.enabled) sourceRegistry.register(runtime) else sourceRegistry.unregister(runtime.sourceId)
    }

    suspend fun removeRemoteSource(config: com.apollo.music.data.source.SavedSourceConfig) {
        val runtimeSource = com.apollo.music.data.source.RemoteSourceFactory.create(config)
        sourceRegistry.unregister(runtimeSource.sourceId)
        db.trackDao().deleteBySource(runtimeSource.sourceId)
        db.savedSourceDao().delete(config.id)
    }

    suspend fun saveSourceOrder(ordered: List<com.apollo.music.data.source.SavedSourceConfig>) {
        ordered.forEachIndexed { idx, cfg ->
            addRemoteSource(cfg.copy(priorityOrder = idx))
        }
    }

    suspend fun saveDownloadedTrack(track: Track) {
        db.trackDao().upsertAll(listOf(TrackEntity.fromModel(track)))
    }

    suspend fun scanAllSources(): Int {
        hydrateRemoteSources()
        var total = 0
        for (source in sourceRegistry.allSources()) {
            val scanned = source.scanTracks()
            if (scanned.isNotEmpty()) {
                val existing = db.trackDao().getAll().associateBy { it.id }
                val merged = scanned.map { track ->
                    val prev = existing[track.id]
                    TrackEntity.fromModel(
                        if (prev != null) {
                            track.copy(
                                isLiked = prev.isLiked,
                                playCount = prev.playCount,
                                lastPlayedEpochMs = prev.lastPlayedEpochMs
                            )
                        } else {
                            track
                        }
                    )
                }
                db.trackDao().upsertAll(merged)
                total += merged.size
            }
        }
        return total
    }

    suspend fun toggleLike(trackId: String) {
        val current = db.trackDao().getById(trackId) ?: return
        db.trackDao().setLiked(trackId, !current.isLiked)
    }

    suspend fun recordPlay(trackId: String, timestampMs: Long = System.currentTimeMillis()) {
        db.trackDao().recordPlay(trackId, timestampMs)
    }

    suspend fun togglePin(
        type: PinType,
        targetId: String,
        title: String,
        subtitle: String,
        artworkUri: String? = null
    ) {
        val pinId = "${type.name}:$targetId"
        if (db.pinDao().exists(pinId)) {
            db.pinDao().delete(pinId)
        } else {
            db.pinDao().upsert(
                PinnedItemEntity(
                    id = pinId,
                    type = type.name,
                    targetId = targetId,
                    title = title,
                    subtitle = subtitle,
                    artworkUri = artworkUri,
                    pinnedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun getOrCreateEqProfile(device: OutputDeviceInfo): EqProfile {
        db.eqProfileDao().getByDevice(device.key)?.let { return it.toModel() }
        val fresh = EqProfile(
            deviceKey = device.key,
            deviceName = device.name,
            deviceType = device.type
        )
        db.eqProfileDao().upsert(DeviceEqProfileEntity.fromModel(fresh))
        return fresh
    }

    suspend fun saveEqProfile(profile: EqProfile) {
        db.eqProfileDao().upsert(DeviceEqProfileEntity.fromModel(profile))
    }

    suspend fun seedDemoTracksIfEmpty(demoTracks: List<Track>) {
        if (db.trackDao().getAll().isEmpty() && demoTracks.isNotEmpty()) {
            db.trackDao().upsertAll(demoTracks.map { TrackEntity.fromModel(it) })
        }
    }
}
