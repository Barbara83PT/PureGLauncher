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
    val signals: DeviceDetectionSignals,
) {
    val effectiveFormFactor: DeviceFormFactor
        get() = detected
}
