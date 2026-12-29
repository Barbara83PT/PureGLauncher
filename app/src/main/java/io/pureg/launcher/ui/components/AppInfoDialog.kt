package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassAppInfoSheet
import io.pureg.launcher.ui.themes.material.MaterialAppInfoSheet
import io.pureg.launcher.ui.themes.nothing.NothingAppInfoSheet

/**
 * Resolve a instância mais recente de [InstalledApp] para o diálogo [AppInfoDialog],
 * evitando congelar `isFavorite` / `isHidden` no snapshot capturado ao abrir o menu de contexto.
 */
internal fun resolveLiveAppInfoTarget(
    fallback: InstalledApp?,
    allVisibleApps: List<InstalledApp>,
    hiddenApps: List<InstalledApp>,
    favoriteApps: List<InstalledApp>,
): InstalledApp? {
    if (fallback == null) return null
    val liveApp = allVisibleApps.firstOrNull { it.packageName == fallback.packageName }
        ?: hiddenApps.firstOrNull { it.packageName == fallback.packageName }
        ?: fallback
    val isFavoriteNow = favoriteApps.any { it.packageName == liveApp.packageName }
    return if (liveApp.isFavorite == isFavoriteNow) liveApp else liveApp.copy(isFavorite = isFavoriteNow)
}

/**
 * Info da App & Desinstalar (Stitch `info_da_app_desinstalar_*`): pacote/versão visíveis
 * quando disponíveis no modelo, ações Abrir/Favorito/Ocultar/Info do sistema e
 * desinstalação com confirmação via `ACTION_DELETE` padrão do sistema (callback).
 * Herda 100% tema/modo ativos.
 */
@Composable
fun AppInfoDialog(
    app: InstalledApp,
    versionName: String? = null,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenSystemInfo: () -> Unit,
    onUninstallConfirmed: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }
    val scheme = LocalPureGVisualScheme.current
    if (scheme.profile.isMaterial) {
        MaterialAppInfoSheet(
            app = app,
            versionName = versionName,
            onDismiss = onDismiss,
            onOpenApp = onOpenApp,
            onToggleFavorite = onToggleFavorite,
            onToggleHidden = onToggleHidden,
            onOpenSystemInfo = onOpenSystemInfo,
            onUninstallConfirmed = onUninstallConfirmed,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }
    if (scheme.profile.isGlass) {
        // Lote 1 — Glass (Apple tvOS): painel flutuante à direita com ícone real e linhas tvOS.
        GlassAppInfoSheet(
            app = app,
            versionName = versionName,
            onDismiss = onDismiss,
            onOpenApp = onOpenApp,
            onToggleFavorite = onToggleFavorite,
            onToggleHidden = onToggleHidden,
            onOpenSystemInfo = onOpenSystemInfo,
            onUninstallConfirmed = onUninstallConfirmed,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }
    NothingAppInfoSheet(
        app = app,
        versionName = versionName,
        onDismiss = onDismiss,
        onOpenApp = onOpenApp,
        onToggleFavorite = onToggleFavorite,
        onToggleHidden = onToggleHidden,
        onOpenSystemInfo = onOpenSystemInfo,
        onUninstallConfirmed = onUninstallConfirmed,
        onClosedFocusRequester = onClosedFocusRequester,
    )
}
