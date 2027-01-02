package io.github.bigknoxy.dumbkaiju.media

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaTrackFormatterTest {

    @Test
    fun formatNowPlaying_formatsTitleAndArtist() {
        val track = MediaTrackInfo(
            title = "Godzilla Theme",
            artist = "Akira Ifukube",
            packageName = "com.spotify.music",
            isPlaying = true
        )
        assertEquals(
            "\u266A Godzilla Theme \u2014 Akira Ifukube",
            formatNowPlaying(track, "SPOTIFY")
        )
    }

    @Test
    fun formatNowPlaying_formatsTitleOnly() {
        val track = MediaTrackInfo(
            title = "Godzilla Theme",
            artist = "   ",
            packageName = "com.spotify.music",
            isPlaying = true
        )
        assertEquals("\u266A Godzilla Theme", formatNowPlaying(track, "SPOTIFY"))
    }

    @Test
    fun formatNowPlaying_fallsBackForBlankTitle() {
        val track = MediaTrackInfo(
            title = "   ",
            artist = "Akira Ifukube",
            packageName = "com.spotify.music",
            isPlaying = false
        )
        assertEquals("MEDIA // SPOTIFY", formatNowPlaying(track, "SPOTIFY"))
    }

    @Test
    fun formatNowPlaying_fallsBackForNullTrack() {
        assertEquals("MEDIA // SPOTIFY", formatNowPlaying(null, "SPOTIFY"))
    }
}
