package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.ExpressiveAccentPalette
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.GlyphAccentPalette
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.ui.theme.PrismaAccentPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Política pura (testável em JVM) de navegação `BACK` e botão «Saltar» no Assistente Inicial.
 */
internal object OnboardingNavigationPolicy {
    const val TOTAL_STEPS: Int = 3

    sealed interface BackOutcome {
        data object DismissIntro : BackOutcome
        data class GoToStep(val previousStep: Int) : BackOutcome
        /** Passo 0: BACK sai do onboarding (equivalente a Saltar) — nunca é tecla morta. */
        data object ExitOnboarding : BackOutcome
    }

    fun resolveBackAction(
        currentStep: Int,
        isMicroIntroVisible: Boolean,
    ): BackOutcome = when {
        isMicroIntroVisible -> BackOutcome.DismissIntro
        currentStep > 0 -> BackOutcome.GoToStep(currentStep - 1)
        else -> BackOutcome.ExitOnboarding
    }

    fun shouldShowSkipButton(currentStep: Int): Boolean = currentStep >= 0
}

/**
 * Assistente de configuração inicial em **3 passos translúcidos** sobre a Home e wallpaper reais
 * (100% compatível com a Google Play Store, sem empilhar modais secundários):
 * 1. Idioma & Estilo Visual ao vivo (Material / Glass / Nothing + Dia/Noite + variantes)
 * 2. Botão Home via Acessibilidade com Divulgação Proeminente integrada no próprio passo
 * 3. Apps Favoritas rápidas num clique
 */
@Composable
fun OnboardingSetupDialog(
    selectedLanguageTag: String,
    selectedMenuThemeMode: MenuThemeMode,
    weatherState: WeatherState,
    dynamicWallpaper: DynamicWallpaperUiState,
    homeButtonConfig: HomeButtonConfig,
    onLanguageChange: (String) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onDynamicWallpaperSearchCities: (String) -> Unit = {},
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit = {},
    onDynamicWallpaperClearCitySearch: () -> Unit = {},
    onDynamicWallpaperAutoDetectLocation: () -> Unit = {},
    onWeatherCityChange: (String) -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit,
    onOpenHomeLauncherSettings: () -> Unit,
    onRefreshSystemModules: () -> Unit,
    onComplete: () -> Unit,
    installedApps: List<InstalledApp> = emptyList(),
    selectedFavoritePackages: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onAccessibilityDisclosureDeclined: () -> Unit = {},
    selectedMaterialVariant: MaterialVariant = MaterialVariant.TONAL,
    selectedLiquidGlassVariant: LiquidGlassVariant = LiquidGlassVariant.CLEAR_GLASS,
    selectedNothingVariant: NothingVariant = NothingVariant.DOT,
    onMaterialVariantChange: (MaterialVariant) -> Unit = {},
    onLiquidGlassVariantChange: (LiquidGlassVariant) -> Unit = {},
    onNothingVariantChange: (NothingVariant) -> Unit = {},
    selectedGlassDayNightMode: GlassDayNightMode = GlassDayNightMode.AUTO,
    selectedExpressiveAccentPalette: ExpressiveAccentPalette = ExpressiveAccentPalette.PUREG,
    selectedPrismaAccentPalette: PrismaAccentPalette = PrismaAccentPalette.AURORA_PG,
    selectedGlyphAccentPalette: GlyphAccentPalette = GlyphAccentPalette.CLASSICO,
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit = {},
    onExpressiveAccentPaletteChange: (ExpressiveAccentPalette) -> Unit = {},
    onPrismaAccentPaletteChange: (PrismaAccentPalette) -> Unit = {},
    onGlyphAccentPaletteChange: (GlyphAccentPalette) -> Unit = {},
) {
    val perf = LocalPerformanceProfile.current
    val scheme = LocalPureGVisualScheme.current
    var showMicroIntro by remember { mutableStateOf(true) }
    var step by remember { mutableIntStateOf(0) }
    var showAllLanguagesInline by remember { mutableStateOf(false) }

    val introFocusRequester = remember { FocusRequester() }
    val bodyFirstFocusRequester = remember { FocusRequester() }
    val footerFocusRequester = remember { FocusRequester() }
    val onboardingScrollState = rememberScrollState()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Micro-abertura leve e curta, saltável com qualquer tecla
    val logoScale = remember { Animatable(0.86f) }
    val logoAlpha = remember { Animatable(0f) }

    LaunchedEffect(showMicroIntro) {
        if (showMicroIntro) {
            runCatching { introFocusRequester.requestFocus() }
            val holdMs = if (perf.isSystemLowRamDevice) 450L else 1050L
            logoAlpha.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
            logoScale.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
            delay(holdMs)
            showMicroIntro = false
        } else {
            delay(50)
            runCatching { bodyFirstFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(step, showMicroIntro) {
        if (!showMicroIntro) {
            onboardingScrollState.scrollTo(0)
            runCatching { bodyFirstFocusRequester.requestFocus() }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshSystemModules()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = {
            when (val outcome = OnboardingNavigationPolicy.resolveBackAction(step, showMicroIntro)) {
                OnboardingNavigationPolicy.BackOutcome.DismissIntro -> showMicroIntro = false
                is OnboardingNavigationPolicy.BackOutcome.GoToStep -> step = outcome.previousStep
                OnboardingNavigationPolicy.BackOutcome.ExitOnboarding -> onComplete()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            // Véu mínimo para manter Home + wallpaper totalmente visíveis ao lado (incl. Modo Dia)
            window?.setDimAmount(0.16f)
        }

        BackHandler(enabled = true) {
            when (val outcome = OnboardingNavigationPolicy.resolveBackAction(step, showMicroIntro)) {
                OnboardingNavigationPolicy.BackOutcome.DismissIntro -> showMicroIntro = false
                is OnboardingNavigationPolicy.BackOutcome.GoToStep -> step = outcome.previousStep
                OnboardingNavigationPolicy.BackOutcome.ExitOnboarding -> onComplete()
            }
        }

        if (showMicroIntro) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surfaceDim.copy(alpha = 0.86f))
                    .focusRequester(introFocusRequester)
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            showMicroIntro = false
                            true
                        } else {
                            false
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .alpha(logoAlpha.value)
                        .scale(logoScale.value),
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_pureg_pg_symbol),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.size(72.dp),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = scheme.displayFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = scheme.onSurface,
                    )
                }
            }
            return@Dialog
        }

        val normalizedLang = LocaleHelper.normalizeSupportedLanguageTag(selectedLanguageTag)
        val systemLangLabel = stringResource(R.string.settings_language_system)
        val automaticLabel = stringResource(R.string.device_mode_auto)
        val quickApps = remember(installedApps) { installedApps.take(12) }

        val stepTitles = listOf(
            stringResource(R.string.onboarding_step_language_short) + " & " + stringResource(R.string.onboarding_step_theme_short),
            stringResource(R.string.onboarding_step_home_short),
            stringResource(R.string.home_favorites_title),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Esquerda transparente: deixa a Home e o wallpaper reais a mudar ao vivo sem scrim escuro
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_pureg_pg_symbol),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Bold,
                                    shadow = scheme.wallpaperTextShadow,
                                ),
                                color = scheme.wallpaperText,
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_setup_subtitle),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 13.sp,
                                    shadow = scheme.wallpaperTextShadow,
                                ),
                                color = scheme.wallpaperText.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }

                    // Indicador compacto dos 3 passos sobre o fundo vivo
                    Column(
                        modifier = Modifier
                            .background(
                                scheme.sheetSurface.copy(alpha = 0.72f),
                                RoundedCornerShape(scheme.cardRadius),
                            )
                            .border(
                                1.dp,
                                scheme.outlineVariant.copy(alpha = 0.24f),
                                RoundedCornerShape(scheme.cardRadius),
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        stepTitles.forEachIndexed { idx, label ->
                            val isActive = idx == step
                            val isDone = idx < step
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isActive -> scheme.primary
                                                isDone -> scheme.successContainer
                                                else -> scheme.surfaceContainerHigh
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (isDone) "✓" else "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                        ),
                                        color = when {
                                            isActive -> scheme.onPrimary
                                            isDone -> scheme.success
                                            else -> scheme.onSurfaceVariant
                                        },
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp,
                                    ),
                                    color = if (isActive || isDone) scheme.onSurface else scheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Visible,
                                )
                            }
                        }
                    }
                }

                // Direita: Painel Side-Sheet translúcido (<= 470.dp altura segura)
                PureGGlassDialogSurface(
                    shape = RoundedCornerShape(scheme.cardRadius),
                    cornerRadius = scheme.cardRadius,
                    acquireBackdropBlur = false,
                    fallbackContainerColor = scheme.sheetSurface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .widthIn(min = 400.dp, max = 460.dp)
                        .width(448.dp)
                        .heightIn(max = 470.dp)
                        .fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Cabeçalho fixo do passo
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.onboarding_step_counter,
                                    step + 1,
                                    OnboardingNavigationPolicy.TOTAL_STEPS,
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = scheme.labelFont,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = scheme.primary,
                            )
                            Text(
                                text = when (step) {
                                    0 -> stringResource(R.string.onboarding_language_title)
                                    1 -> stringResource(R.string.onboarding_home_title)
                                    else -> stringResource(R.string.home_favorites_title)
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 19.sp,
                                ),
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(scheme.outlineVariant.copy(alpha = 0.22f)),
                        )

                        // Corpo rolável com altura finita e folga para focusScale
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(onboardingScrollState)
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            when (step) {
                                0 -> OnboardingStepLanguageAndTheme(
                                    normalizedLanguageTag = normalizedLang,
                                    systemLanguageLabel = systemLangLabel,
                                    automaticLabel = automaticLabel,
                                    showAllLanguagesInline = showAllLanguagesInline,
                                    onToggleAllLanguages = { showAllLanguagesInline = !showAllLanguagesInline },
                                    selectedMenuThemeMode = selectedMenuThemeMode,
                                    selectedMaterialVariant = selectedMaterialVariant,
                                    selectedLiquidGlassVariant = selectedLiquidGlassVariant,
                                    selectedNothingVariant = selectedNothingVariant,
                                    selectedGlassDayNightMode = selectedGlassDayNightMode,
                                    selectedExpressiveAccentPalette = selectedExpressiveAccentPalette,
                                    selectedPrismaAccentPalette = selectedPrismaAccentPalette,
                                    selectedGlyphAccentPalette = selectedGlyphAccentPalette,
                                    bodyFirstFocusRequester = bodyFirstFocusRequester,
                                    footerFocusRequester = footerFocusRequester,
                                    onLanguageChange = onLanguageChange,
                                    onMenuThemeModeChange = onMenuThemeModeChange,
                                    onMaterialVariantChange = onMaterialVariantChange,
                                    onLiquidGlassVariantChange = onLiquidGlassVariantChange,
                                    onNothingVariantChange = onNothingVariantChange,
                                    onGlassDayNightModeChange = onGlassDayNightModeChange,
                                    onExpressiveAccentPaletteChange = onExpressiveAccentPaletteChange,
                                    onPrismaAccentPaletteChange = onPrismaAccentPaletteChange,
                                    onGlyphAccentPaletteChange = onGlyphAccentPaletteChange,
                                )

                                1 -> OnboardingStepHomeAndDisclosure(
                                    homeButtonConfig = homeButtonConfig,
                                    bodyFirstFocusRequester = bodyFirstFocusRequester,
                                    footerFocusRequester = footerFocusRequester,
                                    onAcceptAndOpenAccessibility = onOpenAccessibilitySettings,
                                    onDeclineAndContinue = {
                                        onAccessibilityDisclosureDeclined()
                                        step = 2
                                    },
                                )

                                else -> OnboardingStepQuickFavorites(
                                    apps = quickApps,
                                    selectedPackages = selectedFavoritePackages,
                                    preferRgb565 = perf.preferRgb565,
                                    bodyFirstFocusRequester = bodyFirstFocusRequester,
                                    footerFocusRequester = footerFocusRequester,
                                    onToggleFavorite = onToggleFavorite,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(scheme.outlineVariant.copy(alpha = 0.20f)),
                        )

                        // Rodapé fixo com ponte para o corpo e cancel no fundo
                        OnboardingFooterRow(
                            step = step,
                            onSkip = onComplete,
                            onBack = { if (step > 0) step -= 1 },
                            onNextOrFinish = {
                                if (step < OnboardingNavigationPolicy.TOTAL_STEPS - 1) {
                                    step += 1
                                } else {
                                    onComplete()
                                }
                            },
                            bodyFirstFocusRequester = bodyFirstFocusRequester,
                            footerFocusRequester = footerFocusRequester,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingStepLanguageAndTheme(
    normalizedLanguageTag: String,
    systemLanguageLabel: String,
    automaticLabel: String,
    showAllLanguagesInline: Boolean,
    onToggleAllLanguages: () -> Unit,
    selectedMenuThemeMode: MenuThemeMode,
    selectedMaterialVariant: MaterialVariant,
    selectedLiquidGlassVariant: LiquidGlassVariant,
    selectedNothingVariant: NothingVariant,
    selectedGlassDayNightMode: GlassDayNightMode,
    selectedExpressiveAccentPalette: ExpressiveAccentPalette,
    selectedPrismaAccentPalette: PrismaAccentPalette,
    selectedGlyphAccentPalette: GlyphAccentPalette,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    onLanguageChange: (String) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onMaterialVariantChange: (MaterialVariant) -> Unit,
    onLiquidGlassVariantChange: (LiquidGlassVariant) -> Unit,
    onNothingVariantChange: (NothingVariant) -> Unit,
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit,
    onExpressiveAccentPaletteChange: (ExpressiveAccentPalette) -> Unit,
    onPrismaAccentPaletteChange: (PrismaAccentPalette) -> Unit,
    onGlyphAccentPaletteChange: (GlyphAccentPalette) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val allEntries = remember(automaticLabel) {
        LocaleHelper.buildSortedLanguageEntries(automaticLabel = automaticLabel)
    }
    val quickTags = remember { listOf("", "pt-PT", "en", "es") }
    val quickEntries = remember(allEntries, quickTags) {
        quickTags.mapNotNull { tag -> allEntries.firstOrNull { it.tag == tag } }
    }

    // 1. Idioma rápido (ou lista inline sem abrir 2.º Dialog)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        quickEntries.forEachIndexed { index, entry ->
            OnboardingChoiceTile(
                title = entry.displayName,
                subtitle = if (entry.isAutomatic) systemLanguageLabel else "",
                selected = normalizedLanguageTag == entry.tag,
                onClick = { onLanguageChange(entry.tag) },
                modifier = if (index == 0) Modifier.focusRequester(bodyFirstFocusRequester) else Modifier,
            )
        }
        OnboardingChoiceTile(
            title = stringResource(R.string.onboarding_all_languages_btn),
            subtitle = "",
            selected = showAllLanguagesInline,
            onClick = onToggleAllLanguages,
        )
    }

    if (showAllLanguagesInline) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            allEntries.filter { it.tag !in quickTags }.forEach { entry ->
                OnboardingChoiceTile(
                    title = entry.displayName,
                    subtitle = "",
                    selected = normalizedLanguageTag == entry.tag,
                    onClick = { onLanguageChange(entry.tag) },
                )
            }
        }
    }

    // 2. Estilo Visual ao vivo (esqueleto único, sem when(designProfile) destrutivo)
    Text(
        text = stringResource(R.string.onboarding_theme_title),
        style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = scheme.headlineFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
        ),
        color = scheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Visible,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OnboardingChoiceTile(
            title = stringResource(R.string.settings_family_material_short),
            subtitle = "",
            selected = selectedMenuThemeMode == MenuThemeMode.GOOGLE_TV,
            onClick = { onMenuThemeModeChange(MenuThemeMode.GOOGLE_TV) },
            modifier = Modifier.weight(1f),
        )
        OnboardingChoiceTile(
            title = stringResource(R.string.settings_family_glass_short),
            subtitle = "",
            selected = selectedMenuThemeMode == MenuThemeMode.LIQUID_GLASS,
            onClick = { onMenuThemeModeChange(MenuThemeMode.LIQUID_GLASS) },
            modifier = Modifier.weight(1f),
        )
        OnboardingChoiceTile(
            title = stringResource(R.string.settings_family_nothing_short),
            subtitle = "",
            selected = selectedMenuThemeMode == MenuThemeMode.NOTHING_OS,
            onClick = { onMenuThemeModeChange(MenuThemeMode.NOTHING_OS) },
            modifier = Modifier.weight(1f),
        )
    }

    when (selectedMenuThemeMode) {
        MenuThemeMode.GOOGLE_TV -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MaterialVariant.entries.forEach { variant ->
                    val labelRes = when (variant) {
                        MaterialVariant.TONAL -> R.string.settings_material_variant_tonal
                        MaterialVariant.EXPRESSIVE -> R.string.settings_material_variant_expressive
                        MaterialVariant.OLED -> R.string.settings_material_variant_oled
                    }
                    OnboardingChoiceTile(
                        title = stringResource(labelRes),
                        subtitle = "",
                        selected = selectedMaterialVariant == variant,
                        onClick = { onMaterialVariantChange(variant) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (selectedMaterialVariant == MaterialVariant.EXPRESSIVE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressiveAccentPalette.entries.forEach { palette ->
                        val labelRes = when (palette) {
                            ExpressiveAccentPalette.PUREG -> R.string.settings_expressive_palette_pureg
                            ExpressiveAccentPalette.GLACIAL -> R.string.settings_expressive_palette_glacial
                            ExpressiveAccentPalette.CORAL -> R.string.settings_expressive_palette_coral
                        }
                        OnboardingChoiceTile(
                            title = stringResource(labelRes),
                            subtitle = "",
                            selected = selectedExpressiveAccentPalette == palette,
                            onClick = { onExpressiveAccentPaletteChange(palette) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        MenuThemeMode.LIQUID_GLASS -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassVariant.entries.forEach { variant ->
                    val labelRes = when (variant) {
                        LiquidGlassVariant.MONOCHROME_ADAPTIVE -> R.string.settings_glass_variant_monochrome
                        LiquidGlassVariant.CLEAR_GLASS -> R.string.settings_glass_variant_cristal
                        LiquidGlassVariant.OBSIDIAN_ORIGINAL -> R.string.settings_glass_variant_prisma
                    }
                    OnboardingChoiceTile(
                        title = stringResource(labelRes),
                        subtitle = "",
                        selected = selectedLiquidGlassVariant == variant,
                        onClick = { onLiquidGlassVariantChange(variant) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (selectedLiquidGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrismaAccentPalette.entries.forEach { palette ->
                        val labelRes = when (palette) {
                            PrismaAccentPalette.AURORA_PG -> R.string.settings_prisma_palette_aurora
                            PrismaAccentPalette.ESMERALDA -> R.string.settings_prisma_palette_esmeralda
                            PrismaAccentPalette.OCASO -> R.string.settings_prisma_palette_ocaso
                        }
                        OnboardingChoiceTile(
                            title = stringResource(labelRes),
                            subtitle = "",
                            selected = selectedPrismaAccentPalette == palette,
                            onClick = { onPrismaAccentPaletteChange(palette) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        MenuThemeMode.NOTHING_OS -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NothingVariant.entries.forEach { variant ->
                    val labelRes = when (variant) {
                        NothingVariant.DOT -> R.string.settings_nothing_variant_dot
                        NothingVariant.GLYPH -> R.string.settings_nothing_variant_glyph
                        NothingVariant.MONO -> R.string.settings_nothing_variant_mono
                    }
                    OnboardingChoiceTile(
                        title = stringResource(labelRes),
                        subtitle = "",
                        selected = selectedNothingVariant == variant,
                        onClick = { onNothingVariantChange(variant) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (selectedNothingVariant == NothingVariant.GLYPH) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlyphAccentPalette.entries.forEach { palette ->
                        val labelRes = when (palette) {
                            GlyphAccentPalette.CLASSICO -> R.string.settings_glyph_palette_classico
                            GlyphAccentPalette.CIANO_PUREG -> R.string.settings_glyph_palette_ciano
                            GlyphAccentPalette.CARMESIM -> R.string.settings_glyph_palette_carmesim
                        }
                        OnboardingChoiceTile(
                            title = stringResource(labelRes),
                            subtitle = "",
                            selected = selectedGlyphAccentPalette == palette,
                            onClick = { onGlyphAccentPaletteChange(palette) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    // 3. Iluminação (Dia / Noite / Automático) — altura mínima 48 dp, ponte para o rodapé
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassDayNightMode.entries.forEach { mode ->
            val labelRes = when (mode) {
                GlassDayNightMode.AUTO -> R.string.settings_glass_day_night_auto
                GlassDayNightMode.DAY -> R.string.settings_glass_day_night_day
                GlassDayNightMode.NIGHT -> R.string.settings_glass_day_night_night
            }
            OnboardingChoiceTile(
                title = stringResource(labelRes),
                subtitle = "",
                selected = selectedGlassDayNightMode == mode,
                onClick = { onGlassDayNightModeChange(mode) },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .focusProperties { down = footerFocusRequester },
            )
        }
    }
}

@Composable
private fun OnboardingStepHomeAndDisclosure(
    homeButtonConfig: HomeButtonConfig,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    onAcceptAndOpenAccessibility: () -> Unit,
    onDeclineAndContinue: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val isActive = homeButtonConfig.isEffectivelyActive || homeButtonConfig.isResolvedAsDefaultHome

    // Estado atual + Divulgação Proeminente integrada diretamente (sem 2.º Dialog)
    PureGSectionCard(
        title = stringResource(
            if (isActive) R.string.home_button_status_active_title else R.string.accessibility_disclosure_title,
        ),
        description = stringResource(R.string.accessibility_disclosure_body),
        iconRes = R.drawable.ic_remote,
        accentColor = if (isActive) scheme.success else scheme.primary,
        descriptionMaxLines = 5,
    )

    PureGSectionCard(
        title = stringResource(R.string.accessibility_disclosure_privacy_title),
        description = stringResource(R.string.accessibility_disclosure_privacy_body),
        iconRes = R.drawable.ic_shield_clean,
        accentColor = scheme.success,
        descriptionMaxLines = 5,
    )

    Text(
        text = stringResource(R.string.accessibility_disclosure_optional_note),
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
        color = scheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Visible,
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PureGFilterChip(
            label = stringResource(R.string.accessibility_disclosure_accept),
            selected = true,
            onClick = onAcceptAndOpenAccessibility,
            modifier = Modifier
                .focusRequester(bodyFirstFocusRequester)
                .focusProperties { down = footerFocusRequester },
        )
        PureGFilterChip(
            label = stringResource(R.string.accessibility_disclosure_decline),
            selected = false,
            onClick = onDeclineAndContinue,
            modifier = Modifier.focusProperties { down = footerFocusRequester },
        )
    }
}

@Composable
private fun OnboardingStepQuickFavorites(
    apps: List<InstalledApp>,
    selectedPackages: Set<String>,
    preferRgb565: Boolean,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    onToggleFavorite: (String) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    Text(
        text = stringResource(R.string.onboarding_favorites_desc),
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        color = scheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Visible,
    )

    if (apps.isEmpty()) {
        Text(
            text = stringResource(R.string.empty_favorites_title),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = scheme.onSurfaceVariant,
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        apps.forEachIndexed { index, app ->
            val isSelected = app.packageName in selectedPackages
            val isLast = index == apps.lastIndex
            val rowShape = RoundedCornerShape(scheme.cardRadius)
            Surface(
                onClick = { onToggleFavorite(app.packageName) },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (index == 0) Modifier.focusRequester(bodyFirstFocusRequester) else Modifier)
                    .then(if (isLast) Modifier.focusProperties { down = footerFocusRequester } else Modifier),
                shape = ClickableSurfaceDefaults.shape(shape = rowShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (isSelected) {
                        scheme.itemSelectedBg
                    } else {
                        scheme.cardSurface.copy(alpha = 0.50f)
                    },
                    focusedContainerColor = scheme.itemFocusedBg,
                    contentColor = if (isSelected) scheme.itemSelectedText else scheme.onSurface,
                    focusedContentColor = scheme.itemFocusedText,
                ),
                border = ClickableSurfaceDefaults.border(
                    border = if (isSelected) {
                        Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = rowShape)
                    } else {
                        Border.None
                    },
                    focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = rowShape),
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = AppIconRequest(
                            packageName = app.packageName,
                            activityName = app.activityName,
                            preferBanner = false,
                            targetWidthPx = 72,
                            targetHeightPx = 72,
                            preferRgb565 = preferRgb565,
                            monochromeActive = false,
                        ),
                        contentDescription = app.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Text(
                            text = "✓",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            ),
                            color = scheme.accent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingFooterRow(
    step: Int,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    onNextOrFinish: () -> Unit,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bridgeModifier = Modifier.focusProperties {
            up = bodyFirstFocusRequester
            down = FocusRequester.Cancel
        }
        if (OnboardingNavigationPolicy.shouldShowSkipButton(step)) {
            OnboardingFooterButton(
                label = stringResource(R.string.onboarding_skip),
                primary = false,
                onClick = onSkip,
                modifier = bridgeModifier.focusRequester(footerFocusRequester),
            )
        }
        if (step > 0) {
            OnboardingFooterButton(
                label = stringResource(R.string.onboarding_back),
                primary = false,
                onClick = onBack,
                modifier = bridgeModifier,
            )
        }
        OnboardingFooterButton(
            label = if (step < OnboardingNavigationPolicy.TOTAL_STEPS - 1) {
                stringResource(R.string.onboarding_next)
            } else {
                stringResource(R.string.onboarding_finish)
            },
            primary = true,
            onClick = onNextOrFinish,
            modifier = bridgeModifier,
        )
    }
}

@Composable
private fun OnboardingChoiceTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.cardRadius)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.itemSelectedBg else scheme.cardSurface.copy(alpha = 0.50f),
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = if (selected) scheme.itemSelectedText else scheme.onSurface,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) {
                Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onFocusChanged { state ->
                if (state.isFocused) {
                    scope.launch { runCatching { bringIntoViewRequester.bringIntoView() } }
                }
            },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                ),
                color = if (selected) scheme.itemSelectedText else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Visible,
                textAlign = TextAlign.Center,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun OnboardingFooterButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) scheme.itemSelectedBg else scheme.itemNormalBg.copy(alpha = 0.65f),
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = if (primary) scheme.itemSelectedText else scheme.onSurface,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (primary) {
                Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
        )
    }
}
