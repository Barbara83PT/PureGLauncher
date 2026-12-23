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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGPillShape
import androidx.compose.ui.draw.clip
import io.pureg.launcher.ui.theme.TvFocusDefaults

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
    accentColor: Color = LocalPureGVisualScheme.current.primary,
    descriptionMaxLines: Int = 3,
    onClick: (() -> Unit)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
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
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (badgeText != null) {
                        PureGStatusPill(
                            text = badgeText,
                            containerColor = accentColor.copy(alpha = 0.18f),
                            contentColor = if (scheme.profile.isNothing) scheme.onSurface else accentColor,
                            modifier = Modifier.widthIn(max = 160.dp),
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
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
            shape = ClickableSurfaceDefaults.shape(shape = cardShape),
            colors = TvFocusDefaults.cardColors(),
            border = TvFocusDefaults.cardBorder(shape = cardShape),
            scale = TvFocusDefaults.cardScale(isListRow = true),
            glow = TvFocusDefaults.cardGlow(),
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = cardShape,
            colors = SurfaceDefaults.colors(
                containerColor = scheme.cardSurface,
                contentColor = scheme.onSurface,
            ),
            border = Border.None,
        ) {
            content()
        }
    }
}

/**
 * Linha de ação clicável por D-Pad para atalhos e definições (Quiet Until Focused).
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
    accentColor: Color = LocalPureGVisualScheme.current.primary,
    titleMaxLines: Int = 2,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scheme = LocalPureGVisualScheme.current
    val rowRadius = if (scheme.profile.isGlass) 16.dp else scheme.chipRadius
    val cardShape = RoundedCornerShape(rowRadius)
    val titleColor = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val subColor = if (isFocused) scheme.focusSubtext else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = scheme.onSurface,
                focusedContainerColor = scheme.itemFocusedBg,
                focusedContentColor = scheme.itemFocusedText,
                pressedContainerColor = scheme.itemFocusedBg,
                pressedContentColor = scheme.itemFocusedText,
            )
        } else {
            TvFocusDefaults.cardColors(containerColor = scheme.itemNormalBg)
        },
        border = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = cardShape,
                ),
            )
        } else {
            TvFocusDefaults.cardBorder(shape = cardShape)
        },
        scale = if (scheme.profile.isMaterial) {
            val ultraLight = LocalPerformanceProfile.current.ultraLightActive
            ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale)
        } else {
            TvFocusDefaults.cardScale(isListRow = true)
        },
        glow = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.glow(
                glow = androidx.tv.material3.Glow.None,
                focusedGlow = androidx.tv.material3.Glow.None,
            )
        } else {
            TvFocusDefaults.cardGlow()
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PureGLeadingIconBadge(
                iconRes = iconRes,
                iconVector = iconVector,
                tint = if (scheme.profile.isNothing) scheme.onSurfaceVariant else accentColor,
                isFocused = isFocused,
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
                    containerColor = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
                    contentColor = when {
                        isFocused -> scheme.itemFocusedText
                        scheme.profile.isNothing -> scheme.onSurface
                        else -> scheme.primary
                    },
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
        }
    }
}

/**
 * Linha com interruptor (toggle) otimizada para seleção direta com D-Pad (sem pílula duplicada).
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
    val scheme = LocalPureGVisualScheme.current
    val rowRadius = if (scheme.profile.isGlass) 16.dp else scheme.chipRadius
    val cardShape = RoundedCornerShape(rowRadius)
    val titleColor = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val subColor = if (isFocused) scheme.focusSubtext else scheme.onSurfaceVariant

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
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = scheme.onSurface,
                focusedContainerColor = scheme.itemFocusedBg,
                focusedContentColor = scheme.itemFocusedText,
                pressedContainerColor = scheme.itemFocusedBg,
                pressedContentColor = scheme.itemFocusedText,
            )
        } else {
            TvFocusDefaults.cardColors(containerColor = scheme.itemNormalBg)
        },
        border = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = cardShape,
                ),
            )
        } else {
            TvFocusDefaults.cardBorder(shape = cardShape)
        },
        scale = if (scheme.profile.isMaterial) {
            val ultraLight = LocalPerformanceProfile.current.ultraLightActive
            ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale)
        } else {
            TvFocusDefaults.cardScale(isListRow = true)
        },
        glow = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.glow(
                glow = androidx.tv.material3.Glow.None,
                focusedGlow = androidx.tv.material3.Glow.None,
            )
        } else {
            TvFocusDefaults.cardGlow()
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PureGLeadingIconBadge(
                iconRes = iconRes,
                iconVector = iconVector,
                tint = if (scheme.profile.isNothing) scheme.onSurfaceVariant else if (checked) scheme.success else scheme.primary,
                isFocused = isFocused,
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
            PureGSwitch(
                checked = checked,
                onCheckedChange = null,
                isParentFocused = isFocused,
            )
        }
    }
}

/**
 * Interruptor reutilizável baseado em [LocalPureGVisualScheme], com alto contraste Dia/Noite.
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
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val trackShape = if (isNothing) RoundedCornerShape(scheme.chipRadius) else CircleShape
    val thumbShape = if (isNothing) RoundedCornerShape(5.dp) else CircleShape

    val isSolidFocusCollision = isParentFocused && !scheme.profile.isGlass
    val trackModifier = when {
        isSolidFocusCollision && checked -> Modifier
            .background(scheme.itemFocusedText.copy(alpha = 0.28f), trackShape)
            .border(1.5.dp, scheme.itemFocusedText.copy(alpha = 0.90f), trackShape)
        isSolidFocusCollision -> Modifier
            .background(scheme.itemFocusedText.copy(alpha = 0.12f), trackShape)
            .border(1.5.dp, scheme.itemFocusedText.copy(alpha = 0.65f), trackShape)
        checked -> Modifier
            .background(scheme.switchOnTrackBrush, trackShape)
            .border(1.dp, scheme.switchOnBorder, trackShape)
        else -> Modifier
            .background(scheme.switchOffTrack, trackShape)
            .border(1.5.dp, scheme.switchOffBorder, trackShape)
    }

    val thumbColor = when {
        isSolidFocusCollision -> scheme.itemFocusedText
        checked -> scheme.switchOnThumb
        else -> scheme.switchOffThumb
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
 * Chip selecionável baseado em [LocalPureGVisualScheme] (*Quiet Until Focused*).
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
    val chipShape = if (scheme.chipRadius >= 900.dp) PureGPillShape else RoundedCornerShape(scheme.chipRadius)
    val selectedBg = if (scheme.profile.isMaterial) scheme.surfaceContainerHigh else scheme.itemSelectedBg
    val selectedTextColor = if (scheme.profile.isMaterial) scheme.primary else scheme.itemSelectedText
    val unselectedContainer = if (scheme.profile.isMaterial) Color.Transparent else scheme.itemNormalBg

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
        border = if (scheme.profile.isMaterial) {
            androidx.tv.material3.SelectableSurfaceDefaults.border(
                border = Border.None,
                selectedBorder = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = chipShape,
                ),
                focusedSelectedBorder = Border(
                    border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = chipShape,
                ),
            )
        } else {
            TvFocusDefaults.chipBorder(shape = chipShape)
        },
        scale = if (scheme.profile.isMaterial) {
            val ultraLight = LocalPerformanceProfile.current.ultraLightActive
            val chipFocusScale = if (ultraLight) 1.0f else scheme.focusScale
            androidx.tv.material3.SelectableSurfaceDefaults.scale(
                focusedScale = chipFocusScale,
                selectedScale = 1.0f,
                focusedSelectedScale = chipFocusScale,
            )
        } else {
            TvFocusDefaults.chipScale()
        },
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
                overflow = TextOverflow.Ellipsis,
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
    val scheme = LocalPureGVisualScheme.current
    val pillShape = if (scheme.profile.isNothing) {
        RoundedCornerShape(scheme.chipRadius)
    } else if (scheme.pillRadius >= 900.dp) {
        PureGPillShape
    } else {
        RoundedCornerShape(scheme.pillRadius)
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
    isFocused: Boolean = false,
) {
    if (iconRes == null && iconVector == null) return

    val scheme = LocalPureGVisualScheme.current
    val badgeShape = RoundedCornerShape(scheme.chipRadius.coerceAtMost(14.dp))
    val containerBg = if (isFocused) {
        scheme.itemFocusedText.copy(alpha = 0.14f)
    } else {
        scheme.iconBadgeContainer
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(badgeShape)
            .background(containerBg, badgeShape),
        contentAlignment = Alignment.Center,
    ) {
        val resolvedTint = when {
            isFocused -> scheme.itemFocusedText
            tint != scheme.primary -> tint
            else -> scheme.iconBadgeTint
        }
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(21.dp),
            )
        } else if (iconVector != null) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = resolvedTint,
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
    accentColor: Color = LocalPureGVisualScheme.current.primary,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
        ),
        border = Border.None,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!ultraLight) {
                PureGContainedCanvasLoadingIndicator(
                    indicatorColor = accentColor,
                    containerColor = scheme.surfaceContainerHigh,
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
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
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
    if (LocalPerformanceProfile.current.ultraLightActive) {
        Canvas(modifier = modifier) {
            drawCircle(color = containerColor)
            val strokeWidth = 3.2.dp.toPx()
            val inset = size.minDimension * 0.23f
            val arcSide = (size.minDimension - inset * 2f).coerceAtLeast(1f)
            val topLeft = Offset((size.width - arcSide) * 0.5f, (size.height - arcSide) * 0.5f)
            val arcSize = Size(arcSide, arcSide)
            drawArc(
                color = indicatorColor.copy(alpha = 0.24f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )
            drawArc(
                color = indicatorColor,
                startAngle = -90f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        return
    }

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
    val scheme = LocalPureGVisualScheme.current
    val fieldShape = RoundedCornerShape(scheme.chipRadius.coerceAtMost(16.dp))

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
        shape = ClickableSurfaceDefaults.shape(shape = fieldShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.surfaceContainerHigh,
            focusedContentColor = scheme.onSurface,
            pressedContainerColor = scheme.primaryContainer,
            pressedContentColor = scheme.onPrimaryContainer,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isError) {
                Border(border = BorderStroke(2.dp, scheme.error), shape = fieldShape)
            } else {
                Border.None
            },
            focusedBorder = Border(
                border = BorderStroke(
                    scheme.focusBorderWidth,
                    if (isError) scheme.error else scheme.itemFocusedBorder,
                ),
                shape = fieldShape,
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
                    color = scheme.onSurfaceVariant,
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
                    color = scheme.onSurface,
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
                cursorBrush = SolidColor(scheme.primary),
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
