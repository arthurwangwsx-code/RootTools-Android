package com.arthur.roottools.feature.network.tailscale.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidVpnStateParserTest {
    @Test
    fun parsesConnectedAospVpnOwner() {
        val state = AndroidVpnStateParser.parse(
            """
            NetworkAgentInfo{network{104} ni{[type: VPN[], state: CONNECTED/CONNECTED, reason: (unspecified), extra: VPN:com.getsurfboard]} nc{[ Transports: VPN Capabilities: INTERNET&NOT_RESTRICTED ]}}
            """.trimIndent(),
        )

        assertTrue(state.active)
        assertEquals("com.getsurfboard", state.ownerPackage)
    }

    @Test
    fun parsesConnectedVpnWhenOemOmitsOwner() {
        val state = AndroidVpnStateParser.parse(
            "NetworkAgentInfo{network{108} nc{[ Transports: VPN Capabilities: INTERNET&TRUSTED ]}}",
        )

        assertTrue(state.active)
        assertNull(state.ownerPackage)
    }

    @Test
    fun ignoresDisconnectedVpnAgent() {
        val state = AndroidVpnStateParser.parse(
            "NetworkAgentInfo{network{109} ni{[type: VPN[], state: DISCONNECTED/DISCONNECTED, extra: VPN:app.hiddify.com]} nc{[ Transports: VPN ]}}",
        )

        assertFalse(state.active)
        assertNull(state.ownerPackage)
    }

    @Test
    fun ignoresVpnNetworkRequestsWithoutAnAgent() {
        val state = AndroidVpnStateParser.parse(
            "NetworkRequestInfo{ request=NetworkRequest [ REQUEST id=42, [ Transports: VPN Capabilities: INTERNET ] ] }",
        )

        assertFalse(state.active)
    }

    @Test
    fun selectsConnectedVpnAmongOtherNetworks() {
        val state = AndroidVpnStateParser.parse(
            """
            NetworkAgentInfo{network{100} ni{[type: WIFI[], state: CONNECTED/CONNECTED]} nc{[ Transports: WIFI ]}}
            NetworkAgentInfo{network{101} ni{[type: VPN[], state: CONNECTED/CONNECTED, extra: VPN:app.hiddify.com]} nc{[ Transports: VPN ]}}
            """.trimIndent(),
        )

        assertTrue(state.active)
        assertEquals("app.hiddify.com", state.ownerPackage)
    }

    @Test
    fun rejectsMalformedOwnerWithoutLosingVpnActivity() {
        val state = AndroidVpnStateParser.parse(
            "NetworkAgentInfo{network{110} ni{[type: VPN[], state: CONNECTED/CONNECTED, extra: VPN:evil.com;reboot]} nc{[ Transports: VPN ]}}",
        )

        assertTrue(state.active)
        assertNull(state.ownerPackage)
    }
}
