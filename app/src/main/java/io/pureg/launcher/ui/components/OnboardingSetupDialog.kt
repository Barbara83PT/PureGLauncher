package io.pureg.launcher.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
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
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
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
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.themes.glass.GlassOnboardingCard
import io.pureg.launcher.ui.themes.material.MaterialOnboardingCard
import io.pureg.launcher.ui.themes.nothing.NothingOnboardingCard
import io.pureg.launcher.ui.themes.nothing.NothingOnboardingFooterRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Política pura (testável em JVM) de navegação `BACK` e botão «Saltar» no Assistente Inicial.
 */
internal object OnboardingNavigationPolicy {
    const val TOTAL_STEPS: Int = 4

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
 * Fundo de marca dedicado da PureG Launcher em ecrã inteiro apresentado por trás
 * do Assistente Inicial (e de diálogos abertos a partir dele, como o Remapeamento),
 * ocultando a Home/TopBar/Apps até o assistente ser concluído.
 *
 * Reage em tempo real ao modo Dia/Noite e aos 3 temas (Material, Glass, Nothing)
 * usando exclusivamente tokens de [LocalPureGVisualScheme] e respeitando
 * `preferRgb565` e `ultraLightActive`. Nunca aceita foco D-Pad.
 */
@Composable
fun OnboardingBrandBackdrop(
    isDay: Boolean = LocalPureGVisualScheme.current.isDay,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    val perf = LocalPerformanceProfile.current
    val ultraLight = perf.ultraLightActive

    val brandDrawableRes = if (isDay) {
        R.drawable.img_static_bg_brand_day
    } else {
        R.drawable.img_static_bg_brand_night
    }

    val imageRequest = remember(
        context,
        brandDrawableRes,
        perf.preferRgb565,
        perf.maxWallpaperWidthPx,
        perf.maxWallpaperHeightPx,
        ultraLight,
    ) {
        ImageRequest.Builder(context)
            .data(brandDrawableRes)
            .size(
                perf.maxWallpaperWidthPx,
                perf.maxWallpaperHeightPx,
            )
            .allowRgb565(perf.preferRgb565)
            .bitmapConfig(
                if (perf.preferRgb565) {
                    Bitmap.Config.RGB_565
                } else {
                    Bitmap.Config.ARGB_8888
                },
            )
            .allowHardware(!ultraLight)
            .build()
    }

    val scrimBaseColor = when {
        scheme.profile.isNothing && isDay -> scheme.surface
        scheme.profile.isNothing -> scheme.surfaceDim
        isDay -> scheme.readabilityScrim
        else -> scheme.surfaceDim
    }
    val scrimAlpha = when {
        scheme.profile.isNothing && isDay -> if (ultraLight) 0.42f else 0.34f
        scheme.profile.isNothing -> if (ultraLight) 0.46f else 0.38f
        scheme.profile.isGlass && isDay -> if (ultraLight) 0.36f else 0.24f
        scheme.profile.isGlass -> if (ultraLight) 0.34f else 0.22f
        isDay -> if (ultraLight) 0.28f else 0.18f
        else -> if (ultraLight) 0.36f else 0.26f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .focusProperties { canFocus = false },
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (ultraLight) {
                        Modifier.background(scrimBaseColor.copy(alpha = scrimAlpha))
                    } else {
                        Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    scrimBaseColor.copy(alpha = (scrimAlpha + 0.12f).coerceAtMost(0.60f)),
                                    scrimBaseColor.copy(alpha = scrimAlpha),
                                    scrimBaseColor.copy(alpha = (scrimAlpha + 0.14f).coerceAtMost(0.65f)),
                                ),
                            ),
                        )
                    },
                ),
        )
    }
}

/**
 * Assistente de configuração inicial em **4 passos** sobre o fundo de marca dedicado PureG Launcher:
 * 1. Idioma, Tema (PureG Material / PureG Glass / PureG Nothing) e Dia/Noite
 * 2. Botão Home via Acessibilidade (com Divulgação Proeminente integrada) + Remapeamento opcional de teclas
 * 3. Cidade & Meteorologia (opcional, com autocomplete em tempo real e botão Saltar)
 * 4. Apps Favoritas rápidas num clique (até 12 aplicações)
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
    onWeatherCityChange: (String) -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit,
    onOpenHomeLauncherSettings: () -> Unit,
    onRefreshSystemModules: () -> Unit,
    onComplete: () -> Unit,
    installedApps: List<InstalledApp> = emptyList(),
    selectedFavoritePackages: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onAccessibilityDisclosureDeclined: () -> Unit = {},
    selectedGlassDayNightMode: GlassDayNightMode = GlassDayNightMode.AUTO,
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit = {},
    isMediaListenerEnabled: Boolean = true,
    onOpenNotificationListenerSettings: () -> Unit = {},
) {
    val perf = LocalPerformanceProfile.current
    val scheme = LocalPureGVisualScheme.current
    var showMicroIntro by remember { mutableStateOf(true) }
    var step by remember { mutableIntStateOf(0) }
    var showAllLanguagesInline by remember { mutableStateOf(false) }
    var showRemoteRemapDialog by remember { mutableStateOf(false) }
    var wasRemoteRemapOpen by remember { mutableStateOf(false) }

    val quickApps = remember(installedApps) { installedApps.take(12) }
    val hasFocusableBody = step != 3 || quickApps.isNotEmpty()

    val introFocusRequester = remember { FocusRequester() }
    val bodyFirstFocusRequester = remember { FocusRequester() }
    val remapButtonFocusRequester = remember { FocusRequester() }
    val footerFocusRequester = remember { FocusRequester() }
    val themeFocusRequesters = remember { MenuThemeMode.entries.associateWith { FocusRequester() } }
    var pendingThemeFocusMode by remember { mutableStateOf<MenuThemeMode?>(null) }
    val onboardingScrollState = rememberScrollState()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Micro-abertura leve e curta, saltável com qualquer tecla
    val logoScale = remember { Animatable(0.86f) }
    val logoAlpha = remember { Animatable(0f) }

    LaunchedEffect(showMicroIntro) {
        if (showMicroIntro) {
            withFrameNanos { }
            runCatching { introFocusRequester.requestFocus() }
            val holdMs = if (perf.isSystemLowRamDevice) 450L else 1050L
            logoAlpha.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
            logoScale.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
            delay(holdMs)
            showMicroIntro = false
        }
    }

    LaunchedEffect(step, showMicroIntro, hasFocusableBody) {
        if (!showMicroIntro) {
            onboardingScrollState.scrollTo(0)
            withFrameNanos { }
            val target = if (hasFocusableBody) bodyFirstFocusRequester else footerFocusRequester
            runCatching { target.requestFocus() }
        }
    }

    LaunchedEffect(showRemoteRemapDialog) {
        if (showRemoteRemapDialog) {
            wasRemoteRemapOpen = true
        } else if (wasRemoteRemapOpen) {
            wasRemoteRemapOpen = false
            withFrameNanos { }
            runCatching { remapButtonFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(selectedMenuThemeMode, pendingThemeFocusMode) {
        val targetMode = pendingThemeFocusMode ?: return@LaunchedEffect
        if (selectedMenuThemeMode == targetMode) {
            withFrameNanos { }
            runCatching { themeFocusRequesters.getValue(targetMode).requestFocus() }
            pendingThemeFocusMode = null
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

        BackHandler(enabled = !showRemoteRemapDialog) {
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

        val stepTitles = listOf(
            stringResource(R.string.onboarding_step_language_short) + " & " + stringResource(R.string.onboarding_step_theme_short),
            stringResource(R.string.onboarding_step_home_short),
            stringResource(R.string.onboarding_step_city_short),
            stringResource(R.string.home_favorites_title),
        )

        val onboardingStepContent: @Composable () -> Unit = {
                            when (step) {
                                0 -> OnboardingStepLanguageAndTheme(
                                    normalizedLanguageTag = normalizedLang,
                                    systemLanguageLabel = systemLangLabel,
                                    automaticLabel = automaticLabel,
                                    showAllLanguagesInline = showAllLanguagesInline,
                                    onToggleAllLanguages = { showAllLanguagesInline = !showAllLanguagesInline },
                                    selectedMenuThemeMode = selectedMenuThemeMode,
                                    selectedGlassDayNightMode = selectedGlassDayNightMode,
                                    bodyFirstFocusRequester = bodyFirstFocusRequester,
                                    footerFocusRequester = footerFocusRequester,
                                    themeFocusRequesters = themeFocusRequesters,
                                    onLanguageChange = onLanguageChange,
                                    onMenuThemeModeChange = { mode ->
                                        pendingThemeFocusMode = mode
                                        onMenuThemeModeChange(mode)
                                    },
                                    onGlassDayNightModeChange = onGlassDayNightModeChange,
                                )

                                1 -> OnboardingStepHomeAndDisclosure(
                                    homeButtonConfig = homeButtonConfig,
                                    isMediaListenerEnabled = isMediaListenerEnabled,
                                    bodyFirstFocusRequester = bodyFirstFocusRequester,
                                    remapButtonFocusRequester = remapButtonFocusRequester,
                                    footerFocusRequester = footerFocusRequester,
                                    onAcceptAndOpenAccessibility = onOpenAccessibilitySettings,
                                    onOpenRemoteRemap = { showRemoteRemapDialog = true },
                                    onOpenNotificationListenerSettings = onOpenNotificationListenerSettings,
                                    onDeclineAndContinue = {
                                        onAccessibilityDisclosureDeclined()
                                        step = 2
                                    },
                                )

                                2 -> OnboardingStepCityWeather(
                                    currentCity = dynamicWallpaper.cityName.ifBlank { weatherState.cityName },
                                    searchResults = dynamicWallpaper.citySearchResults,
                                    isSearching = dynamicWallpaper.isSearchingCities,
                                    searchError = dynamicWallpaper.citySearchError,
                                    bodyFirstFocusRequester = bodyFirstFocusRequester,
                                    footerFocusRequester = footerFocusRequester,
                                    onSearch = onDynamicWallpaperSearchCities,
                                    onClearSearch = onDynamicWallpaperClearCitySearch,
                                    onSelectCity = { city ->
                                        onDynamicWallpaperSelectCity(city)
                                        step = 3
                                    },
                                    onClearCity = { onWeatherCityChange("") },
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

        val onboardingFooter: @Composable () -> Unit = {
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
                hasFocusableBody = hasFocusableBody,
            )
        }

        if (scheme.profile.isMaterial) {
            MaterialOnboardingCard(
                step = step,
                totalSteps = OnboardingNavigationPolicy.TOTAL_STEPS,
                stepTitles = stepTitles,
                detailScrollState = onboardingScrollState,
                content = onboardingStepContent,
                footer = onboardingFooter,
            )
        } else if (scheme.profile.isGlass) {
            // Lote 2C — Glass (Apple tvOS): cartão de vidro flutuante CENTRADO sobre o wallpaper vivo.
            GlassOnboardingCard(
                step = step,
                totalSteps = OnboardingNavigationPolicy.TOTAL_STEPS,
                stepTitles = stepTitles,
                detailScrollState = onboardingScrollState,
                content = onboardingStepContent,
                footer = onboardingFooter,
            )
        } else if (scheme.profile.isNothing) {
            // Lote 2C — Nothing (Dot-Matrix Modular): layout assimétrico técnico com
            // numeração gigante 01/02/03 e painel de seleção modular à direita.
            NothingOnboardingCard(
                step = step,
                totalSteps = OnboardingNavigationPolicy.TOTAL_STEPS,
                stepTitles = stepTitles,
                detailScrollState = onboardingScrollState,
                content = onboardingStepContent,
                footer = {
                    NothingOnboardingFooterRow(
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
                        hasFocusableBody = hasFocusableBody,
                    )
                },
            )
        } else {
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_pureg_pg_symbol),
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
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
                                    fontSize = 14.sp,
                                    shadow = scheme.wallpaperTextShadow,
                                ),
                                color = scheme.wallpaperText.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }

                    // Indicador compacto dos 3 passos sobre o fundo vivo (estilo Stitch 34._onboarding_passo_1)
                    Column(
                        modifier = Modifier
                            .background(
                                scheme.sheetSurface.copy(alpha = 0.78f),
                                RoundedCornerShape(scheme.cardRadius),
                            )
                            .then(
                                if (scheme.profile.isMaterial) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        1.dp,
                                        scheme.sheetBorder,
                                        RoundedCornerShape(scheme.cardRadius),
                                    )
                                },
                            )
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        stepTitles.forEachIndexed { idx, label ->
                            val isActive = idx == step
                            val isDone = idx < step
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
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
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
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
                    fallbackContainerColor = scheme.sheetSurface,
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
                                    2 -> stringResource(R.string.onboarding_step_city_short)
                                    else -> stringResource(R.string.home_favorites_title)
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 20.sp,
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
                                .background(scheme.dividerSubtle),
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
                            onboardingStepContent()
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(scheme.dividerSubtle),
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
                            hasFocusableBody = hasFocusableBody,
                        )
                    }
                }
            }
        }
        }

        if (showRemoteRemapDialog) {
            RemoteRemapDialog(
                installedApps = installedApps,
                isAccessibilityEnabled = homeButtonConfig.accessibilityState == io.pureg.launcher.feature.homebutton.AccessibilityServiceState.RUNNING,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onDismiss = { showRemoteRemapDialog = false },
                onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
                onClosedFocusRequester = remapButtonFocusRequester,
            )
        }
    }
}

@Composable
internal fun OnboardingStepLanguageAndTheme(
    normalizedLanguageTag: String,
    systemLanguageLabel: String,
    automaticLabel: String,
    showAllLanguagesInline: Boolean,
    onToggleAllLanguages: () -> Unit,
    selectedMenuThemeMode: MenuThemeMode,
    selectedGlassDayNightMode: GlassDayNightMode,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    themeFocusRequesters: Map<MenuThemeMode, FocusRequester> = emptyMap(),
    onLanguageChange: (String) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit,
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

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stackTiles = maxWidth < 380.dp
        if (stackTiles) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OnboardingChoiceTile(
                    title = stringResource(R.string.settings_menu_theme_google_tv),
                    subtitle = "",
                    selected = selectedMenuThemeMode == MenuThemeMode.GOOGLE_TV,
                    onClick = { onMenuThemeModeChange(MenuThemeMode.GOOGLE_TV) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            themeFocusRequesters[MenuThemeMode.GOOGLE_TV]
                                ?.let { Modifier.focusRequester(it) } ?: Modifier,
                        ),
                )
                OnboardingChoiceTile(
                    title = stringResource(R.string.settings_menu_theme_liquid_glass),
                    subtitle = "",
                    selected = selectedMenuThemeMode == MenuThemeMode.LIQUID_GLASS,
                    onClick = { onMenuThemeModeChange(MenuThemeMode.LIQUID_GLASS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            themeFocusRequesters[MenuThemeMode.LIQUID_GLASS]
                                ?.let { Modifier.focusRequester(it) } ?: Modifier,
                        ),
                )
                OnboardingChoiceTile(
                    title = stringResource(R.string.settings_menu_theme_nothing_os),
                    subtitle = "",
                    selected = selectedMenuThemeMode == MenuThemeMode.NOTHING_OS,
                    onClick = { onMenuThemeModeChange(MenuThemeMode.NOTHING_OS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            themeFocusRequesters[MenuThemeMode.NOTHING_OS]
                                ?.let { Modifier.focusRequester(it) } ?: Modifier,
                        ),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OnboardingChoiceTile(
                    title = stringResource(R.string.settings_menu_theme_google_tv),
                    subtitle = "",
                    selected = selectedMenuThemeMode == MenuThemeMode.GOOGLE_TV,
                    onClick = { onMenuThemeModeChange(MenuThemeMode.GOOGLE_TV) },
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            themeFocusRequesters[MenuThemeMode.GOOGLE_TV]
                                ?.let { Modifier.focusRequester(it) } ?: Modifier,
                        ),
                )
                OnboardingChoiceTile(
                    title = stringResource(R.string.settings_menu_theme_liquid_glass),
                    subtitle = "",
                    selected = selectedMenuThemeMode == MenuThemeMode.LIQUID_GLASS,
                    onClick = { onMenuThemeModeChange(MenuThemeMode.LIQUID_GLASS) },
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            themeFocusRequesters[MenuThemeMode.LIQUID_GLASS]
                                ?.let { Modifier.focusRequester(it) } ?: Modifier,
                        ),
                )
                OnboardingChoiceTile(
                    title = stringResource(R.string.settings_menu_theme_nothing_os),
                    subtitle = "",
                    selected = selectedMenuThemeMode == MenuThemeMode.NOTHING_OS,
                    onClick = { onMenuThemeModeChange(MenuThemeMode.NOTHING_OS) },
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            themeFocusRequesters[MenuThemeMode.NOTHING_OS]
                                ?.let { Modifier.focusRequester(it) } ?: Modifier,
                        ),
                )
            }
        }
    }

    // 3. Iluminação (Dia / Noite / Automático) — altura mínima 48 dp, ponte para o rodapé
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stackLighting = maxWidth < 340.dp
        if (stackLighting) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .focusProperties { down = footerFocusRequester },
                    )
                }
            }
        } else {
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
    }
}

@Composable
internal fun OnboardingStepHomeAndDisclosure(
    homeButtonConfig: HomeButtonConfig,
    isMediaListenerEnabled: Boolean = true,
    bodyFirstFocusRequester: FocusRequester,
    remapButtonFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    onAcceptAndOpenAccessibility: () -> Unit,
    onOpenRemoteRemap: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit = {},
    onDeclineAndContinue: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val isActive = homeButtonConfig.isEffectivelyActive || homeButtonConfig.isResolvedAsDefaultHome

    // Estado atual + Divulgação Proeminente integrada diretamente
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
            label = stringResource(R.string.onboarding_remap_remote_btn),
            selected = false,
            onClick = onOpenRemoteRemap,
            modifier = Modifier
                .focusRequester(remapButtonFocusRequester)
                .focusProperties { down = footerFocusRequester },
        )
        PureGFilterChip(
            label = stringResource(R.string.accessibility_disclosure_decline),
            selected = false,
            onClick = onDeclineAndContinue,
            modifier = Modifier.focusProperties { down = footerFocusRequester },
        )
    }

    if (!isMediaListenerEnabled) {
        PureGSectionCard(
            title = stringResource(R.string.settings_media_access_title),
            description = stringResource(R.string.settings_media_access_desc_disabled),
            iconRes = R.drawable.ic_music_note,
            accentColor = scheme.primary,
            descriptionMaxLines = 3,
        )
        PureGFilterChip(
            label = stringResource(R.string.settings_media_access_title),
            selected = false,
            onClick = onOpenNotificationListenerSettings,
            modifier = Modifier.focusProperties { down = footerFocusRequester },
        )
    }
}

@Composable
internal fun OnboardingStepCityWeather(
    currentCity: String,
    searchResults: List<OpenMeteoClient.GeocodingCity>,
    isSearching: Boolean,
    searchError: String?,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onClearCity: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    Text(
        text = stringResource(R.string.onboarding_city_desc),
        style = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = scheme.bodyFont,
            fontSize = 14.sp,
        ),
        color = scheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Visible,
    )

    CitySearchAutocompleteSection(
        currentCity = currentCity,
        searchResults = searchResults,
        isSearching = isSearching,
        searchError = searchError,
        onSearch = onSearch,
        onClearSearch = onClearSearch,
        onSelectCity = onSelectCity,
        inputFocusRequester = bodyFirstFocusRequester,
        downTargetFocusRequester = footerFocusRequester,
        showClearCityButton = currentCity.isNotBlank(),
        onClearCity = onClearCity,
        resultsListMaxHeight = 188.dp,
    )
}

@Composable
internal fun OnboardingStepQuickFavorites(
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
                            color = androidx.tv.material3.LocalContentColor.current,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OnboardingFooterRow(
    step: Int,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    onNextOrFinish: () -> Unit,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    hasFocusableBody: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bridgeModifier = Modifier.focusProperties {
            up = if (hasFocusableBody) bodyFirstFocusRequester else FocusRequester.Cancel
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val shape = RoundedCornerShape(scheme.cardRadius)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    var isFocused by remember { mutableStateOf(false) }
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
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onFocusChanged { state ->
                isFocused = state.isFocused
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
                color = when {
                    isFocused -> scheme.itemFocusedText
                    selected -> scheme.itemSelectedText
                    else -> scheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
                    color = when {
                        isFocused -> scheme.itemFocusedText.copy(alpha = 0.80f)
                        selected -> scheme.itemSelectedText.copy(alpha = 0.80f)
                        else -> scheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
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
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
        )
    }
}
