package com.blinkbox.tv.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeSkipStateTest {

    @Test
    fun `switching episodes resets automatic skip guards and start position`() {
        val state = EpisodeSkipState()
        state.selectEpisode("site:show:0:episode-1")
        state.introAutoApplied = true
        state.outroTriggered = true
        state.episodeStartMs = 12_000L

        state.selectEpisode("site:show:1:episode-2")

        assertFalse(state.introAutoApplied)
        assertFalse(state.outroTriggered)
        assertEquals(0L, state.episodeStartMs)
    }

    @Test
    fun `staying on the same episode preserves automatic skip guards`() {
        val state = EpisodeSkipState()
        state.selectEpisode("site:show:0:episode-1")
        state.introAutoApplied = true
        state.outroTriggered = true
        state.episodeStartMs = 12_000L

        state.selectEpisode("site:show:0:episode-1")

        assertTrue(state.introAutoApplied)
        assertTrue(state.outroTriggered)
        assertEquals(12_000L, state.episodeStartMs)
    }
}
