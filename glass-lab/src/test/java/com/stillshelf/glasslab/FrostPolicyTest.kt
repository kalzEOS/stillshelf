package com.stillshelf.glasslab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrostPolicyTest {
    @Test fun minimumAndPreRenderEffectDevicesStayOpaqueEvenWithHardware() {
        for (api in listOf(24, 29, 30)) assertFalse(canRenderFrost(api, true, false, false, true))
    }

    @Test fun supportedHardwareCanFrostAtTheBoundaryAndOnRecentDevices() {
        for (api in listOf(31, 37)) assertTrue(canRenderFrost(api, true, false, false, true))
    }

    @Test fun userReductionAndPowerSaverIndependentlyOverrideCapableHardware() {
        assertFalse(canRenderFrost(37, true, true, false, true))
        assertFalse(canRenderFrost(37, true, false, true, true))
    }

    @Test fun sourceLossAndSoftwareCanvasCannotUseFrost() {
        assertFalse(canRenderFrost(37, true, false, false, false))
        assertFalse(canRenderFrost(37, false, false, false, true))
    }
}
