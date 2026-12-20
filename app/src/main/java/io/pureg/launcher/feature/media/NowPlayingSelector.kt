package io.pureg.launcher.feature.media

/**
 * Seleção determinística da sessão multimédia mais relevante entre apps ativas
 * (Spotify, YouTube, YouTube Music, Rádio, Podcasts, etc.).
 */
object NowPlayingSelector {
    const val STATE_NONE = 0
    const val STATE_STOPPED = 1
    const val STATE_PAUSED = 2
    const val STATE_PLAYING = 3
    const val STATE_FAST_FORWARDING = 4
    const val STATE_REWINDING = 5
    const val STATE_BUFFERING = 6
    const val STATE_ERROR = 7

    fun selectBestCandidate(candidates: List<MediaSessionCandidate>): MediaSessionCandidate? {
        return candidates
            .asSequence()
            .filter { candidate ->
                val hasMetadata = !candidate.title.isNullOrBlank() || !candidate.artist.isNullOrBlank()
                val isValidState = candidate.playbackState != STATE_NONE &&
                    candidate.playbackState != STATE_STOPPED &&
                    candidate.playbackState != STATE_ERROR
                hasMetadata && isValidState
            }
            .sortedByDescending { priorityForState(it.playbackState) }
            .firstOrNull()
    }

    fun isActivelyPlaying(playbackState: Int): Boolean {
        return playbackState == STATE_PLAYING || playbackState == STATE_BUFFERING
    }

    private fun priorityForState(playbackState: Int): Int {
        return when (playbackState) {
            STATE_PLAYING -> 4
            STATE_BUFFERING -> 3
            STATE_FAST_FORWARDING, STATE_REWINDING -> 2
            STATE_PAUSED -> 1
            else -> 0
        }
    }
}
