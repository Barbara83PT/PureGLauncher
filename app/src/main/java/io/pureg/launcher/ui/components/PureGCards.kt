package io.pureg.launcher.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalNothingPalette
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.theme.chipShapeForTheme
import io.pureg.launcher.ui.theme.iconBadgeShapeForTheme

/**
 * Cartão modular informativo ou reservado para etapas seguintes, mantendo estilo uniforme em toda a UI.
 */
@Composable
fun PureGSectionCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    accentColor: Color = PureGColors.Primary,
    descriptionMaxLines: Int = 3,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PureGLeadingIconBadge(
                iconRes = iconRes,
                iconVector = iconVector,
                tint = accentColor,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureGColors.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (badgeText != null) {
                        PureGStatusPill(
                            text = badgeText,
                            containerColor = accentColor.copy(alpha = 0.18f),
                            contentColor = accentColor,
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureGColors.OnSurfaceMuted,
                    maxLines = descriptionMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(
                shape = MaterialTheme.shapes.medium,
            ),
            colors = TvFocusDefaults.cardColors(),
            border = TvFocusDefaults.cardBorder(),
            scale = TvFocusDefaults.cardScale(),
            glow = TvFocusDefaults.cardGlow(),
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = SurfaceDefaults.colors(
                containerColor = PureGColors.Surface,
                contentColor = PureGColors.OnSurface,
            ),
            border = Border(
                border = BorderStroke(1.dp, PureGColors.BorderSubtle),
                shape = MaterialTheme.shapes.medium,
            ),
        ) {
            content()
        }
    }
}

/**
 * Linha de ação clicável por D-Pad para atalhos e definições.
 */
@Composable
fun PureGActionRowCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    trailingText: String? = null,
    accentColor: Color = PureGColors.Primary,
    titleMaxLines: Int = 2,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val glassPalette = LocalGlassPalette.current
    val titleColor = when {
        isFocused && isNothing -> PureGTokens.FocusContent
        isFocused && isGlass -> glassPalette.focusText
        else -> PureGColors.OnSurface
    }
    val subColor = when {
        isFocused && isNothing -> LocalNothingPalette.current.focusSubtext
        isFocused && isGlass -> glassPalette.focusSubtext
        else -> PureGColors.OnSurfaceMuted
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(
            shape = MaterialTheme.shapes.medium,
        ),
        colors = TvFocusDefaults.cardColors(),
        border = TvFocusDefaults.cardBorder(),
        scale = TvFocusDefaults.cardScale(),
        glow = TvFocusDefaults.cardGlow(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFocused && isGlass && glassPalette.usePrismaGradientFocus) {
                        Modifier.background(PureGTokens.FocusChipBackgroundBrush)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PureGLeadingIconBadge(
                iconRes = iconRes,
                iconVector = iconVector,
                tint = accentColor,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailingText != null) {
                PureGStatusPill(
                    text = trailingText,
                    containerColor = PureGColors.SurfaceElevated,
                    contentColor = PureGColors.Primary,
                )
            }
        }
    }
}

/**
 * Linha com interruptor (toggle) otimizada para seleção direta com D-Pad.
 */
@Composable
fun PureGToggleRowCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val glassPalette = LocalGlassPalette.current
    val titleColor = when {
        isFocused && isNothing -> PureGTokens.FocusContent
        isFocused && isGlass -> glassPalette.focusText
        else -> PureGColors.OnSurface
    }
    val subColor = when {
        isFocused && isNothing -> LocalNothingPalette.current.focusSubtext
        isFocused && isGlass -> glassPalette.focusSubtext
        else -> PureGColors.OnSurfaceMuted
    }

    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier
            .fillMaxWidth()
            // Auditoria M2: expõe o estado real do interruptor ao TalkBack e ao uiautomator
            // (nó merged com Role.Switch e toggleableState, sem alterar o comportamento do D-Pad).
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(
            shape = MaterialTheme.shapes.medium,
        ),
        colors = TvFocusDefaults.cardColors(),
        border = TvFocusDefaults.cardBorder(),
        scale = TvFocusDefaults.cardScale(),
        glow = TvFocusDefaults.cardGlow(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PureGLeadingIconBadge(
                iconRes = iconRes,
                iconVector = iconVector,
                tint = if (checked) PureGColors.Secondary else PureGColors.Primary,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            PureGStatusPill(
                text = if (checked) {
                    stringResource(R.string.common_enabled)
                } else {
                    stringResource(R.string.common_disabled)
                },
                containerColor = if (checked) {
                    PureGColors.SecondaryContainer
                } else {
                    PureGColors.SurfaceElevated
                },
                contentColor = if (checked) PureGColors.Secondary else PureGColors.OnSurfaceMuted,
            )
            PureGSwitch(
                checked = checked,
                onCheckedChange = null,
                isParentFocused = isFocused,
            )
        }
    }
}

/**
 * Interruptor reutilizável com gradiente oficial PureG (5 cores) quando ligado
 * e alto contraste no estado desligado (tanto em Modo Dia como em Modo Noite).
 */
@Composable
fun PureGSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isParentFocused: Boolean = false,
    onCheckedChange: ((Boolean) -> Unit)? = null,
) {
    val alpha = if (enabled) 1f else 0.50f
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val nothingPalette = LocalNothingPalette.current
    val trackShape = if (isNothing) androidx.compose.foundation.shape.RoundedCornerShape(8.dp) else CircleShape
    val thumbShape = if (isNothing) androidx.compose.foundation.shape.RoundedCornerShape(5.dp) else CircleShape

    val trackModifier = if (checked) {
        if (isNothing && isParentFocused) {
            Modifier
                .background(nothingPalette.switchFocusedOnTrack, trackShape)
                .border(1.dp, nothingPalette.switchFocusedOnTrack, trackShape)
        } else {
            Modifier
                .background(PureGTokens.SwitchOnTrackBrush, trackShape)
                .border(1.dp, PureGTokens.SwitchOnBorder, trackShape)
        }
    } else {
        Modifier
            .background(PureGTokens.SwitchOffTrack, trackShape)
            .border(1.5.dp, PureGTokens.SwitchOffBorder, trackShape)
    }

    val thumbColor = when {
        checked && isNothing && isParentFocused -> nothingPalette.switchFocusedOnThumb
        checked -> PureGTokens.SwitchOnThumb
        else -> PureGTokens.SwitchOffThumb
    }

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 28.dp)
            // Auditoria M2: quando o switch é o próprio elemento interativo (standalone),
            // expõe Role.Switch + estado; dentro dos cards a semântica vive no card
            // (nó merged) para não duplicar o estado no TalkBack/uiautomator.
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .clickable(
                            enabled = enabled,
                            role = Role.Switch,
                            onClick = { onCheckedChange(!checked) },
                        )
                        .semantics {
                            role = Role.Switch
                            toggleableState = ToggleableState(checked)
                        }
                } else {
                    Modifier
                },
            )
            .then(trackModifier)
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(
                    color = thumbColor.copy(alpha = alpha),
                    shape = thumbShape,
                ),
        )
    }
}

/**
 * Chip selecionável com gradiente oficial PureG no estado selecionado/focado.
 */
@Composable
fun PureGFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillContainer: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scheme = LocalPureGVisualScheme.current
    val chipShape = chipShapeForTheme(PureGTokens.activeTheme)
    val selectedBg = scheme.itemSelectedBg
    val selectedTextColor = scheme.itemSelectedText
    val unselectedContainer = scheme.cardSurface

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier
            .pointerInput(onClick) {
                detectTapGestures { onClick() }
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = androidx.tv.material3.SelectableSurfaceDefaults.shape(
            shape = chipShape,
        ),
        colors = androidx.tv.material3.SelectableSurfaceDefaults.colors(
            containerColor = unselectedContainer,
            contentColor = scheme.onSurfaceVariant,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
            selectedContainerColor = selectedBg,
            selectedContentColor = selectedTextColor,
            focusedSelectedContainerColor = scheme.itemFocusedBg,
            focusedSelectedContentColor = scheme.itemFocusedText,
            pressedSelectedContainerColor = scheme.itemFocusedBg,
            pressedSelectedContentColor = scheme.itemFocusedText,
        ),
        border = androidx.tv.material3.SelectableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(
                border = BorderStroke(1.dp, scheme.itemNormalBorder),
                shape = chipShape,
            ),
            focusedBorder = androidx.tv.material3.Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = chipShape,
            ),
            selectedBorder = androidx.tv.material3.Border(
                border = BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder),
                shape = chipShape,
            ),
            focusedSelectedBorder = androidx.tv.material3.Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = chipShape,
            ),
        ),
        scale = androidx.tv.material3.SelectableSurfaceDefaults.scale(
            focusedScale = scheme.focusScale,
            selectedScale = 1.0f,
            focusedSelectedScale = scheme.focusScale,
        ),
    ) {
        Box(
            modifier = Modifier
                .then(if (fillContainer) Modifier.fillMaxSize() else Modifier)
                .padding(horizontal = if (fillContainer) 10.dp else 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 18.sp),
                color = when {
                    isFocused -> scheme.itemFocusedText
                    selected -> selectedTextColor
                    else -> scheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Visible,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
fun PureGStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    borderColor: Color? = null,
) {
    val pillShape = if (PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS) {
        androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
    } else {
        PureGPillShape
    }
    Surface(
        modifier = modifier,
        shape = pillShape,
        colors = SurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        border = if (borderColor != null) {
            Border(BorderStroke(1.dp, borderColor), shape = pillShape)
        } else {
            Border.None
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun PureGLeadingIconBadge(
    @DrawableRes iconRes: Int?,
    iconVector: ImageVector?,
    tint: Color,
) {
    if (iconRes == null && iconVector == null) return

    val badgeShape = iconBadgeShapeForTheme(PureGTokens.activeTheme)
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(PureGTokens.IconBadgeContainer, badgeShape)
            .border(1.dp, PureGTokens.IconBadgeBorder, badgeShape),
        contentAlignment = Alignment.Center,
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = PureGTokens.IconBadgeTint,
                modifier = Modifier.size(21.dp),
            )
        } else if (iconVector != null) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = PureGTokens.IconBadgeTint,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

/**
 * Estado de carga com indicador circular desenhado em `Canvas` dentro de contentor elevado.
 * No Modo Ultra-Leve oculta o indicador animado para evitar animações contínuas.
 */
@Composable
fun PureGLoadingRow(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    accentColor: Color = PureGColors.Primary,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = SurfaceDefaults.colors(
            containerColor = PureGColors.Surface,
            contentColor = PureGColors.OnSurface,
        ),
        border = Border(
            border = BorderStroke(1.dp, PureGColors.BorderSubtle),
            shape = MaterialTheme.shapes.large,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (!ultraLight) {
                PureGContainedCanvasLoadingIndicator(
                    indicatorColor = accentColor,
                    containerColor = PureGColors.SurfaceElevated,
                    modifier = Modifier.size(46.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PureGColors.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureGColors.OnSurfaceMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PureGContainedCanvasLoadingIndicator(
    indicatorColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "PureGLoadingIndicator")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
        ),
        label = "PureGLoadingRotation",
    )
    val sweepAngle by transition.animateFloat(
        initialValue = 45f,
        targetValue = 225f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "PureGLoadingSweep",
    )

    Canvas(modifier = modifier) {
        drawCircle(color = containerColor)
        val strokeWidth = 3.2.dp.toPx()
        val inset = size.minDimension * 0.23f
        val arcSide = (size.minDimension - inset * 2f).coerceAtLeast(1f)
        val topLeft = Offset((size.width - arcSide) * 0.5f, (size.height - arcSide) * 0.5f)
        val arcSize = Size(arcSide, arcSide)
        drawArc(
            color = indicatorColor.copy(alpha = 0.2f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth),
        )
        drawArc(
            color = indicatorColor,
            startAngle = rotation,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

/**
 * Campo de texto otimizado para comando TV (D-Pad):
 * permite navegar com as setas sem prender no cursor quando fora do modo de edição;
 * premir OK entra em edição e abre o teclado virtual; Concluir ou Voltar regressa ao foco normal.
 */
@Composable
fun PureGTvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    isSecret: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    onImeDone: (() -> Unit)? = null,
) {
    var wrapperFocused by remember { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var consumeNextBackUp by remember { mutableStateOf(false) }
    var consumeNextEnterUp by remember { mutableStateOf(false) }
    val wrapperFocusRequester = remember { FocusRequester() }
    val inputFocusRequester = remember { FocusRequester() }
    val confirmGuard = remember { DpadConfirmKeyGuard() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isEditing) {
        if (isEditing) {
            runCatching { inputFocusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            keyboardController?.hide()
        }
    }

    val exitEditing: () -> Unit = {
        isEditing = false
        keyboardController?.hide()
        runCatching { wrapperFocusRequester.requestFocus() }
    }

    val isHighlighted = wrapperFocused || inputFocused || isEditing

    Surface(
        onClick = { isEditing = true },
        modifier = modifier
            .focusRequester(wrapperFocusRequester)
            .onFocusChanged { wrapperFocused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (!isEditing && confirmGuard.onPreviewKeyEvent(event)) {
                    return@onPreviewKeyEvent true
                }
                false
            },
        shape = ClickableSurfaceDefaults.shape(shape = MaterialTheme.shapes.small),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGTokens.SurfacePanel,
            contentColor = PureGTokens.OnSurface,
            focusedContainerColor = PureGTokens.SurfaceCardFocused,
            focusedContentColor = PureGTokens.OnSurface,
            pressedContainerColor = PureGTokens.PrimaryContainer,
            pressedContentColor = PureGTokens.OnSurface,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isHighlighted || isError) 2.dp else 1.dp,
                    color = when {
                        isError -> PureGColors.Error
                        isHighlighted -> PureGColors.Primary
                        else -> PureGColors.BorderSubtle
                    },
                ),
                shape = MaterialTheme.shapes.small,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, if (isError) PureGColors.Error else PureGColors.BorderFocused),
                shape = MaterialTheme.shapes.small,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.0f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = PureGColors.OnSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                enabled = isEditing,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = PureGColors.OnBackground,
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        exitEditing()
                        onImeDone?.invoke()
                    },
                ),
                visualTransformation = if (isSecret) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                cursorBrush = SolidColor(PureGColors.Primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(inputFocusRequester)
                    .focusProperties { canFocus = isEditing }
                    .onFocusChanged { focusState ->
                        inputFocused = focusState.isFocused
                        if (!focusState.isFocused && isEditing) {
                            isEditing = false
                            keyboardController?.hide()
                        }
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        if (consumeNextBackUp && keyEvent.type == KeyEventType.KeyUp &&
                            (keyEvent.key == Key.Back || keyEvent.key == Key.Escape)
                        ) {
                            consumeNextBackUp = false
                            exitEditing()
                            return@onPreviewKeyEvent true
                        }
                        if (consumeNextEnterUp && keyEvent.type == KeyEventType.KeyUp &&
                            (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                        ) {
                            consumeNextEnterUp = false
                            exitEditing()
                            onImeDone?.invoke()
                            return@onPreviewKeyEvent true
                        }
                        if (!isEditing) return@onPreviewKeyEvent false

                        when {
                            (keyEvent.key == Key.Back || keyEvent.key == Key.Escape) &&
                                keyEvent.type == KeyEventType.KeyDown -> {
                                consumeNextBackUp = true
                                true
                            }

                            (keyEvent.key == Key.Back || keyEvent.key == Key.Escape) &&
                                keyEvent.type == KeyEventType.KeyUp -> {
                                exitEditing()
                                true
                            }

                            keyEvent.type == KeyEventType.KeyDown &&
                                (keyEvent.key == Key.DirectionUp || keyEvent.key == Key.DirectionDown) -> {
                                exitEditing()
                                false
                            }

                            keyEvent.type == KeyEventType.KeyDown &&
                                (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) &&
                                keyEvent.nativeKeyEvent.repeatCount == 0 -> {
                                consumeNextEnterUp = true
                                true
                            }

                            else -> false
                        }
                    },
            )
        }
    }
}
