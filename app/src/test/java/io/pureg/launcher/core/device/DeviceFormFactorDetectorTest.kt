package io.pureg.launcher.core.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceFormFactorDetectorTest {

    @Test
    fun `smart tv com entradas fisicas HDMI ou sintonizador e classificada como TV`() {
        val signals = DeviceDetectionSignals(
            hasLiveTvFeature = true,
            hasHardwareTvInputs = true,
            hardwareInputCount = 3,
            hasOemTvSystemPackage = true,
            matchedKnownBoxDevice = false,
            manufacturer = "Sony",
            model = "BRAVIA 4K",
            device = "bravia",
        )

        assertEquals(DeviceFormFactor.TV, DeviceFormFactorDetector.classify(signals))
    }

    @Test
    fun `box conhecida com FEATURE_LIVE_TV virtual mas sem entradas fisicas e classificada como BOX`() {
        val signals = DeviceDetectionSignals(
            hasLiveTvFeature = true,
            hasHardwareTvInputs = false,
            hardwareInputCount = 0,
            hasOemTvSystemPackage = false,
            matchedKnownBoxDevice = true,
            manufacturer = "Google",
            model = "Chromecast",
            device = "sabrina",
        )

        assertEquals(DeviceFormFactor.BOX, DeviceFormFactorDetector.classify(signals))
        assertTrue(DeviceFormFactorDetector.isKnownBoxDevice("sabrina", "Chromecast", "sabrina"))
    }

    @Test
    fun `box generica sem entradas fisicas nem pacote OEM de TV e classificada como BOX`() {
        val signals = DeviceDetectionSignals(
            hasLiveTvFeature = true,
            hasHardwareTvInputs = false,
            hardwareInputCount = 0,
            hasOemTvSystemPackage = false,
            matchedKnownBoxDevice = false,
            manufacturer = "Generic",
            model = "TVBox-X4",
            device = "x4",
        )

        assertEquals(DeviceFormFactor.BOX, DeviceFormFactorDetector.classify(signals))
    }

    @Test
    fun `deteccao automatica define o fator de forma sem override`() {
        val baseSignals = DeviceDetectionSignals(
            hasLiveTvFeature = true,
            hasHardwareTvInputs = false,
            hardwareInputCount = 0,
            hasOemTvSystemPackage = false,
            matchedKnownBoxDevice = true,
            manufacturer = "Google",
            model = "Chromecast",
            device = "sabrina",
        )

        val box = DeviceFormFactorState(
            detected = DeviceFormFactor.BOX,
            signals = baseSignals,
        )
        assertEquals(DeviceFormFactor.BOX, box.effectiveFormFactor)

        val tv = DeviceFormFactorState(
            detected = DeviceFormFactor.TV,
            signals = baseSignals,
        )
        assertEquals(DeviceFormFactor.TV, tv.effectiveFormFactor)
    }
}
