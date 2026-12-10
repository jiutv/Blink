package com.blinkbox.tv.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M3u8PurifyTest {

    @Test
    fun `m3u8 urls are detected ignoring query and fragment`() {
        assertTrue(M3u8Purify.isM3u8("https://cdn.example.com/live.m3u8"))
        assertTrue(M3u8Purify.isM3u8("https://cdn.example.com/live.m3u8?token=1"))
        assertTrue(M3u8Purify.isM3u8("https://cdn.example.com/live.m3u8#t=10"))
        assertTrue(M3u8Purify.isM3u8("https://cdn.example.com/playlist.m3u"))
    }

    @Test
    fun `non playlist urls are rejected`() {
        assertFalse(M3u8Purify.isM3u8("https://cdn.example.com/movie.mp4"))
        assertFalse(M3u8Purify.isM3u8("https://cdn.example.com/live.m3u8.mp4"))
        assertFalse(M3u8Purify.isM3u8(""))
    }
}
