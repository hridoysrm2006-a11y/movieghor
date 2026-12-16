package com.example.data.remote.cinepulse

import com.example.domain.model.ContentType
import com.example.domain.model.StreamProtocol
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CinePulseJsonMapperTest {

    @Test
    fun parsesTopLevelArrayAndGenreArray() {
        val items = CinePulseJsonMapper.mediaList(
            """[{"id":"anime-1","title":"Demo Anime","type":"anime","genres":["Action","Fantasy"],"year":2025}]"""
        )

        assertEquals(1, items.size)
        assertEquals(ContentType.ANIME, items.single().contentType)
        assertEquals(listOf("Action", "Fantasy"), items.single().genres)
    }

    @Test
    fun parsesTopLevelStreamArray() {
        val streams = CinePulseJsonMapper.streams(
            """[{"id":"stream-1","url":"https://cdn.example.com/video.m3u8","quality":"1080p","default":true}]""",
            contentId = "cinepulse_demo"
        )

        assertEquals(1, streams.size)
        assertEquals(StreamProtocol.HLS, streams.single().protocol)
        assertEquals("1080p", streams.single().qualityLabel)
    }
}
