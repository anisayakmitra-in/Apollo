package com.apollo.music.data.source

import com.apollo.music.core.model.Track
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnlineCatalogServiceTest {

    private fun track(id: String, sourceId: String, uri: String) = Track(
        id = id,
        title = "Song $id",
        artist = "Apollo",
        album = "Singles",
        durationMs = 200_000L,
        uri = uri,
        sourceId = sourceId
    )

    @Test
    fun needsStreamResolutionIdentifiesRawOnlineStreamsAndSkipsResolvedOrLocal() {
        val rawSaavn = track("jiosaavn:123", "jiosaavn:home", "jiosaavn://123")
        val rawYouTube = track("yt:abc", "ytmusic_innertube", "https://music.youtube.com/watch?v=abc")
        val resolvedSaavn = track("jiosaavn:123", "jiosaavn:home", "https://aac.saavncdn.com/123_320.mp4")
        val resolvedGoogleVideo = track("yt:abc", "ytmusic_innertube", "https://rr1---sn.googlevideo.com/videoplayback?id=abc")
        val localFile = track("local:1", "local", "file:///storage/emulated/0/Music/song.flac")
        val localContent = track("local:2", "local", "content://media/external/audio/media/42")

        assertTrue(OnlineCatalogService.needsStreamResolution(rawSaavn))
        assertTrue(OnlineCatalogService.needsStreamResolution(rawYouTube))
        assertFalse(OnlineCatalogService.needsStreamResolution(resolvedSaavn))
        assertFalse(OnlineCatalogService.needsStreamResolution(resolvedGoogleVideo))
        assertFalse(OnlineCatalogService.needsStreamResolution(localFile))
        assertFalse(OnlineCatalogService.needsStreamResolution(localContent))
    }
}
