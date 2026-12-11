package com.arthur.roottools.feature.capability.policy

import com.arthur.roottools.feature.capability.model.CapabilityAction
import com.arthur.roottools.feature.capability.model.CapabilityCenterInput
import com.arthur.roottools.feature.capability.model.CapabilityDetail
import com.arthur.roottools.feature.capability.model.CapabilityId
import com.arthur.roottools.feature.capability.model.CapabilityState
import com.arthur.roottools.feature.capability.model.CapabilityRuntimeSignals
import com.arthur.roottools.model.PrivilegeBackendType
import com.arthur.roottools.model.ShizukuBridgeState
import com.arthur.roottools.root.RootAuthorizationIssue
import com.arthur.roottools.root.RootAuthorizationSnapshot
import com.arthur.roottools.root.RootAuthorizationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CapabilityCenterPolicyTest {
    @Test
    fun rootVisibilityBlockBecomesRepairActionWithoutPretendingRootIsMissing() {
        val snapshot = CapabilityCenterPolicy.evaluate(
            baseInput().copy(
                rootAuthorization = RootAuthorizationSnapshot(
                    status = RootAuthorizationStatus.DENIED_OR_TIMEOUT,
                    issue = RootAuthorizationIssue.SU_VISIBILITY_BLOCKED,
                ),
            ),
            collectedAtMs = 1L,
        )

        val root = requireNotNull(snapshot.item(CapabilityId.ROOT))
        assertEquals(CapabilityState.DEGRADED, root.state)
        assertEquals(CapabilityDetail.ROOT_SU_VISIBILITY_BLOCKED, root.detail)
        assertEquals(CapabilityAction.OPEN_MAGISK, root.action)
    }

    @Test
    fun explicitRootGrantMarksRootReady() {
        val snapshot = CapabilityCenterPolicy.evaluate(
            baseInput().copy(
                rootAvailable = true,
                rootAuthorization = RootAuthorizationSnapshot(RootAuthorizationStatus.GRANTED),
            ),
            collectedAtMs = 2L,
        )

        assertEquals(CapabilityState.READY, snapshot.item(CapabilityId.ROOT)?.state)
    }

    @Test
    fun shizukuBinderWithoutPermissionRequestsAuthorization() {
        val snapshot = CapabilityCenterPolicy.evaluate(
            baseInput().copy(
                shizuku = ShizukuBridgeState(
                    binderAlive = true,
                    permissionGranted = false,
                    managerInstalled = true,
                    backend = PrivilegeBackendType.SHIZUKU_ADB,
                ),
            ),
            collectedAtMs = 3L,
        )

        val item = requireNotNull(snapshot.item(CapabilityId.SHIZUKU))
        assertEquals(CapabilityState.OPTIONAL, item.state)
        assertEquals(CapabilityAction.REQUEST_SHIZUKU, item.action)
    }

    @Test
    fun notificationsAreRequestedButOverlayRemainsOptional() {
        val snapshot = CapabilityCenterPolicy.evaluate(
            baseInput().copy(
                notificationsGranted = false,
                overlayGranted = false,
            ),
            collectedAtMs = 4L,
        )

        assertEquals(CapabilityState.OPTIONAL, snapshot.item(CapabilityId.NOTIFICATIONS)?.state)
        assertEquals(CapabilityAction.REQUEST_NOTIFICATION, snapshot.item(CapabilityId.NOTIFICATIONS)?.action)
        assertEquals(CapabilityState.OPTIONAL, snapshot.item(CapabilityId.OVERLAY)?.state)
        assertEquals(CapabilityAction.OPEN_OVERLAY_SETTINGS, snapshot.item(CapabilityId.OVERLAY)?.action)
    }

    @Test
    fun legacyTailscaleBootIsExplicitMigrationState() {
        val snapshot = CapabilityCenterPolicy.evaluate(
            baseInput().copy(
                rootAvailable = true,
                rootAuthorization = RootAuthorizationSnapshot(RootAuthorizationStatus.GRANTED),
                runtimeSignals = CapabilityRuntimeSignals(
                    tailscaleRuntimeInstalled = true,
                    tailscaleBootEnabled = true,
                    tailscaleLegacyBootEnabled = true,
                ),
            ),
            collectedAtMs = 5L,
        )

        val boot = requireNotNull(snapshot.item(CapabilityId.TAILSCALE_BOOT))
        assertEquals(CapabilityState.DEGRADED, boot.state)
        assertEquals(CapabilityDetail.TAILSCALE_BOOT_LEGACY, boot.detail)
        assertEquals(CapabilityAction.OPEN_TAILSCALE, boot.action)
    }

    @Test
    fun missingTailscaleRuntimeWaitsForRootInsteadOfOfferingBlindInstall() {
        val snapshot = CapabilityCenterPolicy.evaluate(baseInput(), collectedAtMs = 6L)

        val runtime = requireNotNull(snapshot.item(CapabilityId.TAILSCALE_RUNTIME))
        assertEquals(CapabilityState.UNAVAILABLE, runtime.state)
        assertEquals(CapabilityDetail.TAILSCALE_RUNTIME_WAITING_FOR_ROOT, runtime.detail)
        assertEquals(null, runtime.action)
        val boot = requireNotNull(snapshot.item(CapabilityId.TAILSCALE_BOOT))
        assertEquals(CapabilityState.UNAVAILABLE, boot.state)
        assertEquals(CapabilityDetail.TAILSCALE_BOOT_WAITING_FOR_ROOT, boot.detail)
    }

    @Test
    fun snapshotAlwaysContainsTheCompleteCurrentCapabilityCatalog() {
        val snapshot = CapabilityCenterPolicy.evaluate(baseInput(), collectedAtMs = 7L)

        assertEquals(CapabilityId.entries.size, snapshot.items.size)
        CapabilityId.entries.forEach { assertNotNull(snapshot.item(it)) }
    }

    private fun baseInput() = CapabilityCenterInput(
        rootAuthorization = RootAuthorizationSnapshot(),
        rootAvailable = false,
        magiskManagerInstalled = true,
        shizuku = ShizukuBridgeState(),
        notificationsGranted = true,
        overlayGranted = false,
        runtimeSignals = CapabilityRuntimeSignals(),
    )
}
