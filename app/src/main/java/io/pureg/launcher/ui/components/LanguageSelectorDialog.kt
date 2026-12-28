package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.system.LanguageMenuEntry
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV para escolher o idioma da launcher (`<= 470.dp`),
 * com lista vertical limpa e foco inicial no idioma atualmente selecionado.
 */
@Composable
fun LanguageSelectorDialog(
    selectedLanguageTag: String,
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val automaticLabel = stringResource(R.string.device_mode_auto)
    val systemDefaultLabel = stringResource(R.string.settings_language_system)
    val normalizedSelectedTag = remember(selectedLanguageTag) {
        LocaleHelper.normalizeSupportedLanguageTag(selectedLanguageTag)
    }
    val entries = remember(automaticLabel) {
        LocaleHelper.buildSortedLanguageEntries(automaticLabel = automaticLabel)
    }
    val selectedIndex = remember(entries, normalizedSelectedTag) {
        entries.indexOfFirst { it.tag == normalizedSelectedTag }.coerceAtLeast(0)
    }
    val currentSummary = remember(normalizedSelectedTag, automaticLabel, systemDefaultLabel) {
        LocaleHelper.formatSelectedLanguageSummary(
            languageTag = normalizedSelectedTag,
            automaticLabel = automaticLabel,
            systemDefaultLabel = systemDefaultLabel,
        )
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val selectedFocusRequester = remember { FocusRequester() }

    LaunchedEffect(selectedIndex) {
        withFrameNanos { }
        runCatching {
            listState.scrollToItem(selectedIndex)
            withFrameNanos { }
            selectedFocusRequester.requestFocus()
        }
    }

    val languageListContent: @Composable ColumnScope.() -> Unit = {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalFadingEdges(
                    topHeight = if (listState.canScrollBackward) 12.dp else 0.dp,
                    bottomHeight = if (listState.canScrollForward) 16.dp else 0.dp,
                    enabled = !ultraLight,
                ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(
                items = entries,
                key = { _, entry -> entry.tag.ifEmpty { "auto" } },
                contentType = { _, _ -> "language_option_row" },
            ) { index, entry ->
                val isSelected = entry.tag == normalizedSelectedTag
                LanguageDialogOptionItem(
                    entry = entry,
                    automaticSubtitle = if (entry.isAutomatic) systemDefaultLabel else null,
                    selected = isSelected,
                    onClick = { onSelectLanguage(entry.tag) },
                    modifier = if (index == selectedIndex) {
                        Modifier.focusRequester(selectedFocusRequester)
                    } else {
                        Modifier
                    },
                )
            }
        }
    }

    when {
        scheme.profile.isNothing -> NothingOverlayCardShell(
            title = stringResource(R.string.settings_language_title),
            subtitle = currentSummary,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            content = languageListContent,
        )
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = stringResource(R.string.settings_language_title),
            subtitle = currentSummary,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            content = languageListContent,
        )
        else -> PureGSideSheet(
            title = stringResource(R.string.settings_language_title),
            subtitle = currentSummary,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            content = languageListContent,
        )
    }
}

@Composable
private fun LanguageDialogOptionItem(
    entry: LanguageMenuEntry,
    automaticSubtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val rowRadius = if (scheme.profile.isGlass) 16.dp else scheme.chipRadius
    val itemShape = RoundedCornerShape(rowRadius)
    val subtitleText = when {
        !automaticSubtitle.isNullOrBlank() -> automaticSubtitle
        entry.nativeName.isNotBlank() &&
            !entry.nativeName.equals(entry.displayName, ignoreCase = true) -> entry.nativeName
        else -> null
    }

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = SelectableSurfaceDefaults.shape(shape = itemShape),
        colors = if (scheme.profile.isMaterial) {
            androidx.tv.material3.SelectableSurfaceDefaults.colors(
                containerColor = if (selected) scheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.Transparent,
                contentColor = if (selected) scheme.primary else scheme.onSurface,
                focusedContainerColor = scheme.itemFocusedBg,
                focusedContentColor = scheme.itemFocusedText,
                selectedContainerColor = scheme.surfaceContainerHigh,
                selectedContentColor = scheme.primary,
                focusedSelectedContainerColor = scheme.itemFocusedBg,
                focusedSelectedContentColor = scheme.itemFocusedText,
                pressedContainerColor = scheme.itemFocusedBg,
                pressedContentColor = scheme.itemFocusedText,
                pressedSelectedContainerColor = scheme.itemFocusedBg,
                pressedSelectedContentColor = scheme.itemFocusedText,
            )
        } else {
            TvFocusDefaults.chipColors()
        },
        border = if (scheme.profile.isMaterial) {
            androidx.tv.material3.SelectableSurfaceDefaults.border(
                border = Border.None,
                selectedBorder = Border.None,
                focusedBorder = Border(
                    BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = itemShape,
                ),
                focusedSelectedBorder = Border(
                    BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = itemShape,
                ),
            )
        } else {
            TvFocusDefaults.chipBorder(shape = itemShape)
        },
        scale = if (scheme.profile.isMaterial) {
            androidx.tv.material3.SelectableSurfaceDefaults.scale(
                focusedScale = scheme.focusScale,
                selectedScale = 1.0f,
                focusedSelectedScale = scheme.focusScale,
            )
        } else {
            TvFocusDefaults.chipScale()
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = if (selected || entry.isAutomatic) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Medium
                        },
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitleText != null) {
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
