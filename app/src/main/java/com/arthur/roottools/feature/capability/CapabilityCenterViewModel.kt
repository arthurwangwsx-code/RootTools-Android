package com.arthur.roottools.feature.capability

import com.arthur.roottools.core.root.MagiskManagerPackages
import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arthur.roottools.app.rootToolsContainer
import com.arthur.roottools.feature.capability.model.CapabilityCenterInput
import com.arthur.roottools.feature.capability.model.CapabilityCenterSnapshot
import com.arthur.roottools.feature.capability.policy.CapabilityCenterPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CapabilityCenterUiState(
    val snapshot: CapabilityCenterSnapshot = CapabilityCenterSnapshot(),
    val loading: Boolean = false,
    val error: String? = null,
    val magiskManagerPackageName: String? = null,
)

class CapabilityCenterViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val container = application.rootToolsContainer
    private val rootAuthorization = container.rootAuthorizationManager
    private val shizuku = container.shizukuBridge

    private val _state = MutableStateFlow(CapabilityCenterUiState())
    val state: StateFlow<CapabilityCenterUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    shizuku.refresh()
                    val rootSnapshot = rootAuthorization.state.value
                    val rootReady = rootSnapshot.granted
                    val manager = MagiskManagerPackages.firstInstalled(::packageInstalled)
                    CapabilityCenterPolicy.evaluate(
                        input = CapabilityCenterInput(
                            rootAuthorization = rootSnapshot,
                            rootAvailable = rootReady,
                            magiskManagerInstalled = manager != null,
                            shizuku = shizuku.state.value,
                            notificationsGranted = notificationGranted(),
                            overlayGranted = Settings.canDrawOverlays(app),
                            runtimeSignals = container.readCapabilityRuntimeSignals(rootReady),
                        ),
                        collectedAtMs = System.currentTimeMillis(),
                    ) to manager
                }
            }
            _state.update { current ->
                result.fold(
                    onSuccess = { current.copy(snapshot = it.first, magiskManagerPackageName = it.second, loading = false, error = null) },
                    onFailure = { current.copy(loading = false, error = it.message ?: it.javaClass.simpleName) },
                )
            }
        }
    }

    fun requestRoot(onCompleted: () -> Unit = {}) {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching { rootAuthorization.request(timeoutSeconds = 60) }
            }
            _state.update {
                it.copy(
                    loading = false,
                    error = result.exceptionOrNull()?.let { error -> error.message ?: error.javaClass.simpleName },
                )
            }
            refresh()
            onCompleted()
        }
    }

    fun requestShizuku() {
        shizuku.requestPermission()
        refresh()
    }

    private fun notificationGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun packageInstalled(packageName: String): Boolean = runCatching {
        app.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }
}
