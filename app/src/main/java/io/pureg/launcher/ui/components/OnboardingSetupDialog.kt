package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.ExpressiveAccentPalette
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.GlyphAccentPalette
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.ui.theme.PrismaAccentPalette
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Política pura (testável em JVM) de navegação `BACK` e botão «Saltar» no Assistente Inicial.
 */
internal object OnboardingNavigationPolicy {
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
 * Assistente de configuração inicial da PureG Launcher (100% compatível com a Google Play Store):
 * - Micro-abertura animada com o logótipo PG (~2,1s, saltável com qualquer tecla)
 * - Layout PureG Launcher de ecrã inteiro em 2 colunas que reage aos 3 temas ao vivo
 * - 5 passos: 1) Idioma (com Automático), 2) Estilo Visual, 3) Localidade (escrita + recomendações),
 *   4) Botão Home via Acessibilidade oficial, 5) Teclas do Comando (Opcional com botão Saltar).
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
    onDynamicWallpaperSearchCities: (String) -> Unit,
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDynamicWallpaperClearCitySearch: () -> Unit,
    onDynamicWallpaperAutoDetectLocation: () -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenHomeLauncherSettings: () -> Unit,
    onRefreshSystemModules: () -> Unit,
    onComplete: () -> Unit,
    installedApps: List<InstalledApp> = emptyList(),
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
    var showMicroIntro by remember { mutableStateOf(true) }
    var step by remember { mutableIntStateOf(0) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showCityPicker by remember { mutableStateOf(false) }
    var showRemoteRemap by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    val primaryFocusRequester = remember { FocusRequester() }
    val introFocusRequester = remember { FocusRequester() }
    // Pontes corpo<->rodapé (fim do ressalto): último item desce ao 1.º botão do
    // rodapé; CIMA no rodapé volta ao 1.º controlo do corpo do passo.
    val footerFocusRequester = remember { FocusRequester() }
    val bodyFirstFocusRequester = remember { FocusRequester() }
    val onboardingScrollState = rememberScrollState()
    // Blindagem Passo 2: contentor estavel acima da troca de tema (nunca destruido),
    // foco estacionado antes de cada callback e restaurado ao botao exato com retry.
    val stableOnboardingFocusRequester = remember { FocusRequester() }
    val step2FocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    fun step2FocusRequester(key: String): FocusRequester =
        step2FocusRequesters.getOrPut(key) { FocusRequester() }
    var pendingStep2FocusKey by remember { mutableStateOf<String?>(null) }
    fun parkOnStableOnboarding() {
        runCatching { stableOnboardingFocusRequester.requestFocus() }
    }
    LaunchedEffect(step, pendingStep2FocusKey, selectedMenuThemeMode, selectedMaterialVariant, selectedLiquidGlassVariant, selectedNothingVariant, selectedGlassDayNightMode) {
        val focusKey = pendingStep2FocusKey ?: return@LaunchedEffect
        var restored = false
        repeat(12) { attempt ->
            withFrameNanos { }
            if (attempt > 0) delay(16L)
            val requester = step2FocusRequesters[focusKey]
            if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                restored = true
                return@repeat
            }
        }
        if (restored) pendingStep2FocusKey = null
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Micro-abertura GPU leve (mais curta em Modo Ultra-Leve)
    val logoScale = remember { Animatable(0.82f) }
    val logoAlpha = remember { Animatable(0f) }
    val barProgress = remember { Animatable(0f) }

    LaunchedEffect(showMicroIntro) {
        if (showMicroIntro) {
            runCatching { introFocusRequester.requestFocus() }
            val durationIntro = if (perf.isSystemLowRamDevice) 650 else 1750
            logoAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
            logoScale.animateTo(1f, animationSpec = tween(520, easing = FastOutSlowInEasing))
            barProgress.animateTo(1f, animationSpec = tween(durationIntro, easing = FastOutSlowInEasing))
            delay(220)
            showMicroIntro = false
        } else {
            delay(80)
            runCatching { primaryFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(step, showMicroIntro) {
        if (!showMicroIntro) {
            onboardingScrollState.scrollTo(0)
            if (step == 1) {
                // Passo 2: foco inicial previsível no 1.º tile da família ativa.
                val firstKey = when (selectedMenuThemeMode) {
                    MenuThemeMode.GOOGLE_TV -> "family_material"
                    MenuThemeMode.LIQUID_GLASS -> "family_glass"
                    MenuThemeMode.NOTHING_OS -> "family_nothing"
                }
                runCatching { step2FocusRequester(firstKey).requestFocus() }
            } else {
                runCatching { primaryFocusRequester.requestFocus() }
            }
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

    val systemLangLabel = stringResource(R.string.settings_language_system)
    val currentLanguageLabel = remember(selectedLanguageTag, systemLangLabel) {
        if (selectedLanguageTag.isBlank()) {
            systemLangLabel
        } else {
            LocaleHelper.formatSelectedLanguageSummary(
                languageTag = selectedLanguageTag,
                automaticLabel = systemLangLabel,
                systemDefaultLabel = systemLangLabel,
            )
        }
    }
    val currentThemeLabel = when (selectedMenuThemeMode) {
        MenuThemeMode.GOOGLE_TV -> {
            val vLabel = when (selectedMaterialVariant) {
                MaterialVariant.TONAL -> stringResource(R.string.settings_material_variant_tonal)
                MaterialVariant.EXPRESSIVE -> stringResource(R.string.settings_material_variant_expressive)
                MaterialVariant.OLED -> stringResource(R.string.settings_material_variant_oled)
            }
            "${stringResource(R.string.settings_menu_theme_google_tv)} · $vLabel"
        }
        MenuThemeMode.LIQUID_GLASS -> {
            val vLabel = when (selectedLiquidGlassVariant) {
                LiquidGlassVariant.MONOCHROME_ADAPTIVE -> stringResource(R.string.settings_glass_variant_monochrome)
                LiquidGlassVariant.CLEAR_GLASS -> stringResource(R.string.settings_glass_variant_cristal)
                LiquidGlassVariant.OBSIDIAN_ORIGINAL -> stringResource(R.string.settings_glass_variant_prisma)
            }
            "${stringResource(R.string.settings_menu_theme_liquid_glass)} · $vLabel"
        }
        MenuThemeMode.NOTHING_OS -> {
            val vLabel = when (selectedNothingVariant) {
                NothingVariant.DOT -> stringResource(R.string.settings_nothing_variant_dot)
                NothingVariant.GLYPH -> stringResource(R.string.settings_nothing_variant_glyph)
                NothingVariant.MONO -> stringResource(R.string.settings_nothing_variant_mono)
            }
            "${stringResource(R.string.settings_menu_theme_nothing_os)} · $vLabel"
        }
    }
    val currentCityLabel = weatherState.cityName.ifBlank { stringResource(R.string.dw_settings_city_unset) }

    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val cardBg = scheme.sheetSurface
    val cardBorder = scheme.sheetBorder
    val fontFamily = scheme.displayFont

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
        BackHandler(enabled = true) {
            when (val outcome = OnboardingNavigationPolicy.resolveBackAction(step, showMicroIntro)) {
                OnboardingNavigationPolicy.BackOutcome.DismissIntro -> showMicroIntro = false
                is OnboardingNavigationPolicy.BackOutcome.GoToStep -> step = outcome.previousStep
                OnboardingNavigationPolicy.BackOutcome.ExitOnboarding -> onComplete()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(stableOnboardingFocusRequester)
                .focusTarget()
                .background(scheme.surfaceDim),
        ) {
            // Fundo vivo com wallpaper dinâmico da PureG
            val wpUri = dynamicWallpaper.scene?.primaryImageUri
                ?: "file:///android_asset/wallpapers/packs/default/summer_twilight_clear.webp"
            AsyncImage(
                model = wpUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.62f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xE6090C11),
                            0.45f to Color(0xB8090C11),
                            1.0f to Color(0x99090C11),
                        ),
                    ),
            )

            // Layout PureG Launcher em 2 colunas (safe area TV >= 48dp H / >= 27dp V)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 27.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                // Coluna Esquerda: Marca + Lista dos 5 passos
                Column(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight(),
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
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = fontFamily,
                                ),
                                color = Color.White,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_setup_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = PureGTokens.Accent,
                            )
                        }
                    }

                    val stepSummaries = listOf(
                        stringResource(R.string.onboarding_step_language_short) to currentLanguageLabel,
                        stringResource(R.string.onboarding_step_theme_short) to currentThemeLabel,
                        stringResource(R.string.onboarding_step_city_short) to currentCityLabel,
                        stringResource(R.string.onboarding_step_home_short) to if (homeButtonConfig.isServiceEnabledInSystem) {
                            stringResource(R.string.common_active)
                        } else {
                            stringResource(R.string.onboarding_step_home_pending)
                        },
                        stringResource(R.string.onboarding_step_remote_short) to stringResource(R.string.onboarding_optional_skip),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        stepSummaries.forEachIndexed { idx, (title, sub) ->
                            val isActive = idx == step
                            val isDone = idx < step
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isActive) Color(0xD9141C2B) else Color.Transparent,
                                    )
                                    .border(
                                        BorderStroke(
                                            1.dp,
                                            if (isActive) Color(0x40FFFFFF) else Color.Transparent,
                                        ),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isActive -> PureGTokens.BrandPink
                                                isDone -> PureGTokens.SuccessContainer
                                                else -> Color(0x1FFFFFFF)
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (isDone) "✓" else "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDone) PureGTokens.Success else Color.White,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            fontFamily = fontFamily,
                                        ),
                                        color = Color.White.copy(alpha = if (isActive || isDone) 1f else 0.6f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Visible,
                                    )
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = PureGColors.OnSurfaceMuted.copy(alpha = if (isActive) 0.95f else 0.65f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Visible,
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(PureGTokens.BrandGradient),
                    )
                }

                // Coluna Direita: Cartão do Passo Ativo
                Column(
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight()
                        .clip(cardShape)
                        .background(cardBg)
                        .border(BorderStroke(1.dp, cardBorder), cardShape)
                        .padding(horizontal = 30.dp, vertical = 26.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Cabeçalho do Passo
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.onboarding_step_counter, step + 1, 5),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                fontFamily = fontFamily,
                            ),
                            color = if (selectedMenuThemeMode == MenuThemeMode.NOTHING_OS) {
                                PureGTokens.BrandPink
                            } else {
                                PureGTokens.Accent
                            },
                        )
                        Text(
                            text = when (step) {
                                0 -> stringResource(R.string.onboarding_language_title)
                                1 -> stringResource(R.string.onboarding_theme_title)
                                2 -> stringResource(R.string.onboarding_city_title)
                                3 -> stringResource(R.string.onboarding_home_title)
                                else -> stringResource(R.string.onboarding_remote_title)
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = fontFamily,
                            ),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = when (step) {
                                0 -> stringResource(R.string.onboarding_language_desc)
                                1 -> stringResource(R.string.onboarding_theme_desc)
                                2 -> stringResource(R.string.onboarding_city_desc)
                                3 -> stringResource(R.string.onboarding_home_desc)
                                else -> stringResource(R.string.onboarding_remote_desc)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureGColors.OnSurfaceMuted,
                        )
                    }

                    // Corpo rolável do Passo: altura finita (weight), scroll suave
                    // e folga interna para a escala de foco 1.03 nunca cortar.
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(onboardingScrollState)
                            .padding(horizontal = 6.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        when (step) {
                            // Passo 1: Idioma (com Automático em 1.º lugar!)
                            0 -> Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OnboardingChoiceTile(
                                        title = "✨ $systemLangLabel",
                                        subtitle = stringResource(R.string.onboarding_recommended),
                                        selected = selectedLanguageTag.isBlank(),
                                        onClick = {
                                            onLanguageChange("")
                                            step = 1
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(primaryFocusRequester)
                                            .focusRequester(bodyFirstFocusRequester),
                                    )
                                    OnboardingChoiceTile(
                                        title = "Português (PT)",
                                        subtitle = "",
                                        selected = selectedLanguageTag.equals("pt-PT", ignoreCase = true),
                                        onClick = {
                                            onLanguageChange("pt-PT")
                                            step = 1
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    OnboardingChoiceTile(
                                        title = "English",
                                        subtitle = "",
                                        selected = selectedLanguageTag.equals("en", ignoreCase = true),
                                        onClick = {
                                            onLanguageChange("en")
                                            step = 1
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                OnboardingChoiceTile(
                                    title = stringResource(R.string.onboarding_all_languages_btn),
                                    subtitle = currentLanguageLabel,
                                    selected = false,
                                    onClick = { showLanguagePicker = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusProperties { down = footerFocusRequester },
                                )
                            }

                            // Passo 2: Familia + Variante + Paleta + Iluminacao ao vivo (Stitch)
                            1 -> Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    OnboardingChoiceTile(
                                        title = stringResource(R.string.settings_menu_theme_google_tv),
                                        subtitle = stringResource(R.string.onboarding_theme_google_tv_desc),
                                        selected = selectedMenuThemeMode == MenuThemeMode.GOOGLE_TV,
                                        onClick = {
                                            pendingStep2FocusKey = "family_material"
                                            parkOnStableOnboarding()
                                            onMenuThemeModeChange(MenuThemeMode.GOOGLE_TV)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(step2FocusRequester("family_material"))
                                            .focusRequester(bodyFirstFocusRequester)
                                            .focusProperties { up = FocusRequester.Cancel },
                                    )
                                    OnboardingChoiceTile(
                                        title = stringResource(R.string.settings_menu_theme_liquid_glass),
                                        subtitle = stringResource(R.string.onboarding_theme_liquid_glass_desc),
                                        selected = selectedMenuThemeMode == MenuThemeMode.LIQUID_GLASS,
                                        onClick = {
                                            pendingStep2FocusKey = "family_glass"
                                            parkOnStableOnboarding()
                                            onMenuThemeModeChange(MenuThemeMode.LIQUID_GLASS)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(step2FocusRequester("family_glass")),
                                    )
                                    OnboardingChoiceTile(
                                        title = stringResource(R.string.settings_menu_theme_nothing_os),
                                        subtitle = stringResource(R.string.onboarding_theme_nothing_os_desc),
                                        selected = selectedMenuThemeMode == MenuThemeMode.NOTHING_OS,
                                        onClick = {
                                            pendingStep2FocusKey = "family_nothing"
                                            parkOnStableOnboarding()
                                            onMenuThemeModeChange(MenuThemeMode.NOTHING_OS)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(step2FocusRequester("family_nothing")),
                                    )
                                }

                                val variantSectionTitle = when (selectedMenuThemeMode) {
                                    MenuThemeMode.GOOGLE_TV -> stringResource(R.string.settings_material_variant_title)
                                    MenuThemeMode.LIQUID_GLASS -> stringResource(R.string.settings_glass_variant_title)
                                    MenuThemeMode.NOTHING_OS -> stringResource(R.string.settings_nothing_variant_title)
                                }
                                Text(
                                    text = variantSectionTitle.uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = scheme.labelFont,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    ),
                                    color = scheme.primary,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    when (selectedMenuThemeMode) {
                                        MenuThemeMode.GOOGLE_TV -> {
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_material_variant_tonal),
                                                subtitle = stringResource(R.string.settings_material_variant_tonal_desc),
                                                selected = selectedMaterialVariant == MaterialVariant.TONAL,
                                                onClick = {
                                                    pendingStep2FocusKey = "mat_TONAL"
                                                    parkOnStableOnboarding()
                                                    onMaterialVariantChange(MaterialVariant.TONAL)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("mat_TONAL")),
                                            )
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_material_variant_expressive),
                                                subtitle = stringResource(R.string.settings_material_variant_expressive_desc),
                                                selected = selectedMaterialVariant == MaterialVariant.EXPRESSIVE,
                                                onClick = {
                                                    pendingStep2FocusKey = "mat_EXPRESSIVE"
                                                    parkOnStableOnboarding()
                                                    onMaterialVariantChange(MaterialVariant.EXPRESSIVE)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("mat_EXPRESSIVE")),
                                            )
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_material_variant_oled),
                                                subtitle = stringResource(R.string.settings_material_variant_oled_desc),
                                                selected = selectedMaterialVariant == MaterialVariant.OLED,
                                                onClick = {
                                                    pendingStep2FocusKey = "mat_OLED"
                                                    parkOnStableOnboarding()
                                                    onMaterialVariantChange(MaterialVariant.OLED)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("mat_OLED")),
                                            )
                                        }
                                        MenuThemeMode.LIQUID_GLASS -> {
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_glass_variant_monochrome),
                                                subtitle = stringResource(R.string.settings_glass_variant_monochrome_desc),
                                                selected = selectedLiquidGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE,
                                                onClick = {
                                                    pendingStep2FocusKey = "glass_MONO"
                                                    parkOnStableOnboarding()
                                                    onLiquidGlassVariantChange(LiquidGlassVariant.MONOCHROME_ADAPTIVE)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("glass_MONO")),
                                            )
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_glass_variant_cristal),
                                                subtitle = stringResource(R.string.settings_glass_variant_cristal_desc),
                                                selected = selectedLiquidGlassVariant == LiquidGlassVariant.CLEAR_GLASS,
                                                onClick = {
                                                    pendingStep2FocusKey = "glass_CRI"
                                                    parkOnStableOnboarding()
                                                    onLiquidGlassVariantChange(LiquidGlassVariant.CLEAR_GLASS)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("glass_CRI")),
                                            )
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_glass_variant_prisma),
                                                subtitle = stringResource(R.string.settings_glass_variant_prisma_desc),
                                                selected = selectedLiquidGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL,
                                                onClick = {
                                                    pendingStep2FocusKey = "glass_PRI"
                                                    parkOnStableOnboarding()
                                                    onLiquidGlassVariantChange(LiquidGlassVariant.OBSIDIAN_ORIGINAL)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("glass_PRI")),
                                            )
                                        }
                                        MenuThemeMode.NOTHING_OS -> {
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_nothing_variant_dot),
                                                subtitle = stringResource(R.string.settings_nothing_variant_dot_desc),
                                                selected = selectedNothingVariant == NothingVariant.DOT,
                                                onClick = {
                                                    pendingStep2FocusKey = "nothing_DOT"
                                                    parkOnStableOnboarding()
                                                    onNothingVariantChange(NothingVariant.DOT)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("nothing_DOT")),
                                            )
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_nothing_variant_glyph),
                                                subtitle = stringResource(R.string.settings_nothing_variant_glyph_desc),
                                                selected = selectedNothingVariant == NothingVariant.GLYPH,
                                                onClick = {
                                                    pendingStep2FocusKey = "nothing_GLYPH"
                                                    parkOnStableOnboarding()
                                                    onNothingVariantChange(NothingVariant.GLYPH)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("nothing_GLYPH")),
                                            )
                                            OnboardingChoiceTile(
                                                title = stringResource(R.string.settings_nothing_variant_mono),
                                                subtitle = stringResource(R.string.settings_nothing_variant_mono_desc),
                                                selected = selectedNothingVariant == NothingVariant.MONO,
                                                onClick = {
                                                    pendingStep2FocusKey = "nothing_MONO"
                                                    parkOnStableOnboarding()
                                                    onNothingVariantChange(NothingVariant.MONO)
                                                },
                                                modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("nothing_MONO")),
                                            )
                                        }
                                    }
                                }

                                // Paleta de acento (so na variante dona) + iluminacao ao vivo
                                val showExpressivePalette = selectedMenuThemeMode == MenuThemeMode.GOOGLE_TV && selectedMaterialVariant == MaterialVariant.EXPRESSIVE
                                val showPrismaPalette = selectedMenuThemeMode == MenuThemeMode.LIQUID_GLASS && selectedLiquidGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL
                                val showGlyphPalette = selectedMenuThemeMode == MenuThemeMode.NOTHING_OS && selectedNothingVariant == NothingVariant.GLYPH
                                if (showExpressivePalette || showPrismaPalette || showGlyphPalette) {
                                    Text(
                                        text = stringResource(R.string.settings_accent_palette_title).uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                        ),
                                        color = scheme.primary,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        if (showExpressivePalette) {
                                            ExpressiveAccentPalette.entries.forEach { palette ->
                                                val lbl = when (palette) {
                                                    ExpressiveAccentPalette.PUREG -> stringResource(R.string.settings_expressive_palette_pureg)
                                                    ExpressiveAccentPalette.GLACIAL -> stringResource(R.string.settings_expressive_palette_glacial)
                                                    ExpressiveAccentPalette.CORAL -> stringResource(R.string.settings_expressive_palette_coral)
                                                }
                                                OnboardingChoiceTile(
                                                    title = lbl,
                                                    subtitle = "",
                                                    selected = selectedExpressiveAccentPalette == palette,
                                                    onClick = {
                                                        pendingStep2FocusKey = "exp_palette_${palette.storedValue}"
                                                        parkOnStableOnboarding()
                                                        onExpressiveAccentPaletteChange(palette)
                                                    },
                                                    modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("exp_palette_${palette.storedValue}")),
                                                )
                                            }
                                        }
                                        if (showPrismaPalette) {
                                            PrismaAccentPalette.entries.forEach { palette ->
                                                val lbl = when (palette) {
                                                    PrismaAccentPalette.AURORA_PG -> stringResource(R.string.settings_prisma_palette_aurora)
                                                    PrismaAccentPalette.ESMERALDA -> stringResource(R.string.settings_prisma_palette_esmeralda)
                                                    PrismaAccentPalette.OCASO -> stringResource(R.string.settings_prisma_palette_ocaso)
                                                }
                                                OnboardingChoiceTile(
                                                    title = lbl,
                                                    subtitle = "",
                                                    selected = selectedPrismaAccentPalette == palette,
                                                    onClick = {
                                                        pendingStep2FocusKey = "prisma_palette_${palette.storedValue}"
                                                        parkOnStableOnboarding()
                                                        onPrismaAccentPaletteChange(palette)
                                                    },
                                                    modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("prisma_palette_${palette.storedValue}")),
                                                )
                                            }
                                        }
                                        if (showGlyphPalette) {
                                            GlyphAccentPalette.entries.forEach { palette ->
                                                val lbl = when (palette) {
                                                    GlyphAccentPalette.CLASSICO -> stringResource(R.string.settings_glyph_palette_classico)
                                                    GlyphAccentPalette.CIANO_PUREG -> stringResource(R.string.settings_glyph_palette_ciano)
                                                    GlyphAccentPalette.CARMESIM -> stringResource(R.string.settings_glyph_palette_carmesim)
                                                }
                                                OnboardingChoiceTile(
                                                    title = lbl,
                                                    subtitle = "",
                                                    selected = selectedGlyphAccentPalette == palette,
                                                    onClick = {
                                                        pendingStep2FocusKey = "glyph_palette_${palette.storedValue}"
                                                        parkOnStableOnboarding()
                                                        onGlyphAccentPaletteChange(palette)
                                                    },
                                                    modifier = Modifier.weight(1f).focusRequester(step2FocusRequester("glyph_palette_${palette.storedValue}")),
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.settings_glass_day_night_title).uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = scheme.labelFont,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    ),
                                    color = scheme.primary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    GlassDayNightMode.entries.forEach { mode ->
                                        val lbl = when (mode) {
                                            GlassDayNightMode.AUTO -> stringResource(R.string.settings_glass_day_night_auto)
                                            GlassDayNightMode.DAY -> stringResource(R.string.settings_glass_day_night_day)
                                            GlassDayNightMode.NIGHT -> stringResource(R.string.settings_glass_day_night_night)
                                        }
                                        OnboardingChoiceTile(
                                            title = lbl,
                                            subtitle = if (mode == GlassDayNightMode.AUTO) stringResource(R.string.settings_auto_solar_note) else "",
                                            selected = selectedGlassDayNightMode == mode,
                                            onClick = {
                                                pendingStep2FocusKey = "daynight_${mode.storedValue}"
                                                parkOnStableOnboarding()
                                                onGlassDayNightModeChange(mode)
                                            },
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).focusRequester(step2FocusRequester("daynight_${mode.storedValue}"))
                                                .focusProperties { down = footerFocusRequester },
                                        )
                                    }
                                }
                            }

                            // Passo 3: Localidade (Escrever cidade com sugestões automáticas)
                            2 -> OnboardingChoiceTile(
                                title = stringResource(R.string.onboarding_city_type_btn),
                                subtitle = currentCityLabel,
                                selected = weatherState.cityName.isNotBlank(),
                                onClick = { showCityPicker = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(primaryFocusRequester)
                                    .focusRequester(bodyFirstFocusRequester)
                                    .focusProperties { down = footerFocusRequester; up = FocusRequester.Cancel },
                            )

                            // Passo 4: Botão Home via Acessibilidade oficial
                            3 -> OnboardingChoiceTile(
                                title = stringResource(R.string.onboarding_home_accessibility_btn),
                                subtitle = if (homeButtonConfig.isServiceEnabledInSystem) {
                                    stringResource(R.string.common_active)
                                } else {
                                    stringResource(R.string.onboarding_home_privacy_hint)
                                },
                                selected = homeButtonConfig.isServiceEnabledInSystem,
                                onClick = { showAccessibilityDisclosure = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(primaryFocusRequester)
                                    .focusRequester(bodyFirstFocusRequester)
                                    .focusProperties { down = footerFocusRequester; up = FocusRequester.Cancel },
                            )

                            // Passo 5: Teclas do Comando (Opcional com Saltar)
                            else -> Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.img_pureg_remote_real),
                                    contentDescription = stringResource(R.string.settings_remote_remap_title),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OnboardingChoiceTile(
                                        title = stringResource(R.string.onboarding_remote_configure_btn),
                                        subtitle = stringResource(R.string.onboarding_remote_configure_desc),
                                        selected = false,
                                        onClick = { showRemoteRemap = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(primaryFocusRequester)
                                            .focusRequester(bodyFirstFocusRequester)
                                            .focusProperties { up = FocusRequester.Cancel },
                                    )
                                    OnboardingChoiceTile(
                                        title = stringResource(R.string.onboarding_remote_skip_btn),
                                        subtitle = stringResource(R.string.onboarding_remote_skip_desc),
                                        selected = false,
                                        onClick = onComplete,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusProperties { down = footerFocusRequester },
                                    )
                                }
                            }
                        }
                    }

                    // Rodapé de navegação
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (step > 0) {
                            OnboardingFooterButton(
                                label = stringResource(R.string.onboarding_back),
                                primary = false,
                                onClick = { step -= 1 },
                                modifier = Modifier
                                    .focusRequester(footerFocusRequester)
                                    .focusProperties { up = bodyFirstFocusRequester; down = FocusRequester.Cancel },
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (OnboardingNavigationPolicy.shouldShowSkipButton(step)) {
                                OnboardingFooterButton(
                                    label = stringResource(R.string.onboarding_skip),
                                    primary = false,
                                    onClick = onComplete,
                                    modifier = Modifier
                                        .then(if (step == 0) Modifier.focusRequester(footerFocusRequester) else Modifier)
                                        .focusProperties { up = bodyFirstFocusRequester; down = FocusRequester.Cancel },
                                )
                            }
                            if (step == 4) {
                                OnboardingFooterButton(
                                    label = stringResource(R.string.onboarding_finish),
                                    primary = true,
                                    onClick = onComplete,
                                    modifier = Modifier.focusProperties { up = bodyFirstFocusRequester; down = FocusRequester.Cancel },
                                )
                            } else {
                                OnboardingFooterButton(
                                    label = stringResource(R.string.onboarding_next),
                                    primary = true,
                                    onClick = { step += 1 },
                                    modifier = Modifier.focusProperties { up = bodyFirstFocusRequester; down = FocusRequester.Cancel },
                                )
                            }
                        }
                    }
                }
            }

            // Camada da Micro-Abertura animada com o logótipo PG (saltável com qualquer tecla)
            AnimatedVisibility(
                visible = showMicroIntro,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(420)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                0.0f to Color(0xFF281247),
                                0.35f to Color(0xFF121A32),
                                0.75f to Color(0xFF090C11),
                            ),
                        )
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
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_pureg_pg_symbol),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(148.dp)
                                .scale(logoScale.value)
                                .alpha(logoAlpha.value),
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = Color.White,
                            modifier = Modifier.alpha(logoAlpha.value),
                        )
                        Box(
                            modifier = Modifier
                                .width(220.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color(0x22FFFFFF)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(barProgress.value.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(PureGTokens.BrandGradient),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLanguagePicker) {
        LanguageSelectorDialog(
            selectedLanguageTag = selectedLanguageTag,
            onSelectLanguage = { tag ->
                showLanguagePicker = false
                onLanguageChange(tag)
                step = 1
            },
            onDismiss = { showLanguagePicker = false },
        )
    }

    if (showCityPicker) {
        WeatherCityDialog(
            currentCity = weatherState.cityName,
            searchResults = dynamicWallpaper.citySearchResults,
            isSearching = dynamicWallpaper.isSearchingCities,
            searchError = dynamicWallpaper.citySearchError,
            onSearch = onDynamicWallpaperSearchCities,
            onSelectCity = { city ->
                showCityPicker = false
                onDynamicWallpaperSelectCity(city)
                step = 3
            },
            onClearCity = {
                showCityPicker = false
                onDynamicWallpaperClearCitySearch()
                onWeatherCityChange("")
            },
            onDismiss = { showCityPicker = false },
        )
    }

    if (showRemoteRemap) {
        RemoteRemapDialog(
            installedApps = installedApps,
            isAccessibilityEnabled = homeButtonConfig.isServiceEnabledInSystem,
            onOpenAccessibilitySettings = { showAccessibilityDisclosure = true },
            onDismiss = { showRemoteRemap = false },
            onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
        )
    }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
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
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.itemSelectedBg else scheme.itemNormalBg,
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = if (selected) scheme.itemSelectedText else scheme.onSurface,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(if (selected) scheme.selectedBorderWidth else 1.dp, if (selected) scheme.itemSelectedBorder else scheme.itemNormalBorder),
                shape = shape,
            ),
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = scheme.headlineFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp),
                color = if (selected) scheme.itemSelectedText else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Visible,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp, lineHeight = 16.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Visible,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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
            containerColor = if (primary) scheme.itemSelectedBg else scheme.itemNormalBg,
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = if (primary) scheme.itemSelectedText else scheme.onSurface,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(if (primary) scheme.selectedBorderWidth else 1.dp, if (primary) scheme.itemSelectedBorder else scheme.itemNormalBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
        )
    }
}
