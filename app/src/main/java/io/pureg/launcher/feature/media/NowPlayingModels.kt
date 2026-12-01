package io.pureg.launcher.feature.media

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

/**
 * Representação pura de uma sessão multimédia candidata para seleção em testes unitários e runtime.
 */
@Immutable
data class MediaSessionCandidate(
    val packageName: String,
    val appLabel: String,
    val title: String?,
    val artist: String?,
    val artworkUri: String?,
    val playbackState: Int,
    val canSkipPrevious: Boolean,
    val canSkipNext: Boolean,
)

/**
 * Estado pronto para apresentação na barra universal "A Tocar Agora".
 */
@Immutable
data class NowPlayingState(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val artworkBitmap: Bitmap?,
    val isPlaying: Boolean,
    val canSkipPrevious: Boolean,
    val canSkipNext: Boolean,
)
