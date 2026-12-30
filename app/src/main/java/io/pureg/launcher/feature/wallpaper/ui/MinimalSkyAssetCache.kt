package io.pureg.launcher.feature.wallpaper.ui

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 10 chapas fotográficas mãe (`1920×1080` WebP RGB, sem nuvens) para o ciclo contínuo de 24 horas.
 */
internal enum class SkyPhaseAsset(val assetPath: String) {
    NIGHT("minimal_sky/sky_01_noite.webp"),
    ALVORADA("minimal_sky/sky_01b_alvorada.webp"),
    DAWN("minimal_sky/sky_02_amanhecer.webp"),
    EARLY_MORNING("minimal_sky/sky_02b_manha_cedo.webp"),
    MORNING("minimal_sky/sky_03_manha.webp"),
    MIDDAY("minimal_sky/sky_04_dia_meio_dia.webp"),
    AFTERNOON("minimal_sky/sky_05_tarde.webp"),
    LATE_AFTERNOON("minimal_sky/sky_05b_fim_de_tarde.webp"),
    SUNSET("minimal_sky/sky_06_por_do_sol.webp"),
    CREPUSCULO("minimal_sky/sky_06b_crepusculo.webp"),
}

/**
 * 2 sprites solares fotográficos (`1024×1024` WebP RGB em fundo preto para `BlendMode.Screen`).
 */
internal enum class SunSpriteAsset(val assetPath: String) {
    DAY("minimal_sky/sprite_01_sun_day.webp"),
    GOLDEN("minimal_sky/sprite_02_sun_golden.webp"),
}

/**
 * 7 sprites reais de fases lunares (`1024×1024` WebP RGB normalizados à escala 1.0 com diâmetro
 * consistente ~779 px em fundo `#000000` puro). A Lua Nova (`phaseIndex == 0`) é ocultada.
 */
internal enum class MoonPhaseSprite(
    val phaseIndex: Int,
    val assetPath: String,
    val haloXFraction: Float,
    val haloScale: Float,
) {
    WAXING_CRESCENT(1, "minimal_sky/sprite_06_moon_waxing_crescent.webp", 0.66f, 0.65f),
    FIRST_QUARTER(2, "minimal_sky/sprite_05_moon_first_quarter.webp", 0.60f, 0.78f),
    WAXING_GIBBOUS(3, "minimal_sky/sprite_04_moon_waxing_gibbous.webp", 0.55f, 0.90f),
    FULL(4, "minimal_sky/sprite_03_moon_full.webp", 0.50f, 1.00f),
    WANING_GIBBOUS(5, "minimal_sky/sprite_08_moon_waning_gibbous.webp", 0.45f, 0.90f),
    LAST_QUARTER(6, "minimal_sky/sprite_09_moon_last_quarter.webp", 0.40f, 0.78f),
    WANING_CRESCENT(7, "minimal_sky/sprite_07_moon_waning_crescent.webp", 0.34f, 0.65f),
    ;

    companion object {
        /** Fração do raio do disco lunar face à largura do sprite `1024×1024` (~389 / 1024). */
        const val NORMALIZED_DISC_RADIUS_FRACTION: Float = 389f / 1024f

        fun fromPhaseIndex(phaseIndex: Int): MoonPhaseSprite? {
            val normalized = ((phaseIndex % 8) + 8) % 8
            if (normalized == 0) return null // Lua Nova oculta
            return entries.firstOrNull { it.phaseIndex == normalized }
        }

        fun fromPhaseFraction(phaseFraction: Float): MoonPhaseSprite? {
            val wrapped = ((phaseFraction % 1f) + 1f) % 1f
            val index = ((wrapped * 8f) + 0.5f).toInt() % 8
            return fromPhaseIndex(index)
        }
    }
}

/**
 * 6 máscaras meteorológicas fotográficas com canal *alpha* real (`RGBA` WebP):
 * - 4 overlays 16:9 (`1920×1080`): neblina baixa, nuvens de topo, véu nublado/tempestade, relâmpago;
 * - 2 texturas contínuas (`1024×1024`): chuva e neve em *tiling* parallax (apenas perfil Animado).
 */
internal enum class WeatherOverlayAsset(
    val assetPath: String,
    val isFullScreen16x9: Boolean,
) {
    LOW_MIST("minimal_sky/pack_05_low_mist.webp", isFullScreen16x9 = true),
    UPPER_CLOUDS("minimal_sky/pack_06_upper_clouds.webp", isFullScreen16x9 = true),
    STORM_CANOPY("minimal_sky/pack_07_storm_canopy.webp", isFullScreen16x9 = true),
    FORKED_LIGHTNING("minimal_sky/pack_08_forked_lightning.webp", isFullScreen16x9 = true),
    RAIN_CURTAINS("minimal_sky/pack_rain_curtains.webp", isFullScreen16x9 = false),
    WINTER_SNOW_SKY("minimal_sky/pack_winter_snow_sky.webp", isFullScreen16x9 = false),
}

/**
 * Perfil de descodificação fotográfica por capacidade de RAM.
 */
internal enum class SkyDecodeTier(
    val isStaticOptimized: Boolean,
    val skyTargetWidth: Int,
    val skyTargetHeight: Int,
    val preferRgb565ForOpaque: Boolean,
    val maxCacheBytes: Long,
) {
    /**
     * Dispositivos <= 2 GB RAM ou modo Estático:
     * downscale automático em memória dos assets 16:9 para `1280×720` (`RGB_565` nos opacos,
     * `ARGB_8888` nos RGBA) e sprites `1024×1024` a `512×512`, com limite LRU restrito (18 MB).
     */
    STATIC_720P_RGB565(
        isStaticOptimized = true,
        skyTargetWidth = 1280,
        skyTargetHeight = 720,
        preferRgb565ForOpaque = true,
        maxCacheBytes = 18L * 1024L * 1024L,
    ),

    /**
     * Dispositivos > 2 GB RAM ou modo Animado:
     * descodificação nativa Full HD `1920×1080` (`ARGB_8888`) para preservar nitidez e degradês
     * suaves sem banding, com limite LRU controlado (80 MB).
     */
    ANIMATED_1080P(
        isStaticOptimized = false,
        skyTargetWidth = 1920,
        skyTargetHeight = 1080,
        preferRgb565ForOpaque = false,
        maxCacheBytes = 80L * 1024L * 1024L,
    ),
    ;

    val preferRgb565: Boolean
        get() = preferRgb565ForOpaque
}

internal data class LoadedMoonBitmap(
    val image: ImageBitmap,
    val haloXFraction: Float = 0.50f,
    val haloScale: Float = 1.00f,
)

/**
 * Conjunto mínimo de bitmaps ativos para o Modo A (Céu Dinâmico 10 Fases).
 */
internal data class ActiveMinimalSkyBitmaps(
    val primarySkyAsset: SkyPhaseAsset? = null,
    val secondarySkyAsset: SkyPhaseAsset? = null,
    val primarySky: ImageBitmap? = null,
    val secondarySky: ImageBitmap? = null,
    val sunDay: ImageBitmap? = null,
    val sunGolden: ImageBitmap? = null,
    val moon: LoadedMoonBitmap? = null,
    val upperClouds: ImageBitmap? = null,
    val stormCanopy: ImageBitmap? = null,
    val lowMist: ImageBitmap? = null,
    val forkedLightning: ImageBitmap? = null,
    val rainCurtains: ImageBitmap? = null,
    val winterSnow: ImageBitmap? = null,
    val tier: SkyDecodeTier = SkyDecodeTier.ANIMATED_1080P,
)

/**
 * Conjunto mínimo de overlays fotográficos ativos para o Modo B (Foto Personalizada).
 */
internal data class ActiveCustomPhotoOverlays(
    val upperClouds: ImageBitmap? = null,
    val stormCanopy: ImageBitmap? = null,
    val lowMist: ImageBitmap? = null,
    val forkedLightning: ImageBitmap? = null,
    val rainCurtains: ImageBitmap? = null,
    val winterSnow: ImageBitmap? = null,
    val tier: SkyDecodeTier = SkyDecodeTier.ANIMATED_1080P,
)

internal fun shouldPrioritizePrimarySkyColdStart(
    tier: SkyDecodeTier,
    hasLoadedPrimarySky: Boolean,
    hasAdditionalAssetsToLoad: Boolean,
): Boolean = tier.isStaticOptimized && !hasLoadedPrimarySky && hasAdditionalAssetsToLoad

/**
 * Cache LRU em memória para os 25 assets fotográficos em `assets/minimal_sky/`.
 *
 * - Descodifica `.webp` exclusivamente em `Dispatchers.IO`;
 * - Em [SkyDecodeTier.ANIMATED_1080P] (> 2 GB RAM): descodifica os 14 assets 16:9 em `1920×1080`
 *   nativo `ARGB_8888` (sem banding) e mantém orçamento LRU seguro;
 * - Em [SkyDecodeTier.STATIC_720P_RGB565] (<= 2 GB RAM): aplica *downscale* automático apenas em
 *   memória (`1920×1080 -> 1280×720` via `inDensity=3 / inTargetDensity=2`; `1024×1024 -> 512×512`
 *   via `inSampleSize=2`), usando `RGB_565` apenas em assets opacos e preservando `ARGB_8888` em
 *   todos os overlays RGBA;
 * - Poda entradas fora do limite LRU e liberta tudo em [onTrimMemory] sem chamar `Bitmap.recycle()`
 *   para evitar *race conditions* com a RenderThread.
 */
internal object MinimalSkyAssetCache {

    private data class CacheKey(
        val assetPath: String,
        val tier: SkyDecodeTier,
        val hasAlpha: Boolean,
        val isFullScreen16x9: Boolean,
        val downscaleForLowRam: Boolean = false,
    )

    private data class CacheEntry(
        val bitmap: ImageBitmap,
        val byteCount: Long,
    )

    private val cacheLock = Any()
    private val cache = LinkedHashMap<CacheKey, CacheEntry>(16, 0.75f, true)
    private var currentBytes: Long = 0L

    @Volatile
    private var lastTier: SkyDecodeTier? = null

    /**
     * Descodifica apenas a chapa base do céu ([primarySky]) no arranque a frio em boxes `<= 2 GB`
     * para publicar o primeiro frame fotográfico antes de descodificar os overlays secundários.
     */
    suspend fun loadPrimarySkyOnly(
        context: Context,
        tier: SkyDecodeTier,
        primarySky: SkyPhaseAsset,
        downscaleForLowRam: Boolean = false,
    ): ImageBitmap? {
        val key = CacheKey(
            assetPath = primarySky.assetPath,
            tier = tier,
            hasAlpha = false,
            isFullScreen16x9 = true,
            downscaleForLowRam = downscaleForLowRam,
        )
        return getOrDecode(context.applicationContext, key)
    }

    /**
     * Descodificação descartável e isolada para consumidores estáticos (ex.: `PureGDreamService`),
     * sem inserir nem invalidar a cache LRU partilhada do Launcher. O chamador é responsável por
     * libertar o [Bitmap] após o compor.
     */
    internal fun decodeDisposableAssetBitmap(
        context: Context,
        assetPath: String,
        tier: SkyDecodeTier,
        hasAlpha: Boolean,
        isFullScreen16x9: Boolean,
    ): Bitmap? = decodeRawAssetBitmap(
        context = context.applicationContext,
        assetPath = assetPath,
        tier = tier,
        hasAlpha = hasAlpha,
        isFullScreen16x9 = isFullScreen16x9,
    )

    suspend fun loadActiveSet(
        context: Context,
        tier: SkyDecodeTier,
        primarySky: SkyPhaseAsset,
        secondarySky: SkyPhaseAsset?,
        needSunDay: Boolean,
        needSunGolden: Boolean,
        moonPhase: MoonPhaseSprite?,
        needUpperClouds: Boolean,
        needStormCanopy: Boolean,
        needLowMist: Boolean,
        needLightning: Boolean,
        needRainCurtains: Boolean,
        needWinterSnow: Boolean,
        downscaleForLowRam: Boolean = false,
    ): ActiveMinimalSkyBitmaps {
        val appContext = context.applicationContext
        val pinnedKeys = HashSet<CacheKey>(12)

        fun pin(
            path: String,
            hasAlpha: Boolean,
            isFullScreen16x9: Boolean,
        ): CacheKey = CacheKey(path, tier, hasAlpha, isFullScreen16x9, downscaleForLowRam)
            .also { pinnedKeys.add(it) }

        val primaryKey = pin(primarySky.assetPath, hasAlpha = false, isFullScreen16x9 = true)
        val secondaryKey = secondarySky?.takeIf { it != primarySky }
            ?.let { pin(it.assetPath, hasAlpha = false, isFullScreen16x9 = true) }
        val sunDayKey = if (needSunDay) {
            pin(SunSpriteAsset.DAY.assetPath, hasAlpha = false, isFullScreen16x9 = false)
        } else {
            null
        }
        val sunGoldenKey = if (needSunGolden) {
            pin(SunSpriteAsset.GOLDEN.assetPath, hasAlpha = false, isFullScreen16x9 = false)
        } else {
            null
        }
        val moonKey = moonPhase?.let { pin(it.assetPath, hasAlpha = false, isFullScreen16x9 = false) }
        val upperCloudsKey = if (needUpperClouds) {
            pin(WeatherOverlayAsset.UPPER_CLOUDS.assetPath, hasAlpha = true, isFullScreen16x9 = true)
        } else {
            null
        }
        val stormCanopyKey = if (needStormCanopy) {
            pin(WeatherOverlayAsset.STORM_CANOPY.assetPath, hasAlpha = true, isFullScreen16x9 = true)
        } else {
            null
        }
        val lowMistKey = if (needLowMist) {
            pin(WeatherOverlayAsset.LOW_MIST.assetPath, hasAlpha = true, isFullScreen16x9 = true)
        } else {
            null
        }
        val lightningKey = if (needLightning) {
            pin(WeatherOverlayAsset.FORKED_LIGHTNING.assetPath, hasAlpha = true, isFullScreen16x9 = true)
        } else {
            null
        }
        val rainKey = if (needRainCurtains) {
            pin(WeatherOverlayAsset.RAIN_CURTAINS.assetPath, hasAlpha = true, isFullScreen16x9 = false)
        } else {
            null
        }
        val snowKey = if (needWinterSnow) {
            pin(WeatherOverlayAsset.WINTER_SNOW_SKY.assetPath, hasAlpha = true, isFullScreen16x9 = false)
        } else {
            null
        }

        val primaryBmp = getOrDecode(appContext, primaryKey)
        val secondaryBmp = secondaryKey?.let { getOrDecode(appContext, it) }
        val sunDayBmp = sunDayKey?.let { getOrDecode(appContext, it) }
        val sunGoldenBmp = sunGoldenKey?.let { getOrDecode(appContext, it) }
        val moonBmp = moonKey?.let { getOrDecode(appContext, it) }
        val upperCloudsBmp = upperCloudsKey?.let { getOrDecode(appContext, it) }
        val stormCanopyBmp = stormCanopyKey?.let { getOrDecode(appContext, it) }
        val lowMistBmp = lowMistKey?.let { getOrDecode(appContext, it) }
        val lightningBmp = lightningKey?.let { getOrDecode(appContext, it) }
        val rainBmp = rainKey?.let { getOrDecode(appContext, it) }
        val snowBmp = snowKey?.let { getOrDecode(appContext, it) }

        enforceBudget(
            tier = tier,
            pinnedKeys = pinnedKeys,
            strictPruneOutsidePinned = tier.isStaticOptimized || downscaleForLowRam,
            maxBytesOverride = if (downscaleForLowRam) SkyDecodeTier.STATIC_720P_RGB565.maxCacheBytes else null,
        )

        return ActiveMinimalSkyBitmaps(
            primarySkyAsset = primarySky,
            secondarySkyAsset = secondarySky?.takeIf { it != primarySky },
            primarySky = primaryBmp,
            secondarySky = secondaryBmp,
            sunDay = sunDayBmp,
            sunGolden = sunGoldenBmp,
            moon = if (moonPhase != null && moonBmp != null) {
                LoadedMoonBitmap(
                    image = moonBmp,
                    haloXFraction = moonPhase.haloXFraction,
                    haloScale = moonPhase.haloScale,
                )
            } else {
                null
            },
            upperClouds = upperCloudsBmp,
            stormCanopy = stormCanopyBmp,
            lowMist = lowMistBmp,
            forkedLightning = lightningBmp,
            rainCurtains = rainBmp,
            winterSnow = snowBmp,
            tier = tier,
        )
    }

    suspend fun loadCustomPhotoOverlays(
        context: Context,
        tier: SkyDecodeTier,
        needUpperClouds: Boolean,
        needStormCanopy: Boolean,
        needLowMist: Boolean,
        needLightning: Boolean,
        needRainCurtains: Boolean,
        needWinterSnow: Boolean,
    ): ActiveCustomPhotoOverlays {
        val appContext = context.applicationContext
        val pinnedKeys = HashSet<CacheKey>(6)

        fun pinOverlay(asset: WeatherOverlayAsset): CacheKey =
            CacheKey(asset.assetPath, tier, hasAlpha = true, isFullScreen16x9 = asset.isFullScreen16x9)
                .also { pinnedKeys.add(it) }

        val upperCloudsKey = if (needUpperClouds) pinOverlay(WeatherOverlayAsset.UPPER_CLOUDS) else null
        val stormCanopyKey = if (needStormCanopy) pinOverlay(WeatherOverlayAsset.STORM_CANOPY) else null
        val lowMistKey = if (needLowMist) pinOverlay(WeatherOverlayAsset.LOW_MIST) else null
        val lightningKey = if (needLightning) pinOverlay(WeatherOverlayAsset.FORKED_LIGHTNING) else null
        val rainKey = if (needRainCurtains) pinOverlay(WeatherOverlayAsset.RAIN_CURTAINS) else null
        val snowKey = if (needWinterSnow) pinOverlay(WeatherOverlayAsset.WINTER_SNOW_SKY) else null

        val upperCloudsBmp = upperCloudsKey?.let { getOrDecode(appContext, it) }
        val stormCanopyBmp = stormCanopyKey?.let { getOrDecode(appContext, it) }
        val lowMistBmp = lowMistKey?.let { getOrDecode(appContext, it) }
        val lightningBmp = lightningKey?.let { getOrDecode(appContext, it) }
        val rainBmp = rainKey?.let { getOrDecode(appContext, it) }
        val snowBmp = snowKey?.let { getOrDecode(appContext, it) }

        enforceBudget(tier = tier, pinnedKeys = pinnedKeys, strictPruneOutsidePinned = true)

        return ActiveCustomPhotoOverlays(
            upperClouds = upperCloudsBmp,
            stormCanopy = stormCanopyBmp,
            lowMist = lowMistBmp,
            forkedLightning = lightningBmp,
            rainCurtains = rainBmp,
            winterSnow = snowBmp,
            tier = tier,
        )
    }

    private suspend fun getOrDecode(
        context: Context,
        key: CacheKey,
    ): ImageBitmap? {
        synchronized(cacheLock) {
            cache[key]?.let { return it.bitmap }
        }
        val decoded = withContext(Dispatchers.IO) {
            decodeAssetBitmap(
                context = context,
                assetPath = key.assetPath,
                tier = key.tier,
                hasAlpha = key.hasAlpha,
                isFullScreen16x9 = key.isFullScreen16x9,
                downscaleForLowRam = key.downscaleForLowRam,
            )
        } ?: return null

        return synchronized(cacheLock) {
            val existing = cache[key]
            if (existing != null) {
                existing.bitmap
            } else {
                cache[key] = decoded
                currentBytes += decoded.byteCount
                decoded.bitmap
            }
        }
    }

    private fun enforceBudget(
        tier: SkyDecodeTier,
        pinnedKeys: Set<CacheKey>,
        strictPruneOutsidePinned: Boolean,
        maxBytesOverride: Long? = null,
    ) {
        val maxBytes = maxBytesOverride ?: tier.maxCacheBytes
        synchronized(cacheLock) {
            if (lastTier != null && lastTier != tier) {
                val iter = cache.entries.iterator()
                while (iter.hasNext()) {
                    val entry = iter.next()
                    if (entry.key.tier != tier) {
                        currentBytes = (currentBytes - entry.value.byteCount).coerceAtLeast(0L)
                        iter.remove()
                    }
                }
            }
            lastTier = tier

            if (strictPruneOutsidePinned) {
                val iter = cache.entries.iterator()
                while (iter.hasNext()) {
                    val entry = iter.next()
                    if (entry.key !in pinnedKeys) {
                        currentBytes = (currentBytes - entry.value.byteCount).coerceAtLeast(0L)
                        iter.remove()
                    }
                }
            }

            if (currentBytes > maxBytes) {
                val iter = cache.entries.iterator()
                while (iter.hasNext() && currentBytes > maxBytes) {
                    val entry = iter.next()
                    if (entry.key !in pinnedKeys) {
                        currentBytes = (currentBytes - entry.value.byteCount).coerceAtLeast(0L)
                        iter.remove()
                    }
                }
            }
        }
    }

    private fun decodeRawAssetBitmap(
        context: Context,
        assetPath: String,
        tier: SkyDecodeTier,
        hasAlpha: Boolean,
        isFullScreen16x9: Boolean,
        downscaleForLowRam: Boolean = false,
    ): Bitmap? = runCatching {
        val useLowRamDecode = tier.isStaticOptimized || downscaleForLowRam
        val options = BitmapFactory.Options().apply {
            // Preserva sempre ARGB_8888 em overlays com canal alpha; usa RGB_565 apenas em opacos <= 2 GB
            inPreferredConfig = if (!hasAlpha && (tier.preferRgb565ForOpaque || downscaleForLowRam)) {
                Bitmap.Config.RGB_565
            } else {
                Bitmap.Config.ARGB_8888
            }
            if (useLowRamDecode) {
                if (isFullScreen16x9) {
                    // Downscale nativo em memória: 1920×1080 -> 1280×720 (2/3) sem alocar 1080p intermédio
                    inScaled = true
                    inDensity = 3
                    inTargetDensity = 2
                } else {
                    // Sprites/tiles quadrados 1024×1024 -> 512×512 em memória
                    inScaled = false
                    inSampleSize = 2
                }
            } else {
                // > 2 GB RAM: 1920×1080 e 1024×1024 nativos sem perda de nitidez
                inScaled = false
                inSampleSize = 1
            }
        }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    }.getOrNull()

    private fun decodeAssetBitmap(
        context: Context,
        assetPath: String,
        tier: SkyDecodeTier,
        hasAlpha: Boolean,
        isFullScreen16x9: Boolean,
        downscaleForLowRam: Boolean = false,
    ): CacheEntry? = runCatching {
        val bitmap = decodeRawAssetBitmap(
            context = context,
            assetPath = assetPath,
            tier = tier,
            hasAlpha = hasAlpha,
            isFullScreen16x9 = isFullScreen16x9,
            downscaleForLowRam = downscaleForLowRam,
        ) ?: return null
        val bytes = bitmap.allocationByteCount.toLong().coerceAtLeast(0L)
        bitmap.prepareToDraw()
        CacheEntry(bitmap = bitmap.asImageBitmap(), byteCount = bytes)
    }.getOrNull()

    /**
     * Liberta a cache de bitmaps em eventos de pressão de memória do sistema.
     * Não chama `Bitmap.recycle()` diretamente para evitar race conditions com a RenderThread.
     */
    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            clear()
        }
    }

    fun clear() {
        synchronized(cacheLock) {
            cache.clear()
            currentBytes = 0L
            lastTier = null
        }
    }
}
