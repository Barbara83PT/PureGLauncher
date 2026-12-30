package io.pureg.launcher.ui.navigation

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import io.pureg.launcher.R
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class TopBarNetworkState {
    WIFI,
    ETHERNET,
    OFFLINE,
}

@Composable
fun rememberTopBarNetworkState(): TopBarNetworkState {
    val context = LocalContext.current
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    var state by remember { mutableStateOf(TopBarNetworkState.WIFI) }

    fun resolveNow(): TopBarNetworkState {
        if (cm == null) return TopBarNetworkState.OFFLINE
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
            ?: return TopBarNetworkState.OFFLINE
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return TopBarNetworkState.OFFLINE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> TopBarNetworkState.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> TopBarNetworkState.WIFI
            else -> TopBarNetworkState.WIFI
        }
    }

    LaunchedEffect(cm) {
        state = withContext(Dispatchers.IO) { resolveNow() }
    }

    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val mainHandler = Handler(Looper.getMainLooper())
        val callback = object : ConnectivityManager.NetworkCallback() {
            private fun refresh() {
                val next = resolveNow()
                mainHandler.post { state = next }
            }

            override fun onAvailable(network: Network) = refresh()
            override fun onLost(network: Network) = refresh()
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = refresh()
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }
    return state
}

/**
 * Indicador discreto e não-focável de estado de rede (Wi-Fi / Ethernet / Sem rede)
 * na barra superior, junto ao indicador VPN.
 */
@Composable
fun TopBarNetworkStatusIcon(
    darkCinemaTopBar: Boolean = false,
    tintOverride: Color? = null,
    inCluster: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val netState = rememberTopBarNetworkState()
    val iconRes = when (netState) {
        TopBarNetworkState.ETHERNET -> R.drawable.ic_network_ethernet
        TopBarNetworkState.WIFI -> R.drawable.ic_network_wifi
        TopBarNetworkState.OFFLINE -> R.drawable.ic_network_offline
    }
    val isFlatIcon = inCluster || scheme.profile.isMaterial || scheme.profile.isGlass || scheme.profile.isNothing
    val tint = when {
        netState == TopBarNetworkState.OFFLINE -> scheme.error
        tintOverride != null -> tintOverride
        inCluster -> scheme.onSurface.copy(alpha = 0.85f)
        darkCinemaTopBar -> scheme.wallpaperTextMuted
        scheme.profile.isMaterial -> scheme.onSurface.copy(alpha = 0.85f)
        scheme.profile.isNothing && !scheme.isDay -> scheme.wallpaperText
        scheme.profile.isNothing -> scheme.onSurface
        else -> scheme.onSurface.copy(alpha = 0.85f)
    }
    val containerColor = when {
        isFlatIcon -> Color.Transparent
        darkCinemaTopBar -> scheme.scrim.copy(alpha = 0.56f)
        else -> scheme.topBarFloatingBackground
    }
    val borderColor = if (isFlatIcon) Color.Transparent else scheme.hudBorder
    Box(
        modifier = modifier
            .size(if (inCluster) 40.dp else if (isFlatIcon) 36.dp else 32.dp)
            .background(containerColor, CircleShape)
            .then(
                if (isFlatIcon) {
                    Modifier
                } else {
                    Modifier.border(1.dp, borderColor, CircleShape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (inCluster) 20.dp else 18.dp),
        )
    }
}
