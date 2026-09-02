package com.arthur.roottools.feature.network.tailscale.data

data class AndroidVpnState(
    val active: Boolean,
    val ownerPackage: String? = null,
)

object AndroidVpnStateParser {
    fun parse(raw: String): AndroidVpnState {
        val connectedVpnAgents = raw.lineSequence()
            .map(String::trim)
            .filter { it.contains("NetworkAgentInfo") }
            .filter(::isVpnAgent)
            .filterNot(::isDisconnected)
            .toList()
        if (connectedVpnAgents.isEmpty()) return AndroidVpnState(active = false)

        val owner = connectedVpnAgents.asReversed()
            .firstNotNullOfOrNull(::ownerPackage)
        return AndroidVpnState(active = true, ownerPackage = owner)
    }

    private fun isVpnAgent(line: String): Boolean = VPN_TRANSPORT_MARKERS.any(line::contains)

    private fun isDisconnected(line: String): Boolean = DISCONNECTED.containsMatchIn(line)

    private fun ownerPackage(line: String): String? = OWNER.find(line)
        ?.groupValues
        ?.getOrNull(1)
        ?.takeIf { it.length <= 255 && it.matches(PACKAGE_NAME) }

    private val VPN_TRANSPORT_MARKERS = listOf(
        "Transports: VPN",
        "TRANSPORT_VPN",
        "type: VPN",
        "VpnTransportInfo",
    )
    private val DISCONNECTED = Regex("\\bDISCONNECTED\\b")
    private val OWNER = Regex("(?:extra:\\s*)?VPN:([^\\s}\\],]+)")
    private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+")
}
