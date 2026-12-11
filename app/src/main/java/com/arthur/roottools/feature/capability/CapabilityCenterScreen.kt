package com.arthur.roottools.feature.capability

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arthur.roottools.R
import com.arthur.roottools.core.ui.component.RootToolsDetailHeader
import com.arthur.roottools.core.ui.component.RootToolsErrorCard
import com.arthur.roottools.core.ui.component.RootToolsRiskBanner
import com.arthur.roottools.core.ui.component.RootToolsSectionCard
import com.arthur.roottools.core.ui.component.RootToolsSectionHeader
import com.arthur.roottools.core.ui.component.RootToolsStatusChip
import com.arthur.roottools.core.ui.token.RootToolsRiskLevel
import com.arthur.roottools.core.ui.token.RootToolsSpacing
import com.arthur.roottools.core.ui.token.RootToolsStatusTone
import com.arthur.roottools.feature.capability.model.CapabilityAction
import com.arthur.roottools.feature.capability.model.CapabilityCenterSnapshot
import com.arthur.roottools.feature.capability.model.CapabilityDetail
import com.arthur.roottools.feature.capability.model.CapabilityId
import com.arthur.roottools.feature.capability.model.CapabilityItem
import com.arthur.roottools.feature.capability.model.CapabilityState

@Composable
fun CapabilityCenterRoute(
    onBack: () -> Unit,
    onOpenTailscale: () -> Unit,
    onCapabilitiesChanged: () -> Unit = {},
    viewModel: CapabilityCenterViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refresh()
        onCapabilitiesChanged()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
                onCapabilitiesChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CapabilityCenterScreen(
        state = state,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onAction = { action ->
            when (action) {
                CapabilityAction.REQUEST_ROOT -> viewModel.requestRoot(onCapabilitiesChanged)
                CapabilityAction.OPEN_MAGISK -> state.magiskManagerPackageName?.let { openPackage(context, it) }
                CapabilityAction.REQUEST_SHIZUKU -> viewModel.requestShizuku()
                CapabilityAction.OPEN_SHIZUKU -> openPackage(context, CapabilityCenterViewModel.SHIZUKU_PACKAGE)
                CapabilityAction.REQUEST_NOTIFICATION -> notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                CapabilityAction.OPEN_OVERLAY_SETTINGS -> context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
                CapabilityAction.OPEN_TAILSCALE -> onOpenTailscale()
            }
        },
    )
}

@Composable
private fun CapabilityCenterScreen(
    state: CapabilityCenterUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (CapabilityAction) -> Unit,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(RootToolsSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RootToolsSpacing.md),
        ) {
            item {
                RootToolsDetailHeader(
                    title = stringResource(R.string.capability_center_title),
                    subtitle = stringResource(R.string.capability_center_subtitle),
                    onBack = onBack,
                    loading = state.loading,
                    onRefresh = onRefresh,
                )
            }
            item { CapabilitySummary(state.snapshot) }
            state.error?.let { error -> item { RootToolsErrorCard(error) } }

            item {
                RootToolsSectionHeader(
                    title = stringResource(R.string.capability_center_privileged_section),
                    subtitle = stringResource(R.string.capability_center_privileged_section_desc),
                )
            }
            capabilityItems(state.snapshot, CapabilityId.ROOT, CapabilityId.MAGISK, CapabilityId.SHIZUKU).forEach { capability ->
                item(capability.id.name) { CapabilityCard(capability, state.loading, onAction) }
            }

            item {
                RootToolsSectionHeader(
                    title = stringResource(R.string.capability_center_experience_section),
                    subtitle = stringResource(R.string.capability_center_experience_section_desc),
                )
            }
            capabilityItems(state.snapshot, CapabilityId.NOTIFICATIONS, CapabilityId.OVERLAY).forEach { capability ->
                item(capability.id.name) { CapabilityCard(capability, state.loading, onAction) }
            }

            item {
                RootToolsSectionHeader(
                    title = stringResource(R.string.capability_center_runtime_section),
                    subtitle = stringResource(R.string.capability_center_runtime_section_desc),
                )
            }
            capabilityItems(state.snapshot, CapabilityId.TAILSCALE_RUNTIME, CapabilityId.TAILSCALE_BOOT).forEach { capability ->
                item(capability.id.name) { CapabilityCard(capability, state.loading, onAction) }
            }

            item {
                RootToolsRiskBanner(
                    title = stringResource(R.string.capability_center_privacy_title),
                    detail = stringResource(R.string.capability_center_privacy_detail),
                    level = RootToolsRiskLevel.Safe,
                )
            }
        }
    }
}

@Composable
private fun CapabilitySummary(snapshot: CapabilityCenterSnapshot) {
    RootToolsSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RootToolsSpacing.md),
        ) {
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.capability_center_summary_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(
                        R.string.capability_center_summary_value,
                        snapshot.readyCount,
                        snapshot.items.size,
                        snapshot.attentionCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RootToolsStatusChip(
                label = stringResource(
                    if (snapshot.attentionCount == 0) R.string.capability_status_ready
                    else R.string.capability_status_attention,
                ),
                tone = if (snapshot.attentionCount == 0) RootToolsStatusTone.Success else RootToolsStatusTone.Warning,
            )
        }
    }
}

@Composable
private fun CapabilityCard(
    item: CapabilityItem,
    busy: Boolean,
    onAction: (CapabilityAction) -> Unit,
) {
    RootToolsSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RootToolsSpacing.sm),
        ) {
            Icon(capabilityIcon(item.id), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(stringResource(capabilityTitle(item.id)), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(capabilityDetail(item.detail)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RootToolsStatusChip(
                label = stringResource(capabilityStatus(item.state)),
                tone = capabilityTone(item.state),
            )
        }
        item.action?.let { action ->
            val actionRes = capabilityActionLabel(action)
            if (item.state == CapabilityState.READY || item.state == CapabilityState.OPTIONAL) {
                OutlinedButton(
                    onClick = { onAction(action) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(actionRes))
                }
            } else {
                Button(
                    onClick = { onAction(action) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(actionRes))
                }
            }
        }
    }
}

private fun capabilityItems(snapshot: CapabilityCenterSnapshot, vararg ids: CapabilityId): List<CapabilityItem> =
    ids.mapNotNull(snapshot::item)

private fun capabilityIcon(id: CapabilityId): ImageVector = when (id) {
    CapabilityId.ROOT -> Icons.Rounded.Security
    CapabilityId.MAGISK -> Icons.Rounded.AdminPanelSettings
    CapabilityId.SHIZUKU -> Icons.Rounded.Share
    CapabilityId.NOTIFICATIONS -> Icons.Rounded.Notifications
    CapabilityId.OVERLAY -> Icons.Rounded.Layers
    CapabilityId.TAILSCALE_RUNTIME -> Icons.Rounded.VpnKey
    CapabilityId.TAILSCALE_BOOT -> Icons.Rounded.RestartAlt
}

@StringRes
private fun capabilityTitle(id: CapabilityId): Int = when (id) {
    CapabilityId.ROOT -> R.string.capability_root_title
    CapabilityId.MAGISK -> R.string.capability_magisk_title
    CapabilityId.SHIZUKU -> R.string.capability_shizuku_title
    CapabilityId.NOTIFICATIONS -> R.string.capability_notifications_title
    CapabilityId.OVERLAY -> R.string.capability_overlay_title
    CapabilityId.TAILSCALE_RUNTIME -> R.string.capability_tailscale_runtime_title
    CapabilityId.TAILSCALE_BOOT -> R.string.capability_tailscale_boot_title
}

@StringRes
private fun capabilityDetail(detail: CapabilityDetail): Int = when (detail) {
    CapabilityDetail.ROOT_READY -> R.string.capability_root_ready
    CapabilityDetail.ROOT_REQUESTING -> R.string.root_auth_requesting_detail
    CapabilityDetail.ROOT_SU_VISIBILITY_BLOCKED -> R.string.root_auth_su_visibility_blocked_detail
    CapabilityDetail.ROOT_MAGISK_DAEMON_UNAVAILABLE -> R.string.root_auth_daemon_unavailable_detail
    CapabilityDetail.ROOT_NOT_GRANTED -> R.string.root_auth_not_authorized_detail
    CapabilityDetail.MAGISK_READY -> R.string.capability_magisk_ready
    CapabilityDetail.MAGISK_NOT_INSTALLED -> R.string.capability_magisk_missing
    CapabilityDetail.SHIZUKU_READY -> R.string.capability_shizuku_ready
    CapabilityDetail.SHIZUKU_PERMISSION_REQUIRED -> R.string.capability_shizuku_permission
    CapabilityDetail.SHIZUKU_SERVICE_UNAVAILABLE -> R.string.capability_shizuku_service_unavailable
    CapabilityDetail.SHIZUKU_NOT_INSTALLED -> R.string.capability_shizuku_optional
    CapabilityDetail.NOTIFICATIONS_READY -> R.string.capability_notifications_ready
    CapabilityDetail.NOTIFICATIONS_REQUIRED -> R.string.capability_notifications_required
    CapabilityDetail.OVERLAY_READY -> R.string.capability_overlay_ready
    CapabilityDetail.OVERLAY_OPTIONAL -> R.string.capability_overlay_optional
    CapabilityDetail.TAILSCALE_RUNTIME_READY -> R.string.capability_tailscale_runtime_ready
    CapabilityDetail.TAILSCALE_RUNTIME_MISSING -> R.string.capability_tailscale_runtime_missing
    CapabilityDetail.TAILSCALE_RUNTIME_WAITING_FOR_ROOT -> R.string.capability_tailscale_runtime_waiting_root
    CapabilityDetail.TAILSCALE_BOOT_READY -> R.string.capability_tailscale_boot_ready
    CapabilityDetail.TAILSCALE_BOOT_LEGACY -> R.string.capability_tailscale_boot_legacy
    CapabilityDetail.TAILSCALE_BOOT_WAITING_FOR_ROOT -> R.string.capability_tailscale_boot_waiting_root
    CapabilityDetail.TAILSCALE_BOOT_OPTIONAL -> R.string.capability_tailscale_boot_optional
}

@StringRes
private fun capabilityStatus(state: CapabilityState): Int = when (state) {
    CapabilityState.READY -> R.string.capability_status_ready
    CapabilityState.ACTION_REQUIRED -> R.string.capability_status_action_required
    CapabilityState.DEGRADED -> R.string.capability_status_degraded
    CapabilityState.OPTIONAL -> R.string.capability_status_optional
    CapabilityState.UNAVAILABLE -> R.string.capability_status_unavailable
}

private fun capabilityTone(state: CapabilityState): RootToolsStatusTone = when (state) {
    CapabilityState.READY -> RootToolsStatusTone.Success
    CapabilityState.ACTION_REQUIRED -> RootToolsStatusTone.Warning
    CapabilityState.DEGRADED -> RootToolsStatusTone.Danger
    CapabilityState.OPTIONAL -> RootToolsStatusTone.Info
    CapabilityState.UNAVAILABLE -> RootToolsStatusTone.Neutral
}

@StringRes
private fun capabilityActionLabel(action: CapabilityAction): Int = when (action) {
    CapabilityAction.REQUEST_ROOT -> R.string.capability_action_request_root
    CapabilityAction.OPEN_MAGISK -> R.string.capability_action_open_magisk
    CapabilityAction.REQUEST_SHIZUKU -> R.string.capability_action_request_shizuku
    CapabilityAction.OPEN_SHIZUKU -> R.string.capability_action_open_shizuku
    CapabilityAction.REQUEST_NOTIFICATION -> R.string.capability_action_notification
    CapabilityAction.OPEN_OVERLAY_SETTINGS -> R.string.capability_action_overlay
    CapabilityAction.OPEN_TAILSCALE -> R.string.capability_action_tailscale
}

private fun openPackage(context: android.content.Context, packageName: String) {
    val launch = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launch != null) {
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } else {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
