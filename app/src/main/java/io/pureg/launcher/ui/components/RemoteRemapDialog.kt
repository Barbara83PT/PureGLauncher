package io.pureg.launcher.ui.components

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService
import io.pureg.launcher.feature.homebutton.RemoteKeyAction
import io.pureg.launcher.feature.homebutton.RemoteKeyMapping
import io.pureg.launcher.feature.homebutton.RemoteRemapStore
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.themes.nothing.DotIndicator
import io.pureg.launcher.ui.themes.nothing.nothingPanelDotGrid
import io.pureg.launcher.ui.themes.nothing.rememberNothingDotTokens

private enum class RemapGestureSlot {
    SINGLE,
    DOUBLE,
    LONG,
}

private enum class ActionPickerTab {
    SYSTEM,
    APPS,
}

/**
 * Política pura (testável em JVM) de navegação `BACK` em 4 níveis no diálogo Mestre-Detalhe
 * de remapeamento de teclas do comando.
 */
internal object RemoteRemapBackPolicy {
    sealed interface BackOutcome {
        data object CancelLearning : BackOutcome
        data object CloseActionPicker : BackOutcome
        data object ReturnToLeftPane : BackOutcome
        data object CloseDialog : BackOutcome
    }

    fun resolveBackAction(
        isLearningKey: Boolean,
        isActionPickerOpen: Boolean,
        isFocusInRightPane: Boolean,
    ): BackOutcome = when {
        isLearningKey -> BackOutcome.CancelLearning
        isActionPickerOpen -> BackOutcome.CloseActionPicker
        isFocusInRightPane -> BackOutcome.ReturnToLeftPane
        else -> BackOutcome.CloseDialog
    }
}

/**
 * Diálogo Mestre-Detalhe de 2 colunas para remapeamento de teclas do comando em Android TV:
 * - Faixa condicional no topo caso o serviço de Acessibilidade não esteja ativo;
 * - Coluna Esquerda (~38%): botão `+ Adicionar botão` + lista de botões mapeados (`1×` / `2×` / `Longo`);
 * - Coluna Direita (~62%): cabeçalho com nome, código discreto e `Remover` + 3 gestos focáveis;
 * - Seletor de ação em 2 separadores (**Ações do Sistema** e **Abrir Aplicação** com ícones) com gravação imediata.
 */
@Composable
fun RemoteRemapDialog(
    installedApps: List<InstalledApp>,
    isAccessibilityEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit,
    onAccessibilityDisclosureDeclined: () -> Unit = {},
    onClosedFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    val layoutDirection = LocalLayoutDirection.current
    val perfProfile = LocalPerformanceProfile.current
    val ultraLight = perfProfile.ultraLightActive
    val preferRgb565 = perfProfile.preferRgb565
    val isNothing = scheme.profile.isNothing
    val nothingTokens = rememberNothingDotTokens()

    val addButtonFocusRequester = remember { FocusRequester() }
    val selectedLeftItemFocusRequester = remember { FocusRequester() }
    val accessibilityBtnFocusRequester = remember { FocusRequester() }
    val singleGestureFocusRequester = remember { FocusRequester() }
    val doubleGestureFocusRequester = remember { FocusRequester() }
    val longGestureFocusRequester = remember { FocusRequester() }
    val removeButtonFocusRequester = remember { FocusRequester() }
    val pickerTabSystemFocusRequester = remember { FocusRequester() }
    val pickerTabAppsFocusRequester = remember { FocusRequester() }
    val pickerFirstActionFocusRequester = remember { FocusRequester() }
    val learningCancelFocusRequester = remember { FocusRequester() }

    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var savedMappings by remember { mutableStateOf(RemoteRemapStore.loadAll(context)) }
    // Botão recém-aprendido ainda sem ações configuradas (para permanecer visível na lista)
    var draftMapping by remember { mutableStateOf<RemoteKeyMapping?>(null) }
    var selectedStorageKey by remember {
        mutableStateOf(savedMappings.firstOrNull()?.storageKey)
    }
    var isLearningKey by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<RemapGestureSlot?>(null) }
    var pendingGestureFocusSlot by remember { mutableStateOf<RemapGestureSlot?>(null) }
    var pendingAddButtonFocus by remember { mutableStateOf(false) }
    var pickerTab by remember { mutableStateOf(ActionPickerTab.SYSTEM) }
    var attachedSelectedStorageKey by remember { mutableStateOf<String?>(null) }
    var isFocusInRightPane by remember { mutableStateOf(false) }

    val keyStarLabel = stringResource(R.string.remote_remap_key_star)
    val keyTvInputLabel = stringResource(R.string.remote_remap_key_tv_input)
    val keyMenuLabel = stringResource(R.string.remote_remap_key_menu)
    val keyGuideLabel = stringResource(R.string.remote_remap_key_guide)
    val keyMuteLabel = stringResource(R.string.remote_remap_key_mute)
    val keyRedLabel = stringResource(R.string.remote_remap_key_red)
    val keyGreenLabel = stringResource(R.string.remote_remap_key_green)
    val keyYellowLabel = stringResource(R.string.remote_remap_key_yellow)
    val keyBlueLabel = stringResource(R.string.remote_remap_key_blue)

    val actDefaultLabel = stringResource(R.string.remote_remap_action_default)
    val actHomeLabel = stringResource(R.string.remote_remap_action_home)
    val actAppsLabel = stringResource(R.string.remote_remap_action_apps)
    val actScreensaverLabel = stringResource(R.string.remote_remap_action_screensaver)
    val actSettingsLabel = stringResource(R.string.remote_remap_action_settings)
    val actDisableLabel = stringResource(R.string.remote_remap_action_disable)
    val actAppPrefix = stringResource(R.string.remote_remap_action_app_prefix)

    val systemActions = remember(
        actDefaultLabel, actHomeLabel, actAppsLabel, actScreensaverLabel, actSettingsLabel, actDisableLabel,
    ) {
        listOf(
            RemoteKeyAction.Default to actDefaultLabel,
            RemoteKeyAction.DisableButton to actDisableLabel,
            RemoteKeyAction.OpenPureGHome to actHomeLabel,
            RemoteKeyAction.OpenPureGApps to actAppsLabel,
            RemoteKeyAction.OpenScreensaver to actScreensaverLabel,
            RemoteKeyAction.OpenPureGSettings to actSettingsLabel,
        )
    }

    val sortedApps = remember(installedApps) {
        installedApps.sortedBy { it.label.lowercase() }
    }
    val appsByPackage = remember(sortedApps) {
        sortedApps.associateBy { it.packageName }
    }

    // Lista unificada (mapeamentos gravados + rascunho recém-aprendido se ainda não gravado)
    val visibleMappings = remember(savedMappings, draftMapping) {
        val draft = draftMapping
        if (draft != null && savedMappings.none { it.storageKey == draft.storageKey }) {
            listOf(draft) + savedMappings
        } else {
            savedMappings
        }
    }

    val selectedMapping = remember(visibleMappings, selectedStorageKey) {
        visibleMappings.firstOrNull { it.storageKey == selectedStorageKey }
            ?: visibleMappings.firstOrNull()
    }

    fun closeDialog() {
        PureGHomeAccessibilityService.setKeyLearningCallback(null)
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    fun describeAction(action: RemoteKeyAction): String = when (action) {
        RemoteKeyAction.Default -> actDefaultLabel
        RemoteKeyAction.DisableButton -> actDisableLabel
        RemoteKeyAction.OpenPureGHome -> actHomeLabel
        RemoteKeyAction.OpenPureGApps -> actAppsLabel
        RemoteKeyAction.OpenScreensaver -> actScreensaverLabel
        RemoteKeyAction.OpenPureGSettings -> actSettingsLabel
        is RemoteKeyAction.LaunchApp -> {
            val appName = appsByPackage[action.packageName]?.label ?: action.packageName
            "$actAppPrefix $appName"
        }
    }

    fun gestureRequesterFor(slot: RemapGestureSlot): FocusRequester = when (slot) {
        RemapGestureSlot.SINGLE -> singleGestureFocusRequester
        RemapGestureSlot.DOUBLE -> doubleGestureFocusRequester
        RemapGestureSlot.LONG -> longGestureFocusRequester
    }

    fun returnFocusToLeftPane(): Boolean {
        isFocusInRightPane = false
        val canFocusSelected = selectedMapping != null &&
            attachedSelectedStorageKey == selectedMapping.storageKey
        val movedToSelected = if (canFocusSelected) {
            runCatching { selectedLeftItemFocusRequester.requestFocus() }.isSuccess
        } else {
            false
        }
        if (movedToSelected) {
            return true
        }
        return runCatching { addButtonFocusRequester.requestFocus() }.isSuccess
    }

    val handleBack: () -> Unit = {
        when (
            RemoteRemapBackPolicy.resolveBackAction(
                isLearningKey = isLearningKey,
                isActionPickerOpen = editingSlot != null,
                isFocusInRightPane = isFocusInRightPane,
            )
        ) {
            RemoteRemapBackPolicy.BackOutcome.CancelLearning -> {
                isLearningKey = false
                pendingAddButtonFocus = true
            }
            RemoteRemapBackPolicy.BackOutcome.CloseActionPicker -> {
                pendingGestureFocusSlot = editingSlot
                editingSlot = null
            }
            RemoteRemapBackPolicy.BackOutcome.ReturnToLeftPane -> {
                returnFocusToLeftPane()
            }
            RemoteRemapBackPolicy.BackOutcome.CloseDialog -> closeDialog()
        }
    }

    val returnToLeftKey = if (layoutDirection == LayoutDirection.Rtl) {
        Key.DirectionRight
    } else {
        Key.DirectionLeft
    }
    val returnToLeftKeyModifier = Modifier.onPreviewKeyEvent { keyEvent ->
        if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == returnToLeftKey) {
            returnFocusToLeftPane()
        } else {
            false
        }
    }

    LaunchedEffect(isAccessibilityEnabled) {
        if (!isAccessibilityEnabled) {
            isLearningKey = false
        }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { addButtonFocusRequester.requestFocus() }
    }

    LaunchedEffect(editingSlot, isLearningKey, pendingGestureFocusSlot, pendingAddButtonFocus) {
        when {
            isLearningKey -> {
                withFrameNanos { }
                runCatching { learningCancelFocusRequester.requestFocus() }
            }
            editingSlot == null && pendingGestureFocusSlot != null -> {
                val targetSlot = pendingGestureFocusSlot
                pendingGestureFocusSlot = null
                if (targetSlot != null) {
                    withFrameNanos { }
                    runCatching { gestureRequesterFor(targetSlot).requestFocus() }
                }
            }
            editingSlot == null && pendingAddButtonFocus -> {
                pendingAddButtonFocus = false
                withFrameNanos { }
                runCatching { addButtonFocusRequester.requestFocus() }
            }
        }
    }

    LaunchedEffect(editingSlot, pickerTab) {
        if (editingSlot != null) {
            withFrameNanos { }
            val hasItems = if (pickerTab == ActionPickerTab.SYSTEM) {
                systemActions.isNotEmpty()
            } else {
                sortedApps.isNotEmpty()
            }
            runCatching {
                if (hasItems) {
                    pickerFirstActionFocusRequester.requestFocus()
                } else if (pickerTab == ActionPickerTab.SYSTEM) {
                    pickerTabSystemFocusRequester.requestFocus()
                } else {
                    pickerTabAppsFocusRequester.requestFocus()
                }
            }
        }
    }

    DisposableEffect(isLearningKey) {
        if (isLearningKey) {
            PureGHomeAccessibilityService.setKeyLearningCallback { keyCode, scanCode ->
                if (!isLearningKey) return@setKeyLearningCallback
                val storageKey = RemoteRemapStore.storageKeyFor(keyCode, scanCode) ?: return@setKeyLearningCallback
                val pretty = when (keyCode) {
                    KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_MACRO_1 -> keyStarLabel
                    KeyEvent.KEYCODE_TV_INPUT -> keyTvInputLabel
                    KeyEvent.KEYCODE_MENU -> keyMenuLabel
                    KeyEvent.KEYCODE_GUIDE -> keyGuideLabel
                    KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE -> keyMuteLabel
                    KeyEvent.KEYCODE_PROG_RED -> keyRedLabel
                    KeyEvent.KEYCODE_PROG_GREEN -> keyGreenLabel
                    KeyEvent.KEYCODE_PROG_YELLOW -> keyYellowLabel
                    KeyEvent.KEYCODE_PROG_BLUE -> keyBlueLabel
                    KeyEvent.KEYCODE_UNKNOWN -> "Scan #$scanCode"
                    else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
                }
                val existing = RemoteRemapStore.findMappingByStorageKey(context, storageKey)
                isLearningKey = false
                if (existing != null) {
                    draftMapping = null
                    selectedStorageKey = existing.storageKey
                } else {
                    val fresh = RemoteKeyMapping(
                        keyCode = keyCode,
                        scanCode = scanCode,
                        label = pretty,
                    )
                    draftMapping = fresh
                    selectedStorageKey = fresh.storageKey
                }
                editingSlot = null
                pendingGestureFocusSlot = RemapGestureSlot.SINGLE
            }
        } else {
            PureGHomeAccessibilityService.setKeyLearningCallback(null)
        }
        onDispose { PureGHomeAccessibilityService.setKeyLearningCallback(null) }
    }

    val panelShape = RoundedCornerShape(scheme.cardRadius)
    val chipShape = RoundedCornerShape(scheme.chipRadius)

    PureGTvDialog(
        onDismissRequest = handleBack,
    ) {
        // Mantém BackHandler sempre ativo: em modo de aprendizagem, o 1.º BACK
        // cancela apenas a captura em vez de propagar ao Dialog.
        BackHandler(enabled = true, onBack = handleBack)
        BoxWithConstraints {
            val isCompactLayout = maxWidth < 700.dp || maxHeight < 360.dp
            val outerPadH = if (isCompactLayout) 16.dp else 24.dp
            val outerPadV = if (isCompactLayout) 14.dp else 20.dp
            val dialogMaxH = if (maxHeight < 480.dp) maxHeight else 480.dp

            PureGGlassDialogSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 860.dp)
                    .heightIn(max = dialogMaxH),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isNothing) {
                                Modifier.nothingPanelDotGrid(
                                    ultraLightActive = ultraLight,
                                    dotColor = scheme.onSurface.copy(alpha = 0.05f),
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusProperties { canFocus = !isLearningKey }
                            .padding(horizontal = outerPadH, vertical = outerPadV),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactLayout) 8.dp else 12.dp),
                    ) {
                    // Cabeçalho do diálogo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isNothing) {
                                    DotIndicator(color = nothingTokens.focusDot, sizeDp = 8.dp)
                                }
                                val dialogTitle = stringResource(R.string.settings_remote_remap_title)
                                Text(
                                    text = if (isNothing) dialogTitle.uppercase() else dialogTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        letterSpacing = if (isNothing) 0.6.sp else 0.sp,
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = stringResource(R.string.settings_remote_remap_desc),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 13.sp,
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        PureGFilterChip(
                            label = if (isNothing) {
                                stringResource(R.string.app_menu_close).uppercase()
                            } else {
                                stringResource(R.string.app_menu_close)
                            },
                            selected = false,
                            onClick = { closeDialog() },
                            modifier = Modifier.onFocusChanged { if (it.hasFocus) isFocusInRightPane = false },
                        )
                    }

                    // 1. Faixa de aviso condicional no topo (apenas se Acessibilidade inativa)
                    if (!isAccessibilityEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(panelShape)
                                .background(scheme.warningContainer)
                                .border(1.dp, scheme.warning.copy(alpha = 0.5f), panelShape)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = scheme.warning,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.remote_remap_need_accessibility),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            RemapCompactButton(
                                label = stringResource(R.string.remote_remap_open_accessibility),
                                highlighted = true,
                                onClick = { showAccessibilityDisclosure = true },
                                modifier = Modifier
                                    .focusRequester(accessibilityBtnFocusRequester)
                                    .onFocusChanged { if (it.hasFocus) isFocusInRightPane = false }
                                    .focusProperties { down = addButtonFocusRequester },
                            )
                        }
                    }

                    // Corpo Mestre-Detalhe em 2 colunas (~38% esquerda / ~62% direita)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // 2. COLUNA ESQUERDA (~38%) — Lista de Botões
                        Column(
                            modifier = Modifier
                                .weight(0.38f)
                                .fillMaxHeight()
                                .focusGroup()
                                .onFocusChanged { if (it.hasFocus) isFocusInRightPane = false }
                                .clip(panelShape)
                                .background(scheme.cardSurface.copy(alpha = 0.72f))
                                .border(1.dp, scheme.outlineVariant, panelShape)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RemapPrimaryAddButton(
                                label = stringResource(R.string.remote_remap_add_button),
                                onClick = {
                                    if (isAccessibilityEnabled) {
                                        editingSlot = null
                                        isLearningKey = true
                                    } else {
                                        showAccessibilityDisclosure = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(addButtonFocusRequester)
                                    .focusProperties {
                                        if (!isAccessibilityEnabled) {
                                            up = accessibilityBtnFocusRequester
                                        }
                                        applyHorizontalFocus(
                                            layoutDirection = layoutDirection,
                                            start = FocusRequester.Cancel,
                                            end = if (selectedMapping != null && editingSlot == null) {
                                                singleGestureFocusRequester
                                            } else {
                                                FocusRequester.Cancel
                                            },
                                        )
                                    },
                            )

                            if (visibleMappings.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.remote_remap_empty_title),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = scheme.headlineFont,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = scheme.onSurface,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = stringResource(R.string.remote_remap_empty_desc),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = scheme.bodyFont,
                                            ),
                                            color = scheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                val leftListState = rememberLazyListState()
                                LazyColumn(
                                    state = leftListState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .verticalFadingEdges(
                                            topHeight = if (leftListState.canScrollBackward) 12.dp else 0.dp,
                                            bottomHeight = if (leftListState.canScrollForward) 16.dp else 0.dp,
                                            enabled = !ultraLight,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                ) {
                                    items(
                                        items = visibleMappings,
                                        key = { it.storageKey },
                                        contentType = { "remap_mapping_row" },
                                    ) { item ->
                                        val isSelected = selectedMapping?.storageKey == item.storageKey
                                        DisposableEffect(item.storageKey, isSelected) {
                                            if (isSelected) {
                                                attachedSelectedStorageKey = item.storageKey
                                            }
                                            onDispose {
                                                if (attachedSelectedStorageKey == item.storageKey) {
                                                    attachedSelectedStorageKey = null
                                                }
                                            }
                                        }
                                        RemapLeftKeyRow(
                                            mapping = item,
                                            selected = isSelected,
                                            onFocused = {
                                                isFocusInRightPane = false
                                                if (selectedStorageKey != item.storageKey) {
                                                    selectedStorageKey = item.storageKey
                                                    editingSlot = null
                                                }
                                            },
                                            onClick = {
                                                selectedStorageKey = item.storageKey
                                                editingSlot = null
                                                pendingGestureFocusSlot = RemapGestureSlot.SINGLE
                                            },
                                            modifier = Modifier
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.focusRequester(selectedLeftItemFocusRequester)
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .focusProperties {
                                                    val hasPickerItems = if (pickerTab == ActionPickerTab.SYSTEM) {
                                                        systemActions.isNotEmpty()
                                                    } else {
                                                        sortedApps.isNotEmpty()
                                                    }
                                                    applyHorizontalFocus(
                                                        layoutDirection = layoutDirection,
                                                        start = FocusRequester.Cancel,
                                                        end = if (editingSlot == null) {
                                                            singleGestureFocusRequester
                                                        } else if (hasPickerItems) {
                                                            pickerFirstActionFocusRequester
                                                        } else {
                                                            pickerTabSystemFocusRequester
                                                        },
                                                    )
                                                },
                                        )
                                    }
                                }
                            }
                        }

                        // 3. COLUNA DIREITA (~62%) — Detalhe do Botão Selecionado ou Seletor de Ação
                        Column(
                            modifier = Modifier
                                .weight(0.62f)
                                .fillMaxHeight()
                                .onFocusChanged { isFocusInRightPane = it.hasFocus }
                                .clip(panelShape)
                                .background(scheme.cardSurface.copy(alpha = 0.72f))
                                .border(1.dp, scheme.outlineVariant, panelShape)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val activeMap = selectedMapping
                            if (activeMap == null) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.remote_remap_select_prompt),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = scheme.bodyFont,
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else if (editingSlot == null) {
                                // Vista principal de detalhe do botão selecionado
                                val technicalCode = if (activeMap.keyCode != KeyEvent.KEYCODE_UNKNOWN) {
                                    "KC ${activeMap.keyCode} · SC ${activeMap.scanCode}"
                                } else {
                                    "SC ${activeMap.scanCode}"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = if (isNothing) activeMap.label.uppercase() else activeMap.label,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = scheme.headlineFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp,
                                                letterSpacing = if (isNothing) 0.8.sp else 0.sp,
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = technicalCode,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = scheme.labelFont,
                                                fontSize = 12.sp,
                                                fontFeatureSettings = "tnum",
                                                letterSpacing = if (isNothing) 0.6.sp else 0.sp,
                                            ),
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }

                                    RemapCompactButton(
                                        label = stringResource(R.string.remote_remap_remove_button),
                                        highlighted = false,
                                        leadingIcon = Icons.Rounded.Delete,
                                        onClick = {
                                            RemoteRemapStore.removeMapping(context, activeMap.storageKey)
                                            if (draftMapping?.storageKey == activeMap.storageKey) {
                                                draftMapping = null
                                            }
                                            savedMappings = RemoteRemapStore.loadAll(context)
                                            selectedStorageKey = savedMappings.firstOrNull()?.storageKey
                                            pendingAddButtonFocus = true
                                        },
                                        modifier = Modifier
                                            .focusRequester(removeButtonFocusRequester)
                                            .then(returnToLeftKeyModifier)
                                            .focusProperties {
                                                down = singleGestureFocusRequester
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    start = if (attachedSelectedStorageKey == activeMap.storageKey) {
                                                        selectedLeftItemFocusRequester
                                                    } else {
                                                        addButtonFocusRequester
                                                    },
                                                    end = FocusRequester.Cancel,
                                                )
                                            },
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(scheme.dividerSubtle),
                                )

                                // Exatamente 3 cartões focáveis: Toque simples, Duplo toque, Toque longo
                                val gestureRows = listOf(
                                    Triple(
                                        RemapGestureSlot.SINGLE,
                                        stringResource(R.string.remote_remap_gesture_single),
                                        activeMap.singleAction,
                                    ),
                                    Triple(
                                        RemapGestureSlot.DOUBLE,
                                        stringResource(R.string.remote_remap_gesture_double),
                                        activeMap.doubleAction,
                                    ),
                                    Triple(
                                        RemapGestureSlot.LONG,
                                        stringResource(R.string.remote_remap_gesture_long),
                                        activeMap.longAction,
                                    ),
                                )

                                val gestureScrollState = rememberScrollState()
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .verticalFadingEdges(
                                            topHeight = if (gestureScrollState.canScrollBackward) 12.dp else 0.dp,
                                            bottomHeight = if (gestureScrollState.canScrollForward) 16.dp else 0.dp,
                                            enabled = !ultraLight,
                                        )
                                        .verticalScroll(gestureScrollState)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    gestureRows.forEachIndexed { idx, (slot, slotTitle, action) ->
                                        val req = gestureRequesterFor(slot)
                                        val prevReq = when (idx) {
                                            0 -> removeButtonFocusRequester
                                            1 -> singleGestureFocusRequester
                                            else -> doubleGestureFocusRequester
                                        }
                                        val nextReq = when (idx) {
                                            0 -> doubleGestureFocusRequester
                                            1 -> longGestureFocusRequester
                                            else -> FocusRequester.Cancel
                                        }
                                        RemapGestureRowCard(
                                            gestureTitle = slotTitle,
                                            actionLabel = describeAction(action),
                                            isCustom = action != RemoteKeyAction.Default,
                                            onClick = {
                                                pickerTab = if (action is RemoteKeyAction.LaunchApp) {
                                                    ActionPickerTab.APPS
                                                } else {
                                                    ActionPickerTab.SYSTEM
                                                }
                                                editingSlot = slot
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(req)
                                                .then(returnToLeftKeyModifier)
                                                .focusProperties {
                                                    up = prevReq
                                                    down = nextReq
                                                    applyHorizontalFocus(
                                                        layoutDirection = layoutDirection,
                                                        start = if (attachedSelectedStorageKey == activeMap.storageKey) {
                                                            selectedLeftItemFocusRequester
                                                        } else {
                                                            addButtonFocusRequester
                                                        },
                                                        end = FocusRequester.Cancel,
                                                    )
                                                },
                                        )
                                    }
                                }
                            } else {
                                // 4. Seletor de Ação em 2 separadores (Ações do Sistema / Abrir Aplicação)
                                val activeSlot = editingSlot ?: RemapGestureSlot.SINGLE
                                val activeAction = when (activeSlot) {
                                    RemapGestureSlot.SINGLE -> activeMap.singleAction
                                    RemapGestureSlot.DOUBLE -> activeMap.doubleAction
                                    RemapGestureSlot.LONG -> activeMap.longAction
                                }
                                val slotTitle = when (activeSlot) {
                                    RemapGestureSlot.SINGLE -> stringResource(R.string.remote_remap_gesture_single)
                                    RemapGestureSlot.DOUBLE -> stringResource(R.string.remote_remap_gesture_double)
                                    RemapGestureSlot.LONG -> stringResource(R.string.remote_remap_gesture_long)
                                }

                                fun applyPickedAction(chosen: RemoteKeyAction) {
                                    val updated = when (activeSlot) {
                                        RemapGestureSlot.SINGLE -> activeMap.copy(singleAction = chosen)
                                        RemapGestureSlot.DOUBLE -> activeMap.copy(doubleAction = chosen)
                                        RemapGestureSlot.LONG -> activeMap.copy(longAction = chosen)
                                    }
                                    RemoteRemapStore.saveMapping(context, updated)
                                    savedMappings = RemoteRemapStore.loadAll(context)
                                    if (updated.hasCustomAction) {
                                        draftMapping = null
                                        selectedStorageKey = updated.storageKey
                                    } else {
                                        draftMapping = updated
                                        selectedStorageKey = updated.storageKey
                                    }
                                    editingSlot = null
                                    pendingGestureFocusSlot = activeSlot
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${activeMap.label} · $slotTitle",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = scheme.headlineFont,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    RemapCompactButton(
                                        label = stringResource(R.string.onboarding_back),
                                        highlighted = false,
                                        onClick = {
                                            editingSlot = null
                                            pendingGestureFocusSlot = activeSlot
                                        },
                                        modifier = Modifier.focusProperties {
                                            down = pickerTabSystemFocusRequester
                                            applyHorizontalFocus(
                                                layoutDirection = layoutDirection,
                                                start = selectedLeftItemFocusRequester,
                                                end = FocusRequester.Cancel,
                                            )
                                        },
                                    )
                                }

                                // 2 separadores: Ações do Sistema | Abrir Aplicação
                                val activePickerListNotEmpty = if (pickerTab == ActionPickerTab.SYSTEM) {
                                    systemActions.isNotEmpty()
                                } else {
                                    sortedApps.isNotEmpty()
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    RemapCompactButton(
                                        label = stringResource(R.string.remote_remap_tab_system),
                                        highlighted = pickerTab == ActionPickerTab.SYSTEM,
                                        onClick = { pickerTab = ActionPickerTab.SYSTEM },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(pickerTabSystemFocusRequester)
                                            .focusProperties {
                                                down = if (activePickerListNotEmpty) {
                                                    pickerFirstActionFocusRequester
                                                } else {
                                                    FocusRequester.Cancel
                                                }
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    start = FocusRequester.Cancel,
                                                    end = pickerTabAppsFocusRequester,
                                                )
                                            },
                                    )
                                    RemapCompactButton(
                                        label = stringResource(R.string.remote_remap_tab_apps),
                                        highlighted = pickerTab == ActionPickerTab.APPS,
                                        onClick = { pickerTab = ActionPickerTab.APPS },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(pickerTabAppsFocusRequester)
                                            .focusProperties {
                                                down = if (activePickerListNotEmpty) {
                                                    pickerFirstActionFocusRequester
                                                } else {
                                                    FocusRequester.Cancel
                                                }
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    start = pickerTabSystemFocusRequester,
                                                    end = FocusRequester.Cancel,
                                                )
                                            },
                                    )
                                }

                                if (pickerTab == ActionPickerTab.SYSTEM) {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .verticalFadingEdges(enabled = !ultraLight),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        contentPadding = PaddingValues(vertical = 2.dp),
                                    ) {
                                        itemsIndexed(
                                            items = systemActions,
                                            key = { _, entry -> entry.first.rawValue },
                                            contentType = { _, _ -> "remap_system_action" },
                                        ) { idx, (action, label) ->
                                            RemapActionOptionRow(
                                                title = label,
                                                selected = activeAction == action,
                                                iconRequest = null,
                                                onClick = { applyPickedAction(action) },
                                                modifier = Modifier
                                                    .then(
                                                        if (idx == 0) {
                                                            Modifier
                                                                .focusRequester(pickerFirstActionFocusRequester)
                                                                .focusProperties { up = pickerTabSystemFocusRequester }
                                                        } else {
                                                            Modifier
                                                        },
                                                    )
                                                    .focusProperties {
                                                        applyHorizontalFocus(
                                                            layoutDirection = layoutDirection,
                                                            start = selectedLeftItemFocusRequester,
                                                            end = FocusRequester.Cancel,
                                                        )
                                                    },
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .verticalFadingEdges(enabled = !ultraLight),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        contentPadding = PaddingValues(vertical = 2.dp),
                                    ) {
                                        itemsIndexed(
                                            items = sortedApps,
                                            key = { _, app -> app.packageName },
                                            contentType = { _, _ -> "remap_app_action" },
                                        ) { idx, app ->
                                            val appAction = RemoteKeyAction.LaunchApp(app.packageName)
                                            val iconReq = remember(app.packageName, app.activityName, preferRgb565) {
                                                AppIconRequest(
                                                    packageName = app.packageName,
                                                    activityName = app.activityName,
                                                    preferBanner = false,
                                                    padNonAdaptiveIcon = true,
                                                    targetWidthPx = 64,
                                                    targetHeightPx = 64,
                                                    preferRgb565 = preferRgb565,
                                                )
                                            }
                                            RemapActionOptionRow(
                                                title = app.label,
                                                selected = activeAction == appAction,
                                                iconRequest = iconReq,
                                                onClick = { applyPickedAction(appAction) },
                                                modifier = Modifier
                                                    .then(
                                                        if (idx == 0) {
                                                            Modifier
                                                                .focusRequester(pickerFirstActionFocusRequester)
                                                                .focusProperties { up = pickerTabAppsFocusRequester }
                                                        } else {
                                                            Modifier
                                                        },
                                                    )
                                                    .focusProperties {
                                                        applyHorizontalFocus(
                                                            layoutDirection = layoutDirection,
                                                            start = selectedLeftItemFocusRequester,
                                                            end = FocusRequester.Cancel,
                                                        )
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Overlay limpo de aprendizagem de tecla
                if (isLearningKey) {
                    val learningScrollState = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scheme.surface.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .widthIn(max = 480.dp)
                                .heightIn(max = (dialogMaxH - 24.dp).coerceAtLeast(180.dp))
                                .clip(panelShape)
                                .background(scheme.cardSurface)
                                .border(2.dp, if (isNothing) nothingTokens.focusDot else scheme.primary, panelShape)
                                .verticalFadingEdges(
                                    topHeight = if (learningScrollState.canScrollBackward) 12.dp else 0.dp,
                                    bottomHeight = if (learningScrollState.canScrollForward) 16.dp else 0.dp,
                                    enabled = !ultraLight,
                                )
                                .verticalScroll(learningScrollState)
                                .padding(horizontal = if (isCompactLayout) 20.dp else 28.dp, vertical = if (isCompactLayout) 16.dp else 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isNothing) {
                                    DotIndicator(color = nothingTokens.focusDot, sizeDp = 10.dp)
                                }
                                val learningTitle = stringResource(R.string.remote_remap_learning_title)
                                Text(
                                    text = if (isNothing) learningTitle.uppercase() else learningTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = if (isNothing) 0.6.sp else 0.sp,
                                    ),
                                    color = scheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Text(
                                text = stringResource(R.string.remote_remap_learning_wait),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                ),
                                color = if (isNothing) nothingTokens.focusDot else scheme.primary,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.remote_remap_learning_cancel_hint),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = scheme.bodyFont,
                                ),
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            PureGFilterChip(
                                label = if (isNothing) {
                                    stringResource(android.R.string.cancel).uppercase()
                                } else {
                                    stringResource(android.R.string.cancel)
                                },
                                selected = false,
                                onClick = {
                                    isLearningKey = false
                                    pendingAddButtonFocus = true
                                },
                                modifier = Modifier
                                    .focusRequester(learningCancelFocusRequester)
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        down = FocusRequester.Cancel
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                    },
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onClosedFocusRequester = if (!isAccessibilityEnabled) accessibilityBtnFocusRequester else addButtonFocusRequester,
            onAccept = {
                showAccessibilityDisclosure = false
                onOpenAccessibilitySettings()
            },
            onDecline = {
                showAccessibilityDisclosure = false
                onAccessibilityDisclosureDeclined()
            },
        )
    }
}

@Composable
private fun RemapPrimaryAddButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val shape = RoundedCornerShape(scheme.chipRadius)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = TvFocusDefaults.cardBorder(shape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (isNothing) label.uppercase() else label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (isNothing) 0.5.sp else 0.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RemapLeftKeyRow(
    mapping: RemoteKeyMapping,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val nothingTokens = rememberNothingDotTokens()
    val shape = RoundedCornerShape(scheme.chipRadius)
    var isFocused by remember { mutableStateOf(false) }

    val longBadge = stringResource(R.string.remote_remap_badge_long)
    val badges = buildList {
        if (mapping.singleAction != RemoteKeyAction.Default) add("1×")
        if (mapping.doubleAction != RemoteKeyAction.Default) add("2×")
        if (mapping.longAction != RemoteKeyAction.Default) {
            add(if (isNothing) longBadge.uppercase() else longBadge)
        }
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.itemSelectedBg else scheme.surfaceContainerHigh,
            contentColor = if (selected) scheme.itemSelectedText else scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) {
                Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = shape)
            } else {
                Border(BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)), shape = shape)
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = TvFocusDefaults.cardScale(isListRow = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isNothing && selected) {
                    DotIndicator(color = nothingTokens.focusDot, sizeDp = 6.dp)
                }
                Text(
                    text = if (isNothing) mapping.label.uppercase() else mapping.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = if (isNothing) 0.6.sp else 0.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (badges.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    badges.forEach { badge ->
                        val badgeFg = when {
                            isFocused -> scheme.itemFocusedText
                            selected -> if (isNothing) scheme.onSurface else scheme.onPrimaryContainer
                            else -> scheme.onSurfaceVariant
                        }
                        val badgeBg = when {
                            isFocused -> scheme.itemFocusedText.copy(alpha = 0.16f)
                            selected -> if (isNothing) {
                                nothingTokens.focusDot.copy(alpha = 0.24f)
                            } else {
                                scheme.onPrimaryContainer.copy(alpha = 0.20f)
                            }
                            else -> scheme.surfaceContainerHighest
                        }
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                letterSpacing = if (isNothing) 0.5.sp else 0.sp,
                            ),
                            color = badgeFg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(scheme.chipRadius))
                                .background(badgeBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemapGestureRowCard(
    gestureTitle: String,
    actionLabel: String,
    isCustom: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val nothingTokens = rememberNothingDotTokens()
    val shape = RoundedCornerShape(scheme.cardRadius)
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = TvFocusDefaults.cardColors(),
        border = TvFocusDefaults.cardBorder(shape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isNothing && isCustom) {
                        DotIndicator(color = nothingTokens.focusDot, sizeDp = 6.dp)
                    }
                    Text(
                        text = if (isNothing) gestureTitle.uppercase() else gestureTitle,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (isNothing) 0.7.sp else 0.sp,
                        ),
                        color = if (isFocused) {
                            scheme.itemFocusedText.copy(alpha = 0.78f)
                        } else {
                            scheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = if (isCustom) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 15.sp,
                    ),
                    color = when {
                        isFocused -> scheme.itemFocusedText
                        isCustom && !isNothing -> scheme.primary
                        else -> scheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RemapActionOptionRow(
    title: String,
    selected: Boolean,
    iconRequest: AppIconRequest?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.chipRadius)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.itemSelectedBg else scheme.surfaceContainerHigh,
            contentColor = if (selected) scheme.itemSelectedText else scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = TvFocusDefaults.cardBorder(shape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconRequest != null) {
                AsyncImage(
                    model = iconRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(scheme.chipRadius)),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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

@Composable
private fun RemapCompactButton(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val shape = RoundedCornerShape(scheme.chipRadius)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (highlighted) scheme.primaryContainer else scheme.surfaceContainerHigh,
            contentColor = if (highlighted) scheme.onPrimaryContainer else scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = TvFocusDefaults.cardBorder(shape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = if (isNothing) label.uppercase() else label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                    letterSpacing = if (isNothing) 0.5.sp else 0.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
