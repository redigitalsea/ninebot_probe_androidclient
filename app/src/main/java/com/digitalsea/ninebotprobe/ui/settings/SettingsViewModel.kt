package com.digitalsea.ninebotprobe.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.remote.normalizeServerUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SettingsUiState(
    val serverUrl: String = "",
    val refreshInterval: Int = 5,          // 分钟，0=关闭定时
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,              // 保存成功提示
    val showLogoutConfirm: Boolean = false,
    val clearDataToggle: Boolean = false,
)

class SettingsViewModel(
    private val container: AppContainer,
    private val onLogout: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val url = container.prefs.serverUrl.first().orEmpty().trimEnd('/')
            val interval = container.prefs.refreshIntervalMinutes.first()
            _uiState.value = SettingsUiState(serverUrl = url, refreshInterval = interval)
        }
    }

    fun onServerUrlChange(value: String) {
        _uiState.value = _uiState.value.copy(serverUrl = value, error = null, info = null)
    }

    /** 保存服务器地址：重建网络层 + 持久化 + 触发一次同步。 */
    fun saveServer() {
        viewModelScope.launch {
            val raw = _uiState.value.serverUrl
            val url = normalizeServerUrl(raw)
            if (url == null) {
                _uiState.value = _uiState.value.copy(error = "服务器地址无效，示例：http://192.168.1.5:8000")
                return@launch
            }
            _uiState.value = _uiState.value.copy(busy = true, error = null)
            runCatching {
                container.configureNetwork(url, container.tokenHolder.token, container.tokenHolder.refreshToken)
                container.prefs.saveServerUrl(url)
                container.syncManager.startSync()
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message ?: "保存失败")
            }
            _uiState.value = _uiState.value.copy(busy = false, info = "已保存并开始同步")
        }
    }

    /** 设置自动刷新间隔（分钟，0=关闭）。 */
    fun setRefreshInterval(minutes: Int) {
        _uiState.value = _uiState.value.copy(refreshInterval = minutes, info = null)
        viewModelScope.launch {
            container.prefs.saveRefreshInterval(minutes)
        }
    }

    /** 强制全量重同步。 */
    fun resyncAll() {
        container.syncManager.startSync(forceFull = true)
    }

    fun requestLogout() {
        _uiState.value = _uiState.value.copy(showLogoutConfirm = true)
    }

    fun dismissLogout() {
        _uiState.value = _uiState.value.copy(showLogoutConfirm = false)
    }

    fun toggleClearData() {
        _uiState.value = _uiState.value.copy(clearDataToggle = !_uiState.value.clearDataToggle)
    }

    /** 确认退出登录；可选同时清空本地数据库。 */
    fun confirmLogout() {
        viewModelScope.launch {
            container.authRepository?.logout()
            if (_uiState.value.clearDataToggle) {
                container.database.clearAllTables()
            }
            _uiState.value = SettingsUiState()
            onLogout()
        }
    }
}