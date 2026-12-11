package com.arthur.roottools.feature.capability.model

import com.arthur.roottools.model.ShizukuBridgeState
import com.arthur.roottools.root.RootAuthorizationSnapshot

enum class CapabilityId {
    ROOT,
    MAGISK,
    SHIZUKU,
    NOTIFICATIONS,
    OVERLAY,
    TAILSCALE_RUNTIME,
    TAILSCALE_BOOT,
}

enum class CapabilityState {
    READY,
    ACTION_REQUIRED,
    DEGRADED,
    OPTIONAL,
    UNAVAILABLE,
}

enum class CapabilityAction {
    REQUEST_ROOT,
    OPEN_MAGISK,
    REQUEST_SHIZUKU,
    OPEN_SHIZUKU,
    REQUEST_NOTIFICATION,
    OPEN_OVERLAY_SETTINGS,
    OPEN_TAILSCALE,
}

enum class CapabilityDetail {
    ROOT_READY,
    ROOT_REQUESTING,
    ROOT_SU_VISIBILITY_BLOCKED,
    ROOT_MAGISK_DAEMON_UNAVAILABLE,
    ROOT_NOT_GRANTED,
    MAGISK_READY,
    MAGISK_NOT_INSTALLED,
    SHIZUKU_READY,
    SHIZUKU_PERMISSION_REQUIRED,
    SHIZUKU_SERVICE_UNAVAILABLE,
    SHIZUKU_NOT_INSTALLED,
    NOTIFICATIONS_READY,
    NOTIFICATIONS_REQUIRED,
    OVERLAY_READY,
    OVERLAY_OPTIONAL,
    TAILSCALE_RUNTIME_READY,
    TAILSCALE_RUNTIME_MISSING,
    TAILSCALE_RUNTIME_WAITING_FOR_ROOT,
    TAILSCALE_BOOT_READY,
    TAILSCALE_BOOT_LEGACY,
    TAILSCALE_BOOT_WAITING_FOR_ROOT,
    TAILSCALE_BOOT_OPTIONAL,
}

data class CapabilityItem(
    val id: CapabilityId,
    val state: CapabilityState,
    val detail: CapabilityDetail,
    val action: CapabilityAction? = null,
)

data class CapabilityCenterInput(
    val rootAuthorization: RootAuthorizationSnapshot,
    val rootAvailable: Boolean,
    val magiskManagerInstalled: Boolean,
    val shizuku: ShizukuBridgeState,
    val notificationsGranted: Boolean,
    val overlayGranted: Boolean,
    val runtimeSignals: CapabilityRuntimeSignals = CapabilityRuntimeSignals(),
)

data class CapabilityRuntimeSignals(
    val tailscaleRuntimeInstalled: Boolean = false,
    val tailscaleBootEnabled: Boolean = false,
    val tailscaleLegacyBootEnabled: Boolean = false,
)

data class CapabilityCenterSnapshot(
    val items: List<CapabilityItem> = emptyList(),
    val attentionCount: Int = 0,
    val readyCount: Int = 0,
    val collectedAtMs: Long = 0L,
) {
    fun item(id: CapabilityId): CapabilityItem? = items.firstOrNull { it.id == id }
}
