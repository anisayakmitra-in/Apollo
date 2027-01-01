package com.apollo.music.data.source

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RemoteSourcesTest {

    @Test
    fun parsesWebDavPropfindXmlAudioFiles() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <d:multistatus xmlns:d="DAV:">
              <d:response><d:href>/music/Solar%20Flare.flac</d:href></d:response>
              <d:response><d:href>/music/cover.jpg</d:href></d:response>
              <d:response><d:href>/music/Nocturne.mp3</d:href></d:response>
            </d:multistatus>
        """.trimIndent()

        val tracks = WebDavMusicSource.parsePropfindTracks(
            xml = xml,
            baseUrl = "https://nas.local/music/",
            sourceId = "webdav:nas",
            sourceName = "Home NAS"
        )

        assertEquals(2, tracks.size)
        assertEquals("Solar Flare", tracks[0].title)
        assertTrue(tracks[0].quality.isLossless)
        assertEquals("https://nas.local/music/Solar%20Flare.flac", tracks[0].uri)
        assertEquals("Nocturne", tracks[1].title)
        assertEquals("MP3", tracks[1].quality.codec)
    }

    @Test
    fun buildsAuthenticatedSubsonicStreamAndCoverUrls() {
        val streamUrl = SubsonicMusicSource.buildStreamUrl("https://navidrome.example.com/", "alice", "secret", "tr-42")
        val coverUrl = SubsonicMusicSource.buildCoverArtUrl("https://navidrome.example.com/", "alice", "secret", "al-7")

        assertTrue(streamUrl.startsWith("https://navidrome.example.com/rest/stream.view?"))
        assertTrue(streamUrl.contains("id=tr-42"))
        assertTrue(streamUrl.contains("c=Apollo"))
        assertTrue(coverUrl.contains("rest/getCoverArt.view"))
        assertTrue(coverUrl.contains("id=al-7"))
    }

    @Test
    fun parsesHttpStreamAddonJsonCatalog() {
        val raw = """
            [
              {
                "id": "ext-1",
                "title": "Golden Lyre",
                "artist": "Delphi",
                "album": "Oracle",
                "durationMs": 205000,
                "streamUrl": "https://cdn.example.com/lyre.flac",
                "codec": "FLAC",
                "bitDepth": 24,
                "sampleRateHz": 96000,
                "isLossless": true
              }
            ]
        """.trimIndent()

        val tracks = HttpStreamAddonSource.parseAddonJson(raw, "addon:1", "HiRes Feed")
        assertEquals(1, tracks.size)
        assertEquals("Golden Lyre", tracks[0].title)
        assertEquals("FLAC · 24-bit / 96 kHz", tracks[0].quality.badgeLabel())
    }
}
