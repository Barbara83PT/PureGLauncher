package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.system.LanguageMenuEntry
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Menu único de seleção de idioma:
 * - Primeiro item: "Automático" (predefinição do sistema)
 * - Restantes 43 idiomas ordenados alfabeticamente dentro do mesmo menu.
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
        runCatching { onClosedFocusRequester?.requestFocus() }
    }
    val scheme = io.pureg.launcher.ui.theme.LocalPureGVisualScheme.current
    val normalizedSelectedTag = remember(selectedLanguageTag) {
        LocaleHelper.normalizeSupportedLanguageTag(selectedLanguageTag)
    }
    val automaticLabel = stringResource(R.string.device_mode_auto)
    val systemDefaultLabel = stringResource(R.string.settings_language_system)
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
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = selectedIndex)
    val selectedFocusRequester = remember { FocusRequester() }

    LaunchedEffect(selectedIndex) {
        runCatching {
            gridState.scrollToItem(selectedIndex)
            selectedFocusRequester.requestFocus()
        }
    }

    PureGTvDialog(onDismissRequest = { close() }) {
        PureGGlassDialogSurface(
            modifier = Modifier.widthIn(min = 580.dp, max = 780.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_language_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = PureGColors.OnBackground,
                    )
                    Text(
                        text = currentSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureGColors.Primary,
                        maxLines = 1,
                        overflow = TextOverflow.Visible,
                    )
                }

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(
                        items = entries,
                        key = { _, entry -> entry.tag.ifEmpty { "auto" } },
                        span = { index, _ ->
                            if (index == 0) GridItemSpan(2) else GridItemSpan(1)
                        },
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    PureGFilterChip(
                        label = stringResource(R.string.app_menu_close),
                        selected = false,
                        onClick = { close() },
                    )
                }
            }
        }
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
    val scheme = io.pureg.launcher.ui.theme.LocalPureGVisualScheme.current
    val itemShape = RoundedCornerShape(scheme.cardRadius)
    val subtitleText = when {
        !automaticSubtitle.isNullOrBlank() -> automaticSubtitle
        entry.nativeName.isNotBlank() &&
            !entry.nativeName.equals(entry.displayName, ignoreCase = true) -> entry.nativeName
        else -> null
    }

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = SelectableSurfaceDefaults.shape(shape = itemShape),
        colors = TvFocusDefaults.chipColors(),
        border = SelectableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PureGTokens.BorderSubtle),
                shape = itemShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, PureGTokens.BorderFocused),
                shape = itemShape,
            ),
            selectedBorder = Border(
                border = BorderStroke(1.5.dp, PureGTokens.SelectedBorderBrush),
                shape = itemShape,
            ),
            focusedSelectedBorder = Border(
                border = BorderStroke(2.5.dp, PureGTokens.BorderFocused),
                shape = itemShape,
            ),
        ),
        scale = TvFocusDefaults.chipScale(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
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
                    overflow = TextOverflow.Visible,
                )
                if (subtitleText != null) {
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Visible,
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
