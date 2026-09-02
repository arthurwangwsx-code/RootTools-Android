package com.arthur.roottools.feature.network.tailscale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootTailscaleDetailSanitizerTest {
    @Test
    fun redactsOfficialLoginCapabilityUrl() {
        val sanitized = RootTailscaleDetailSanitizer.sanitize(
            "Log in at: https://login.tailscale.com/a/abc_DEF-123\nBackendState=NeedsLogin",
        )

        assertFalse(sanitized.orEmpty().contains("abc_DEF-123"))
        assertTrue(sanitized.orEmpty().contains("[redacted Tailscale login URL]"))
        assertTrue(sanitized.orEmpty().contains("BackendState=NeedsLogin"))
    }

    @Test
    fun preservesNullAndOrdinaryDiagnostics() {
        assertEquals(null, RootTailscaleDetailSanitizer.sanitize(null))
        assertEquals("exit 24: ADB listener missing", RootTailscaleDetailSanitizer.sanitize("exit 24: ADB listener missing"))
    }
}
