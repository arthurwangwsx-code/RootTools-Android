package com.arthur.roottools.app.navigation

import com.arthur.roottools.model.DeviceSnapshot
import com.arthur.roottools.ui.DashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCapabilityResolverTest {
    @Test
    fun rootTailscaleCanOpenForDiagnosticsWhenRootIsMissing() {
        val definition = ToolRegistry.tools.single { it.id == ToolId.ROOT_TAILSCALE }

        val missing = ToolCapabilityResolver.missing(definition, DashboardUiState())

        assertTrue(missing.isEmpty())
    }

    @Test
    fun performanceRequiresNotificationOnlyAfterRootIsReady() {
        val definition = ToolRegistry.tools.single { it.id == ToolId.PERFORMANCE }
        val state = DashboardUiState(
            snapshot = DeviceSnapshot(rootAvailable = true),
            notificationsGranted = false,
        )

        assertEquals(setOf(ToolCapability.NOTIFICATION), ToolCapabilityResolver.missing(definition, state))
    }

    @Test
    fun performanceIsReadyWhenRootAndNotificationAreReady() {
        val definition = ToolRegistry.tools.single { it.id == ToolId.PERFORMANCE }
        val state = DashboardUiState(
            snapshot = DeviceSnapshot(rootAvailable = true),
            notificationsGranted = true,
        )

        assertTrue(ToolCapabilityResolver.missing(definition, state).isEmpty())
    }

    @Test
    fun moduleCenterUsesRootGateAndDiagnosesModuleBackendsInsideTheFeature() {
        val definition = ToolRegistry.tools.single { it.id == ToolId.MODULES }

        assertEquals(setOf(ToolCapability.ROOT), definition.requiredCapabilities)
    }
}
