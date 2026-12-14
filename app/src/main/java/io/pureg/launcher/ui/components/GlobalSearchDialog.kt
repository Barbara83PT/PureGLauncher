package io.pureg.launcher.ui.components

import androidx.compose.ui.platform.LocalLayoutDirection

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.search.GlobalSearchEngine
import io.pureg.launcher.feature.search.SearchResult
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.delay

/**
 * Pesquisa Global temática (Stitch `pesquisa_global_teclado_tv_*`): teclado QWERTY
 * 10-foot + voz via intent padrão do sistema (sem RECORD_AUDIO) + resultados reais
 * (apps, Continuar a Ver, atalhos de Definições flavor-aware). BACK limpa/fecha.
 */
@Composable
fun GlobalSearchDialog(
    apps: List<InstalledApp>,
    blockedPackages: Set<String> = emptySet(),
    continueItems: List<WatchNextProgramItem>,
    onDismiss: () -> Unit,
    onOpenApp: (InstalledApp) -> Unit,
    onOpenAppMenu: (InstalledApp) -> Unit,
    onOpenContinueItem: (WatchNextProgramItem) -> Unit,
    onOpenSettingsSection: (SettingsSection) -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val context = LocalContext.current
    val searchHintText = stringResource(R.string.search_hint)
    var query by remember { mutableStateOf("") }
    var resultsFirstRequesterRef: FocusRequester? = null
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) query = spoken
        }
        runCatching { resultsFirstRequesterRef?.requestFocus() }
    }
    val keyboardFirstRequester = remember { FocusRequester() }
    val resultsFirstRequester = remember { FocusRequester() }.also { resultsFirstRequesterRef = it }

    val appResults = remember(query, apps) { GlobalSearchEngine.searchApps(query, apps, blockedPackages) }
    val contResults = remember(query, continueItems) { GlobalSearchEngine.searchContinueWatching(query, continueItems) }
    val labelAppearance = stringResource(R.string.settings_nav_appearance)
    val labelBackground = stringResource(R.string.settings_nav_background_lock)
    val labelWatchNext = stringResource(R.string.settings_nav_watch_next)
    val labelDebloat = stringResource(R.string.settings_nav_cleanyourtv)
    val labelSystem = stringResource(R.string.settings_nav_system)
    val labelSystemPerf = stringResource(R.string.settings_nav_system_perf)
    val labelDevLab = stringResource(R.string.settings_nav_dev_lab)
    val labelAboutBtn = stringResource(R.string.settings_about_privacy_updates_btn)
    val subAppearance = stringResource(R.string.settings_menu_theme_title)
    val subBackground = stringResource(R.string.settings_nav_dynamic_wallpaper)
    val subWatchNext = stringResource(R.string.settings_watch_next_hero_title)
    val subSystem = stringResource(R.string.settings_nav_system_perf)
    val subAbout = stringResource(R.string.about_brand_tagline)
    val subDevLab = stringResource(R.string.settings_dev_lab_banner_desc)
    val settingsLabels: (SettingsSection) -> String = { section ->
        when (section) {
            SettingsSection.APPEARANCE -> labelAppearance
            SettingsSection.BACKGROUND_LOCK -> labelBackground
            SettingsSection.WATCH_NEXT -> labelWatchNext
            SettingsSection.PUREG_DEBLOAT -> labelDebloat
            SettingsSection.SYSTEM_PERFORMANCE -> labelSystem
            SettingsSection.DEV_LAB -> labelDevLab
            SettingsSection.ABOUT_UPDATES -> labelAboutBtn
        }
    }
    val settingsSubtitles: (SettingsSection) -> String = { section ->
        when (section) {
            SettingsSection.APPEARANCE -> subAppearance
            SettingsSection.BACKGROUND_LOCK -> subBackground
            SettingsSection.WATCH_NEXT -> subWatchNext
            SettingsSection.PUREG_DEBLOAT -> labelDebloat
            SettingsSection.SYSTEM_PERFORMANCE -> subSystem
            SettingsSection.DEV_LAB -> subDevLab
            SettingsSection.ABOUT_UPDATES -> subAbout
        }
    }
    val settingsResults = remember(query, labelAppearance, labelBackground, labelWatchNext, labelDebloat, labelSystem, labelDevLab, labelAboutBtn, subAppearance, subBackground, subWatchNext, subSystem, subAbout, subDevLab) {
        GlobalSearchEngine.searchSettings(query, settingsLabels, settingsSubtitles)
    }
    val hasQuery = query.isNotBlank()
    val totalResults = appResults.size + contResults.size + settingsResults.size

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { keyboardFirstRequester.requestFocus() }
    }

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    // BACK fecha sempre o diálogo (limpar a query fica no botão "Limpar" do cabeçalho).
    BackHandler { close() }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.surfaceDim.copy(alpha = 0.92f))
                .padding(horizontal = 48.dp, vertical = 27.dp),
        ) {
            PureGGlassDialogSurface(
                shape = RoundedCornerShape(scheme.cardRadius),
                cornerRadius = scheme.cardRadius,
                fallbackContainerColor = scheme.sheetSurface,
                // Altura EXATA finita: a Row com weight(1f) e a LazyColumn de resultados
                // precisam de constraints finitas (heightIn max não basta — crash de
                // scroll infinito detetado pelo androidTest T4).
                modifier = Modifier.fillMaxWidth().height(640.dp),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.search_title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                            ),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = if (hasQuery) query else stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 14.sp),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Visible,
                        )
                    }
                    SearchHeaderButton(
                        label = stringResource(R.string.search_voice),
                        iconRes = R.drawable.ic_mic,
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-PT")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, searchHintText)
                            }
                            try {
                                voiceLauncher.launch(intent)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, R.string.search_voice_unavailable, Toast.LENGTH_SHORT).show()
                            } catch (_: SecurityException) {
                                Toast.makeText(context, R.string.search_voice_unavailable, Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                    SearchHeaderButton(
                        label = stringResource(R.string.search_clear),
                        icon = Icons.Rounded.Close,
                        onClick = {
                            query = ""
                            runCatching { keyboardFirstRequester.requestFocus() }
                        },
                    )
                    SearchHeaderButton(
                        label = stringResource(R.string.app_menu_close),
                        icon = Icons.Rounded.Close,
                        onClick = { close() },
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // Teclado QWERTY
                    SearchKeyboard(
                        onKey = { key ->
                            query = when (key) {
                                "\b" -> query.dropLast(1)
                                " " -> if (query.isNotEmpty() && !query.endsWith(" ")) query + " " else query
                                else -> query + key
                            }
                        },
                        firstFocusRequester = keyboardFirstRequester,
                        resultsFocusRequester = resultsFirstRequester,
                        onRightToResults = { runCatching { resultsFirstRequester.requestFocus() } },
                        modifier = Modifier.weight(0.42f),
                    )

                    Box(modifier = Modifier.weight(0.58f)) {
                        if (!hasQuery) {
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = scheme.bodyFont, fontSize = 16.sp),
                                color = scheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier.padding(12.dp),
                            )
                        } else if (totalResults == 0) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.search_no_results_title),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Visible,
                                )
                                Text(
                                    text = stringResource(R.string.search_no_results_desc),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 14.sp),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 4,
                                    overflow = TextOverflow.Visible,
                                )
                                SearchHeaderButton(
                                    label = stringResource(R.string.empty_offline_retry),
                                    icon = Icons.Rounded.Close,
                                    onClick = {
                                        query = ""
                                        runCatching { keyboardFirstRequester.requestFocus() }
                                    },
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().focusGroup(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (appResults.isNotEmpty()) {
                                    item(key = "search_apps_h") {
                                        SearchSectionHeader(stringResource(R.string.search_apps_title) + " (${appResults.size})")
                                    }
                                    items(appResults, key = { "app_${it.app.packageName}" }) { result ->
                                        SearchResultRow(
                                            title = result.app.label,
                                            subtitle = result.app.packageName,
                                            actionHint = stringResource(R.string.search_open),
                                            first = appResults.firstOrNull() == result && contResults.isEmpty(),
                                            firstFocusRequester = resultsFirstRequester,
                                            onClick = { close(); onOpenApp(result.app) },
                                            onLongClick = { close(); onOpenAppMenu(result.app) },
                                        )
                                    }
                                }
                                if (contResults.isNotEmpty()) {
                                    item(key = "search_cont_h") {
                                        SearchSectionHeader(stringResource(R.string.search_continue_title) + " (${contResults.size})")
                                    }
                                    items(contResults, key = { "cw_${it.item.id}" }) { result ->
                                        val sub = listOfNotNull(result.item.episodeTitle, result.item.appLabel).joinToString(" · ")
                                        SearchResultRow(
                                            title = result.item.title,
                                            subtitle = sub.ifBlank { result.item.packageName },
                                            actionHint = stringResource(R.string.search_open),
                                            first = appResults.isEmpty() && contResults.firstOrNull() == result,
                                            firstFocusRequester = resultsFirstRequester,
                                            onClick = { close(); onOpenContinueItem(result.item) },
                                            onLongClick = { close(); onOpenContinueItem(result.item) },
                                        )
                                    }
                                }
                                if (settingsResults.isNotEmpty()) {
                                    item(key = "search_set_h") {
                                        SearchSectionHeader(stringResource(R.string.search_settings_title) + " (${settingsResults.size})")
                                    }
                                    items(settingsResults, key = { "set_${it.section.name}" }) { result ->
                                        SearchResultRow(
                                            title = settingsLabels(result.section),
                                            subtitle = settingsSubtitles(result.section).ifBlank { stringResource(R.string.nav_settings) },
                                            actionHint = stringResource(R.string.search_open),
                                            first = appResults.isEmpty() && contResults.isEmpty() && settingsResults.firstOrNull() == result,
                                            firstFocusRequester = resultsFirstRequester,
                                            onClick = { close(); onOpenSettingsSection(result.section) },
                                            onLongClick = { close(); onOpenSettingsSection(result.section) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(text: String) {
    val scheme = LocalPureGVisualScheme.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = scheme.labelFont,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontSize = 13.sp,
        ),
        color = scheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Visible,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun SearchHeaderButton(
    label: String,
    icon: ImageVector? = null,
    iconRes: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (iconRes != null) {
                Icon(painterResource(iconRes), contentDescription = null, tint = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont, fontSize = 13.sp),
                color = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Visible,
            )
        }
    }
}

@Composable
private fun SearchResultRow(
    title: String,
    subtitle: String,
    actionHint: String,
    first: Boolean,
    firstFocusRequester: FocusRequester,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember(title) { mutableStateOf(false) }
    val shape = RoundedCornerShape(scheme.cardRadius.coerceAtMost(18.dp))
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (first) Modifier.focusRequester(firstFocusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    ),
                    color = if (isFocused) scheme.itemFocusedText else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
                        color = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
            Text(
                text = actionHint,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont, fontSize = 12.sp),
                color = if (isFocused) scheme.itemFocusedText else scheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Visible,
            )
        }
    }
}

@Composable
private fun SearchKeyboard(
    onKey: (String) -> Unit,
    firstFocusRequester: FocusRequester,
    resultsFocusRequester: FocusRequester,
    onRightToResults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m"),
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
    )
    val scheme = LocalPureGVisualScheme.current
    Column(
        modifier = modifier.focusGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = scheme.labelFont,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                fontSize = 12.sp,
            ),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Visible,
        )
        rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEachIndexed { colIndex, key ->
                    SearchKeyButton(
                        label = key.uppercase(),
                        isFirst = rowIndex == 0 && colIndex == 0,
                        firstFocusRequester = firstFocusRequester,
                        resultsFocusRequester = resultsFocusRequester,
                        onRightEdge = colIndex == row.lastIndex,
                        onRight = onRightToResults,
                        onClick = { onKey(key) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SearchKeyButton(
                label = stringResource(R.string.search_space),
                isFirst = false,
                firstFocusRequester = firstFocusRequester,
                onRightEdge = false,
                onRight = onRightToResults,
                onClick = { onKey(" ") },
                modifier = Modifier.weight(2f),
            )
            SearchKeyButton(
                label = stringResource(R.string.search_backspace),
                isFirst = false,
                firstFocusRequester = firstFocusRequester,
                resultsFocusRequester = resultsFocusRequester,
                onRightEdge = true,
                onRight = onRightToResults,
                onClick = { onKey("\b") },
                modifier = Modifier.weight(1.4f),
            )
            SearchKeyButton(
                label = stringResource(R.string.search_go),
                isFirst = false,
                firstFocusRequester = firstFocusRequester,
                resultsFocusRequester = resultsFocusRequester,
                onRightEdge = true,
                onRight = onRightToResults,
                onClick = { onRightToResults() },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SearchKeyButton(
    label: String,
    isFirst: Boolean,
    firstFocusRequester: FocusRequester,
    resultsFocusRequester: FocusRequester? = null,
    onRightEdge: Boolean,
    onRight: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val layoutDirection = LocalLayoutDirection.current
    var isFocused by remember(label) { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(52.dp)
            .then(if (isFirst) Modifier.focusRequester(firstFocusRequester) else Modifier)
            .focusProperties {
                // Ponte teclado->resultados respeitando RTL: em RTL usa ESQUERDA fisica.
                if (onRightEdge && resultsFocusRequester != null) {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        end = resultsFocusRequester,
                    )
                }
            }
            .onFocusChanged { state ->
                isFocused = state.isFocused
            },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isFocused) scheme.itemFocusedBg else androidx.compose.ui.graphics.Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                ),
                color = if (isFocused) scheme.itemFocusedText else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Visible,
            )
        }
    }
}
