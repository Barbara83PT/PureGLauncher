package io.pureg.launcher.core.device

import androidx.compose.runtime.Immutable

/**
 * Classificação do fator de forma do dispositivo de destino.
 */
enum class DeviceFormFactor {
    TV,
    BOX,
}

/**
 * Controlo manual nas definições da launcher para sobrepor a deteção automática.
 */
enum class DeviceModeOverride {
    AUTO,
    FORCE_TV,
    FORCE_BOX,
}

/**
 * Sinais de hardware e sistema recolhidos para distinguir uma Smart TV de uma Android TV Box.
 */
@Immutable
data class DeviceDetectionSignals(
    val hasLiveTvFeature: Boolean,
    val hasHardwareTvInputs: Boolean,
    val hardwareInputCount: Int,
    val hasOemTvSystemPackage: Boolean,
    val matchedKnownBoxDevice: Boolean,
    val manufacturer: String,
    val model: String,
    val device: String,
)

/**
 * Estado efetivo de modo de dispositivo combinado com as preferências do utilizador.
 */
@Immutable
data class DeviceFormFactorState(
    val detected: DeviceFormFactor,
    val overrideMode: DeviceModeOverride,
    val tvShortcutsEnabled: Boolean,
    val signals: DeviceDetectionSignals,
) {
    val effectiveFormFactor: DeviceFormFactor
        get() = when (overrideMode) {
            DeviceModeOverride.AUTO -> detected
            DeviceModeOverride.FORCE_TV -> DeviceFormFactor.TV
            DeviceModeOverride.FORCE_BOX -> DeviceFormFactor.BOX
        }

    val showTvHardwareShortcuts: Boolean
        get() = effectiveFormFactor == DeviceFormFactor.TV && tvShortcutsEnabled
}
