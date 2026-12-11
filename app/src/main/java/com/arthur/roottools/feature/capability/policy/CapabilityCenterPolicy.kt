package com.arthur.roottools.feature.capability.policy

import com.arthur.roottools.feature.capability.model.CapabilityAction
import com.arthur.roottools.feature.capability.model.CapabilityCenterInput
import com.arthur.roottools.feature.capability.model.CapabilityCenterSnapshot
import com.arthur.roottools.feature.capability.model.CapabilityDetail
import com.arthur.roottools.feature.capability.model.CapabilityId
import com.arthur.roottools.feature.capability.model.CapabilityItem
import com.arthur.roottools.feature.capability.model.CapabilityState
import com.arthur.roottools.root.RootAuthorizationIssue
import com.arthur.roottools.root.RootAuthorizationStatus

object CapabilityCenterPolicy {
    fun evaluate(input: CapabilityCenterInput, collectedAtMs: Long): CapabilityCenterSnapshot {
        val items = listOf(
            root(input),
            magisk(input),
            shizuku(input),
            notifications(input),
            overlay(input),
            tailscaleRuntime(input),
            tailscaleBoot(input),
        )
        return CapabilityCenterSnapshot(
            items = items,
            attentionCount = items.count { it.state == CapabilityState.ACTION_REQUIRED || it.state == CapabilityState.DEGRADED },
            readyCount = items.count { it.state == CapabilityState.READY },
            collectedAtMs = collectedAtMs,
        )
    }

    private fun root(input: CapabilityCenterInput): CapabilityItem = when {
        input.rootAvailable -> item(CapabilityId.ROOT, CapabilityState.READY, CapabilityDetail.ROOT_READY)
        input.rootAuthorization.status == RootAuthorizationStatus.REQUESTING ->
            item(CapabilityId.ROOT, CapabilityState.ACTION_REQUIRED, CapabilityDetail.ROOT_REQUESTING)
        input.rootAuthorization.issue == RootAuthorizationIssue.SU_VISIBILITY_BLOCKED ->
            item(
                CapabilityId.ROOT,
                CapabilityState.DEGRADED,
                CapabilityDetail.ROOT_SU_VISIBILITY_BLOCKED,
                CapabilityAction.OPEN_MAGISK,
            )
        input.rootAuthorization.issue == RootAuthorizationIssue.MAGISK_DAEMON_UNAVAILABLE ->
            item(
                CapabilityId.ROOT,
                CapabilityState.DEGRADED,
                CapabilityDetail.ROOT_MAGISK_DAEMON_UNAVAILABLE,
                CapabilityAction.OPEN_MAGISK,
            )
        else -> item(
            CapabilityId.ROOT,
            CapabilityState.ACTION_REQUIRED,
            CapabilityDetail.ROOT_NOT_GRANTED,
            CapabilityAction.REQUEST_ROOT,
        )
    }

    private fun magisk(input: CapabilityCenterInput): CapabilityItem =
        if (input.magiskManagerInstalled) {
            item(CapabilityId.MAGISK, CapabilityState.READY, CapabilityDetail.MAGISK_READY, CapabilityAction.OPEN_MAGISK)
        } else {
            item(CapabilityId.MAGISK, CapabilityState.UNAVAILABLE, CapabilityDetail.MAGISK_NOT_INSTALLED)
        }

    private fun shizuku(input: CapabilityCenterInput): CapabilityItem = when {
        input.shizuku.ready ->
            item(CapabilityId.SHIZUKU, CapabilityState.READY, CapabilityDetail.SHIZUKU_READY)
        input.shizuku.binderAlive ->
            item(
                CapabilityId.SHIZUKU,
                CapabilityState.OPTIONAL,
                CapabilityDetail.SHIZUKU_PERMISSION_REQUIRED,
                CapabilityAction.REQUEST_SHIZUKU,
            )
        input.shizuku.managerInstalled || input.shizuku.suiAvailable ->
            item(
                CapabilityId.SHIZUKU,
                CapabilityState.DEGRADED,
                CapabilityDetail.SHIZUKU_SERVICE_UNAVAILABLE,
                if (input.shizuku.managerInstalled) CapabilityAction.OPEN_SHIZUKU else null,
            )
        else -> item(CapabilityId.SHIZUKU, CapabilityState.OPTIONAL, CapabilityDetail.SHIZUKU_NOT_INSTALLED)
    }

    private fun notifications(input: CapabilityCenterInput): CapabilityItem =
        if (input.notificationsGranted) {
            item(CapabilityId.NOTIFICATIONS, CapabilityState.READY, CapabilityDetail.NOTIFICATIONS_READY)
        } else {
            item(
                CapabilityId.NOTIFICATIONS,
                CapabilityState.OPTIONAL,
                CapabilityDetail.NOTIFICATIONS_REQUIRED,
                CapabilityAction.REQUEST_NOTIFICATION,
            )
        }

    private fun overlay(input: CapabilityCenterInput): CapabilityItem =
        if (input.overlayGranted) {
            item(CapabilityId.OVERLAY, CapabilityState.READY, CapabilityDetail.OVERLAY_READY)
        } else {
            item(
                CapabilityId.OVERLAY,
                CapabilityState.OPTIONAL,
                CapabilityDetail.OVERLAY_OPTIONAL,
                CapabilityAction.OPEN_OVERLAY_SETTINGS,
            )
        }

    private fun tailscaleRuntime(input: CapabilityCenterInput): CapabilityItem = when {
        input.runtimeSignals.tailscaleRuntimeInstalled ->
            item(
                CapabilityId.TAILSCALE_RUNTIME,
                CapabilityState.READY,
                CapabilityDetail.TAILSCALE_RUNTIME_READY,
                CapabilityAction.OPEN_TAILSCALE,
            )
        input.rootAvailable ->
            item(
                CapabilityId.TAILSCALE_RUNTIME,
                CapabilityState.OPTIONAL,
                CapabilityDetail.TAILSCALE_RUNTIME_MISSING,
                CapabilityAction.OPEN_TAILSCALE,
            )
        else -> item(
            CapabilityId.TAILSCALE_RUNTIME,
            CapabilityState.UNAVAILABLE,
            CapabilityDetail.TAILSCALE_RUNTIME_WAITING_FOR_ROOT,
        )
    }

    private fun tailscaleBoot(input: CapabilityCenterInput): CapabilityItem = when {
        !input.rootAvailable ->
            item(
                CapabilityId.TAILSCALE_BOOT,
                CapabilityState.UNAVAILABLE,
                CapabilityDetail.TAILSCALE_BOOT_WAITING_FOR_ROOT,
            )
        input.runtimeSignals.tailscaleLegacyBootEnabled ->
            item(
                CapabilityId.TAILSCALE_BOOT,
                CapabilityState.DEGRADED,
                CapabilityDetail.TAILSCALE_BOOT_LEGACY,
                CapabilityAction.OPEN_TAILSCALE,
            )
        input.runtimeSignals.tailscaleBootEnabled ->
            item(
                CapabilityId.TAILSCALE_BOOT,
                CapabilityState.READY,
                CapabilityDetail.TAILSCALE_BOOT_READY,
                CapabilityAction.OPEN_TAILSCALE,
            )
        else -> item(
            CapabilityId.TAILSCALE_BOOT,
            CapabilityState.OPTIONAL,
            CapabilityDetail.TAILSCALE_BOOT_OPTIONAL,
            CapabilityAction.OPEN_TAILSCALE,
        )
    }

    private fun item(
        id: CapabilityId,
        state: CapabilityState,
        detail: CapabilityDetail,
        action: CapabilityAction? = null,
    ) = CapabilityItem(id, state, detail, action)
}
