package com.apollo.music.data.source

import kotlin.test.Test
import kotlin.test.assertEquals

class YouTubeMusicSourceTest {

    @Test
    fun parsesInnertubeSongSearchResponse() {
        val sample = """
            {
              "contents": {
                "items": [
                  {
                    "musicResponsiveListItemRenderer": {
                      "playlistItemData": { "videoId": "dQw4w9WgXcQ" },
                      "thumbnail": {
                        "musicThumbnailRenderer": {
                          "thumbnail": {
                            "thumbnails": [{ "url": "https://lh3.googleusercontent.com/art=w544-h544" }]
                          }
                        }
                      },
                      "flexColumns": [
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": { "runs": [{ "text": "Golden Lyre" }] }
                          }
                        },
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": {
                              "runs": [
                                { "text": "Apollo Ensemble" },
                                { "text": " • " },
                                { "text": "3:42" }
                              ]
                            }
                          }
                        }
                      ]
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val tracks = YouTubeMusicSource.parseInnertubeSearchJson(sample)
        assertEquals(1, tracks.size)
        assertEquals("Golden Lyre", tracks[0].title)
        assertEquals("Apollo Ensemble", tracks[0].artist)
        assertEquals(222_000L, tracks[0].durationMs)
        assertEquals("https://music.youtube.com/watch?v=dQw4w9WgXcQ", tracks[0].uri)
        assertEquals("https://lh3.googleusercontent.com/art=w544-h544", tracks[0].artworkUri)
    }
}
