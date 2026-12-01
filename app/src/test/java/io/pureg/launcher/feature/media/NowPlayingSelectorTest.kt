package io.pureg.launcher.feature.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NowPlayingSelectorTest {

    @Test
    fun `prioriza sessao em reproducao ativa acima de sessoes em pausa`() {
        val pausedYoutube = MediaSessionCandidate(
            packageName = "com.google.android.youtube.tv",
            appLabel = "YouTube",
            title = "Paused Video",
            artist = "Channel",
            artworkUri = null,
            playbackState = NowPlayingSelector.STATE_PAUSED,
            canSkipPrevious = false,
            canSkipNext = true,
        )
        val playingSpotify = MediaSessionCandidate(
            packageName = "com.spotify.tv.android",
            appLabel = "Spotify",
            title = "Track One",
            artist = "Artist One",
            artworkUri = "https://example.com/art.jpg",
            playbackState = NowPlayingSelector.STATE_PLAYING,
            canSkipPrevious = true,
            canSkipNext = true,
        )

        val selected = NowPlayingSelector.selectBestCandidate(listOf(pausedYoutube, playingSpotify))
        assertEquals("com.spotify.tv.android", selected?.packageName)
    }

    @Test
    fun `ignora sessoes paradas com erro ou sem metadados`() {
        val stopped = MediaSessionCandidate(
            packageName = "com.radio.app",
            appLabel = "Rádio",
            title = "Live FM",
            artist = "FM",
            artworkUri = null,
            playbackState = NowPlayingSelector.STATE_STOPPED,
            canSkipPrevious = false,
            canSkipNext = false,
        )
        val noMetadata = MediaSessionCandidate(
            packageName = "com.podcast.app",
            appLabel = "Podcasts",
            title = "",
            artist = null,
            artworkUri = null,
            playbackState = NowPlayingSelector.STATE_PLAYING,
            canSkipPrevious = false,
            canSkipNext = false,
        )

        assertNull(NowPlayingSelector.selectBestCandidate(listOf(stopped, noMetadata)))
    }
}
