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
    fun `override manual e toggle controlam exibicao dos atalhos de hardware da TV`() {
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

        val autoBox = DeviceFormFactorState(
            detected = DeviceFormFactor.BOX,
            overrideMode = DeviceModeOverride.AUTO,
            tvShortcutsEnabled = true,
            signals = baseSignals,
        )
        assertEquals(DeviceFormFactor.BOX, autoBox.effectiveFormFactor)
        assertFalse(autoBox.showTvHardwareShortcuts)

        val forcedTv = autoBox.copy(overrideMode = DeviceModeOverride.FORCE_TV)
        assertEquals(DeviceFormFactor.TV, forcedTv.effectiveFormFactor)
        assertTrue(forcedTv.showTvHardwareShortcuts)

        val forcedTvHiddenShortcuts = forcedTv.copy(tvShortcutsEnabled = false)
        assertFalse(forcedTvHiddenShortcuts.showTvHardwareShortcuts)

        val forcedBox = DeviceFormFactorState(
            detected = DeviceFormFactor.TV,
            overrideMode = DeviceModeOverride.FORCE_BOX,
            tvShortcutsEnabled = true,
            signals = baseSignals,
        )
        assertEquals(DeviceFormFactor.BOX, forcedBox.effectiveFormFactor)
        assertFalse(forcedBox.showTvHardwareShortcuts)
    }
}
