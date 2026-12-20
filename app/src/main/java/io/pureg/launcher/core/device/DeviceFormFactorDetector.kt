package io.pureg.launcher.core.device

import android.content.Context
import android.content.pm.PackageManager
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Deteta automaticamente se o equipamento é uma Smart TV com entradas/sintonizador
 * ou uma Android TV Box, evitando falsos positivos comuns em boxes com Live TV virtual.
 */
class DeviceFormFactorDetector(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var cachedDetection: Pair<DeviceFormFactor, DeviceDetectionSignals>? = null

    fun collectSignals(knownPackageNames: Collection<String>? = null): DeviceDetectionSignals {
        val packageManager = appContext.packageManager
        val hasLiveTvFeature = packageManager.hasSystemFeature(PackageManager.FEATURE_LIVE_TV)
        val hardwareInputs = countPhysicalTvInputs()
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        val device = Build.DEVICE.orEmpty()
        val product = Build.PRODUCT.orEmpty()
        val matchedKnownBox = isKnownBoxDevice(device, model, product)
        val hasOemTvPackage = if (hasLiveTvFeature && hardwareInputs == 0 && !matchedKnownBox) {
            hasAnyOemTvSystemPackage(packageManager, knownPackageNames)
        } else {
            false
        }

        return DeviceDetectionSignals(
            hasLiveTvFeature = hasLiveTvFeature,
            hasHardwareTvInputs = hardwareInputs > 0,
            hardwareInputCount = hardwareInputs,
            hasOemTvSystemPackage = hasOemTvPackage,
            matchedKnownBoxDevice = matchedKnownBox,
            manufacturer = manufacturer,
            model = model,
            device = device,
        )
    }

    fun detectFormFactor(
        knownPackageNames: Collection<String>? = null,
    ): Pair<DeviceFormFactor, DeviceDetectionSignals> {
        cachedDetection?.let { return it }
        val signals = collectSignals(knownPackageNames = knownPackageNames)
        return (classify(signals) to signals).also { cachedDetection = it }
    }

    suspend fun detectFormFactorAsync(
        knownPackageNames: Collection<String>? = null,
    ): Pair<DeviceFormFactor, DeviceDetectionSignals> {
        return withContext(Dispatchers.IO) {
            detectFormFactor(knownPackageNames = knownPackageNames)
        }
    }

    private fun countPhysicalTvInputs(): Int {
        return try {
            val tvInputManager =
                appContext.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
                    ?: return 0
            tvInputManager.tvInputList.count { input ->
                isPhysicalHardwareInput(input)
            }
        } catch (_: SecurityException) {
            0
        } catch (_: RuntimeException) {
            0
        }
    }

    private fun isPhysicalHardwareInput(input: TvInputInfo): Boolean {
        return when (input.type) {
            TvInputInfo.TYPE_TUNER,
            TvInputInfo.TYPE_HDMI,
            TvInputInfo.TYPE_COMPONENT,
            TvInputInfo.TYPE_COMPOSITE,
            TvInputInfo.TYPE_SVIDEO,
            TvInputInfo.TYPE_SCART,
            TvInputInfo.TYPE_DVI,
            TvInputInfo.TYPE_VGA,
            TvInputInfo.TYPE_DISPLAY_PORT -> !input.isHidden(appContext)
            else -> false
        }
    }

    private fun hasAnyOemTvSystemPackage(
        packageManager: PackageManager,
        knownPackageNames: Collection<String>? = null,
    ): Boolean {
        if (!knownPackageNames.isNullOrEmpty()) {
            return knownPackageNames.any { packageName ->
                OEM_TV_PACKAGE_PREFIXES.any { prefix -> packageName.startsWith(prefix) }
            }
        }
        return try {
            val installedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(0)
            }
            installedApps.any { appInfo ->
                val packageName = appInfo.packageName
                OEM_TV_PACKAGE_PREFIXES.any { prefix -> packageName.startsWith(prefix) }
            }
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    companion object {
        private val OEM_TV_PACKAGE_PREFIXES = listOf(
            "com.sony.dtv.",
            "org.droidtv.",
            "com.tcl.tv.",
            "com.hisense.tv.",
            "com.mitv.tvhome",
            "com.mediatek.wwtv.tvcenter",
            "com.realtek.tv",
            "com.amlogic.tvinput",
        )

        private val KNOWN_BOX_IDENTIFIERS = listOf(
            "sabrina",   // Chromecast com Google TV (4K)
            "boreal",    // Chromecast com Google TV (HD)
            "darcy",     // NVIDIA Shield TV
            "mdarcy",    // NVIDIA Shield TV Pro
            "foster",    // NVIDIA Shield TV (2015/2017)
            "sif",       // NVIDIA Shield TV (cilindro)
            "mibox",     // Xiaomi Mi Box
            "once",      // Xiaomi Mi Box S
            "aquaman",   // Xiaomi TV Box S 2nd Gen
            "onn",       // Walmart Onn Google TV Box
            "dopinder",  // ADT-3 / boxes baseadas em referência
            "homatics",  // Boxes Homatics
            "wade",      // Dynalink / SEI boxes
            "yukon",     // Boxes Google TV genéricas conhecidas
        )

        /**
         * Classificação determinística separada para permitir validação rigorosa em testes unitários.
         */
        fun classify(signals: DeviceDetectionSignals): DeviceFormFactor {
            if (signals.hasHardwareTvInputs) {
                return DeviceFormFactor.TV
            }
            if (signals.matchedKnownBoxDevice) {
                return DeviceFormFactor.BOX
            }
            if (signals.hasLiveTvFeature && signals.hasOemTvSystemPackage) {
                return DeviceFormFactor.TV
            }
            return DeviceFormFactor.BOX
        }

        internal fun isKnownBoxDevice(device: String, model: String, product: String): Boolean {
            val combined = "${device.lowercase()} ${model.lowercase()} ${product.lowercase()}"
            return KNOWN_BOX_IDENTIFIERS.any { identifier -> combined.contains(identifier) }
        }
    }
}
