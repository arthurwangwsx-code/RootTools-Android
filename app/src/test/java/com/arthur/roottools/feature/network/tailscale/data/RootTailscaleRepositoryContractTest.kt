package com.arthur.roottools.feature.network.tailscale.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootTailscaleRepositoryContractTest {
    @Test
    fun connectivityDumpIsParsedInKotlinInsteadOfBroadShellGreps() {
        assertEquals("dumpsys connectivity 2>/dev/null", RootTailscaleRepository.VPN_PROBE_COMMAND)
        assertFalse(RootTailscaleRepository.PROBE_COMMAND.contains("TRANSPORT_VPN"))
        assertFalse(RootTailscaleRepository.PROBE_COMMAND.contains("VPN CONNECTED"))
        assertTrue(RootTailscaleRepository.PROBE_COMMAND.contains("ADB_5555"))
    }
}
