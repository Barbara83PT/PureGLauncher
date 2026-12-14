package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.profiles.LauncherProfile
import io.pureg.launcher.feature.profiles.ProfileKind
import io.pureg.launcher.feature.profiles.ProfilePinPolicy
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Perfis & Controlo Parental temático (Stitch `perfis_controlo_parental_*`):
 * Principal + restritos, PIN de 4 dígitos PBKDF2+salt com lockout, apps bloqueadas.
 */
@Composable
fun ProfilesParentalDialog(
    profiles: List<LauncherProfile>,
    activeProfileId: String,
    hasPin: Boolean,
    currentPinHashEncoded: String?,
    failedAttempts: Int,
    lockedUntilMillis: Long,
    apps: List<InstalledApp>,
    onSaveProfiles: (profiles: List<LauncherProfile>, activeProfileId: String) -> Unit,
    onSetPin: (encoded: String?, failedAttempts: Int, lockedUntilMillis: Long) -> Unit,
    onVerifyPin: (pin: String) -> Boolean,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val guestLabel = stringResource(R.string.profiles_guest)
    var working by remember(profiles, activeProfileId) { mutableStateOf(profiles) }
    var workingActive by remember(activeProfileId) { mutableStateOf(activeProfileId) }
    var pinMode by remember { mutableStateOf<PinMode?>(null) }
    // Perfil destino aguardando desbloqueio por PIN (voltar para o Administrador).
    var pendingSwitchProfileId by remember { mutableStateOf<String?>(null) }
    var configuringId by remember { mutableStateOf<String?>(null) }
    var pinMessage by remember { mutableStateOf<String?>(null) }
    var localFailed by remember(failedAttempts) { mutableStateOf(failedAttempts) }
    var localLockedUntil by remember(lockedUntilMillis) { mutableStateOf(lockedUntilMillis) }
    // PBKDF2 (60k iterações) nunca deve bloquear a thread de UI: hash/verify correm em
    // Dispatchers.Default. O guard evita submissões duplicadas enquanto uma está em curso.
    val pinScope = rememberCoroutineScope()
    var pinBusy by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    fun persist(next: List<LauncherProfile>, nextActive: String) {
        working = next
        workingActive = nextActive
        onSaveProfiles(next, nextActive)
    }

    BackHandler {
        when {
            pinMode != null -> {
                pinMode = null
                pendingSwitchProfileId = null
            }
            configuringId != null -> configuringId = null
            else -> close()
        }
    }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false),
    ) {
        Box(modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp)) {
            PureGGlassDialogSurface(
                shape = RoundedCornerShape(scheme.cardRadius),
                cornerRadius = scheme.cardRadius,
                fallbackContainerColor = scheme.sheetSurface,
                modifier = Modifier.widthIn(min = 580.dp, max = 900.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Cabeçalho com saída sempre visível e focável (TV: nunca prender o foco
                    // sem uma forma óbvia de sair). O chip "Fechar" vem antes da lista, por
                    // isso o foco inicial (firstFocus) aterra aqui e o D-pad o encontra sempre.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.profiles_title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                            modifier = Modifier.weight(1f),
                        )
                        ProfileActionChip(
                            label = stringResource(R.string.app_menu_close),
                            onClick = { close() },
                            modifier = Modifier.focusRequester(firstFocus),
                        )
                    }

                    if (pinMode != null) {
                        PinKeypadDialogContent(
                            mode = pinMode!!,
                            hasPin = hasPin,
                            locked = localLockedUntil > System.currentTimeMillis(),
                            message = pinMessage,
                            onCancel = { pinMode = null; pinMessage = null },
                            onCloseAll = { close() },
                            onComplete = { pin ->
                                if (pinBusy) return@PinKeypadDialogContent
                                pinBusy = true
                                pinScope.launch {
                                    try {
                                        when (pinMode) {
                                            PinMode.SET_NEW, PinMode.CHANGE_NEW -> {
                                                val stored = withContext(Dispatchers.Default) {
                                                    ProfilePinPolicy.hashPin(pin)
                                                }
                                                onSetPin(stored.encode(), 0, 0L)
                                                localFailed = 0; localLockedUntil = 0L
                                                pinMode = null; pinMessage = null
                                            }
                                            PinMode.CHANGE_CURRENT, PinMode.DISABLE_CURRENT, PinMode.UNLOCK -> {
                                                val now = System.currentTimeMillis()
                                                val state = ProfilePinPolicy.AttemptState(localFailed, localLockedUntil).normalized(now)
                                                if (state.isLocked(now)) {
                                                    pinMessage = "LOCKED"
                                                } else {
                                                    val verified = withContext(Dispatchers.Default) {
                                                        runCatching { onVerifyPin(pin) }.getOrDefault(false)
                                                    }
                                                    if (verified) {
                                                        localFailed = 0; localLockedUntil = 0L
                                                        when (pinMode) {
                                                            PinMode.DISABLE_CURRENT -> {
                                                                onSetPin(null, 0, 0L)
                                                                pinMode = null
                                                            }
                                                            PinMode.UNLOCK -> {
                                                                // Desbloqueio para voltar ao Administrador:
                                                                // só agora se troca de perfil ativo.
                                                                val targetId = pendingSwitchProfileId
                                                                pendingSwitchProfileId = null
                                                                pinMode = null
                                                                if (targetId != null) {
                                                                    persist(working, targetId)
                                                                }
                                                            }
                                                            else -> {
                                                                onSetPin(currentPinHashEncoded, 0, 0L)
                                                                if (pinMode == PinMode.CHANGE_CURRENT) pinMode = PinMode.CHANGE_NEW else pinMode = null
                                                            }
                                                        }
                                                        pinMessage = null
                                                    } else {
                                                        val next = state.onFailure(now)
                                                        localFailed = next.failedCount
                                                        localLockedUntil = next.lockedUntilMillis
                                                        onSetPin(currentPinHashEncoded, next.failedCount, next.lockedUntilMillis)
                                                        pinMessage = if (next.isLocked(now)) "LOCKED" else "WRONG"
                                                    }
                                                }
                                            }
                                            null -> Unit
                                        }
                                    } finally {
                                        pinBusy = false
                                    }
                                }
                            },
                        )
                    } else {
                        working.forEach { profile ->
                            val isActive = profile.id == workingActive
                            // Perfil atualmente ativo (fonte do gate); derivado do working local.
                            val activeProfile = working.firstOrNull { it.id == workingActive }
                            ProfileRow(
                                profile = profile,
                                isActive = isActive,
                                configuring = configuringId == profile.id,
                                onSwitch = {
                                    val needsUnlock = activeProfile != null &&
                                        ProfilePinPolicy.requiresPinUnlock(
                                            activeProfile = activeProfile,
                                            hasPin = hasPin,
                                            targetIsRestricted = profile.isRestricted,
                                            enteringSettings = false,
                                        )
                                    if (needsUnlock) {
                                        pendingSwitchProfileId = profile.id
                                        pinMode = PinMode.UNLOCK
                                    } else {
                                        persist(working, profile.id)
                                    }
                                },
                                onConfigure = { configuringId = if (configuringId == profile.id) null else profile.id },
                                onRemove = {
                                    if (profile.kind != ProfileKind.ADMIN) {
                                        val next = working.filterNot { it.id == profile.id }
                                        val nextActive = if (workingActive == profile.id) "admin" else workingActive
                                        if (configuringId == profile.id) configuringId = null
                                        persist(next, nextActive)
                                    }
                                },
                                apps = apps,
                                onToggleBlocked = { pkg, blocked ->
                                    val next = working.map { p ->
                                        if (p.id == profile.id) {
                                            p.copy(blockedPackages = if (blocked) p.blockedPackages + pkg else p.blockedPackages - pkg)
                                        } else p
                                    }
                                    persist(next, workingActive)
                                },
                                first = false,
                                firstFocusRequester = firstFocus,
                            )
                        }

                        ProfileActionChip(
                            label = stringResource(R.string.profiles_new),
                            onClick = {
                                val id = "p" + UUID.randomUUID().toString().take(8)
                                val profile = LauncherProfile(
                                    id = id,
                                    name = guestLabel,
                                    kind = ProfileKind.GUEST,
                                )
                                persist(working + profile, workingActive)
                                configuringId = id
                            },
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileActionChip(
                                label = if (hasPin) stringResource(R.string.profiles_pin_change) else stringResource(R.string.profiles_pin_set),
                                onClick = { pinMode = if (hasPin) PinMode.CHANGE_CURRENT else PinMode.SET_NEW },
                            )
                            if (hasPin) {
                                ProfileActionChip(
                                    label = stringResource(R.string.profiles_pin_disable),
                                    onClick = { pinMode = PinMode.DISABLE_CURRENT },
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.profiles_pin_required),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
                            color = scheme.onSurfaceVariant,
                        )
                        if (hasPin) {
                            Text(
                                text = stringResource(R.string.profiles_pin_forgotten_note),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
                                color = scheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Visible,
                            )
                        }
                        if (localLockedUntil > System.currentTimeMillis()) {
                            Text(
                                text = stringResource(R.string.profiles_pin_locked),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
                                color = scheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal enum class PinMode { SET_NEW, CHANGE_NEW, CHANGE_CURRENT, DISABLE_CURRENT, UNLOCK }

@Composable
private fun ProfileActionChip(
    label: String,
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont, fontSize = 13.sp),
            color = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun ProfileRow(
    profile: LauncherProfile,
    isActive: Boolean,
    configuring: Boolean,
    onSwitch: () -> Unit,
    onConfigure: () -> Unit,
    onRemove: () -> Unit,
    apps: List<InstalledApp>,
    onToggleBlocked: (String, Boolean) -> Unit,
    first: Boolean,
    firstFocusRequester: FocusRequester,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(14.dp)
    val kindLabel = when (profile.kind) {
        ProfileKind.ADMIN -> stringResource(R.string.profiles_admin)
        ProfileKind.CHILD -> stringResource(R.string.profiles_child)
        ProfileKind.GUEST -> stringResource(R.string.profiles_guest)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isActive) scheme.itemSelectedBg else scheme.cardSurface, shape)
            .border(
                BorderStroke(if (isActive) scheme.selectedBorderWidth else 1.dp, if (isActive) scheme.itemSelectedBorder else scheme.sheetBorder),
                shape,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    ),
                    color = if (isActive) scheme.itemSelectedText else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                Text(
                    text = kindLabel + if (isActive) " · " + stringResource(R.string.profiles_active) else "",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
            }
            if (!isActive) {
                ProfileActionChip(label = stringResource(R.string.profiles_switch), onClick = onSwitch)
            }
            ProfileActionChip(label = stringResource(R.string.profiles_configure), onClick = onConfigure)
            if (profile.kind != ProfileKind.ADMIN) {
                ProfileActionChip(label = stringResource(R.string.profiles_remove), onClick = onRemove)
            }
        }
        if (configuring && profile.isRestricted) {
            Text(
                text = stringResource(R.string.profiles_blocked_apps),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurface,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Lista preguiçosa com altura FINITA: TODAS as apps instaladas são
                // bloqueáveis (sem teto silencioso) sem compor centenas de linhas nem
                // penalizar a RAM em boxes ≤2 GB. Altura fixa é obrigatória porque esta
                // lista vive dentro do verticalScroll do diálogo (constraints infinitas
                // de altura fariam o LazyColumn rebentar — crash detetado pelo androidTest).
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        val blocked = app.packageName in profile.blockedPackages
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                onClick = { onToggleBlocked(app.packageName, !blocked) },
                                modifier = Modifier.semantics(mergeDescendants = true) {
                                    role = Role.Switch
                                    toggleableState = ToggleableState(blocked)
                                },
                                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                    contentColor = scheme.onSurface,
                                    focusedContainerColor = scheme.itemFocusedBg,
                                    focusedContentColor = scheme.itemFocusedText,
                                ),
                            ) {
                                Switch(checked = blocked, onCheckedChange = null)
                            }
                        }
                    }
                }
            }
            if (first) {
                Box(modifier = Modifier.focusRequester(firstFocusRequester))
            }
        }
    }
}

@Composable
internal fun PinKeypadDialogContent(
    mode: PinMode,
    hasPin: Boolean,
    locked: Boolean,
    message: String?,
    onCancel: () -> Unit,
    onComplete: (String) -> Unit,
    onCloseAll: (() -> Unit)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var pin by remember(mode) { mutableStateOf("") }
    val firstKey = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstKey.requestFocus() } }

    val title = when (mode) {
        PinMode.SET_NEW, PinMode.CHANGE_NEW -> stringResource(R.string.profiles_pin_new)
        PinMode.CHANGE_CURRENT, PinMode.DISABLE_CURRENT -> stringResource(R.string.profiles_pin_current)
        PinMode.UNLOCK -> stringResource(R.string.profiles_pin_enter)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.focusGroup()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = scheme.headlineFont,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            ),
            color = scheme.onSurface,
        )
        Text(
            text = when {
                locked || message == "LOCKED" -> stringResource(R.string.profiles_pin_locked)
                message == "WRONG" -> stringResource(R.string.profiles_pin_wrong)
                else -> "••••".take(pin.length) + "····".drop(pin.length)
            },
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = scheme.bodyFont, fontSize = 22.sp),
            color = if (message != null) scheme.error else scheme.onSurfaceVariant,
        )
        val keyRows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("0"),
        )
        keyRows.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { colIndex, key ->
                    PinKeyButton(
                        label = key,
                        isFirst = rowIndex == 0 && colIndex == 0,
                        enabled = !locked,
                        firstFocusRequester = firstKey,
                        onClick = {
                            if (!locked && pin.length < 4) {
                                pin += key
                                if (pin.length == 4) onComplete(pin)
                            }
                        },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Apagar o último dígito; só volta à lista quando o PIN está vazio.
            ProfileActionChip(
                label = stringResource(R.string.search_backspace),
                onClick = {
                    if (pin.isNotEmpty()) {
                        pin = pin.dropLast(1)
                    } else {
                        onCancel()
                    }
                },
            )
            // Saída explícita do ecrã de PIN: fecha o diálogo inteiro (e não só o modo PIN),
            // para nunca prender o utilizador no keypad. Sem onCloseAll, volta à lista.
            ProfileActionChip(
                label = stringResource(R.string.app_menu_close),
                onClick = { if (onCloseAll != null) onCloseAll() else onCancel() },
            )
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    isFirst: Boolean,
    firstFocusRequester: FocusRequester,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember(label) { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .semantics { testTag = "pin_key_$label" }
            .widthPinKey()
            .height(56.dp)
            .then(if (isFirst) Modifier.focusRequester(firstKeyShim(firstFocusRequester)) else Modifier)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
            disabledContainerColor = scheme.itemNormalBg.copy(alpha = 0.45f),
            disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.55f),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isFocused) scheme.itemFocusedBg else androidx.compose.ui.graphics.Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                ),
                color = if (isFocused) scheme.itemFocusedText else scheme.onSurface,
            )
        }
    }
}

private fun Modifier.widthPinKey(): Modifier = this.then(Modifier.widthIn(min = 72.dp, max = 72.dp))

private fun firstKeyShim(requester: FocusRequester): FocusRequester = requester
