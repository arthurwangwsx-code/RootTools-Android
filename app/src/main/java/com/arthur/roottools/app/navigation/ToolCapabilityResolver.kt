package com.arthur.roottools.app.navigation

import com.arthur.roottools.ui.DashboardUiState

object ToolCapabilityResolver {
    fun available(capability: ToolCapability, state: DashboardUiState): Boolean = when (capability) {
        ToolCapability.ROOT -> state.snapshot.rootAvailable
        ToolCapability.NOTIFICATION -> state.notificationsGranted
        ToolCapability.MAGISK -> state.modules.magiskModules.isNotEmpty()
        ToolCapability.VECTOR -> state.modules.vectorActive
        ToolCapability.NETWORK -> true
        ToolCapability.SHIZUKU -> state.shizuku.ready
        ToolCapability.PACKAGE_CONTROL -> state.snapshot.rootAvailable || state.shizuku.ready
    }

    fun missing(definition: ToolDefinition, state: DashboardUiState): Set<ToolCapability> =
        definition.requiredCapabilities.filterNot { available(it, state) }.toSet()
}
