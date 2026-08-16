package com.digitalsea.ninebotprobe.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.remote.ApiException
import com.digitalsea.ninebotprobe.data.remote.normalizeServerUrl
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val captchaId: String = "",
    val captchaSvg: String? = null,     // null = 尚未拉取
    val captchaCode: String = "",
    val deviceMode: Boolean = false,    // true = 设备码登录（免账号密码）
    val deviceCode: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val isCleartext: Boolean = false,
)

class LoginViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState = _uiState.asStateFlow()

    private val _loginSuccess = MutableSharedFlow<Unit>()
    val loginSuccess = _loginSuccess

    fun onServerUrlChange(value: String) = _uiState.update {
        it.copy(serverUrl = value, isCleartext = value.startsWith("http://"), error = null)
    }

    fun onUsernameChange(value: String) = _uiState.update { it.copy(username = value, error = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, error = null) }
    fun onCaptchaCodeChange(value: String) = _uiState.update {
        it.copy(captchaCode = value.filter { c -> c.isLetterOrDigit() }.take(4), error = null)
    }

    fun switchToAccountMode() = _uiState.update {
        it.copy(deviceMode = false, error = null, info = null)
    }

    fun switchToDeviceMode() = _uiState.update {
        it.copy(deviceMode = true, error = null, info = null)
    }

    fun onDeviceCodeChange(value: String) = _uiState.update {
        it.copy(deviceCode = value.filter(Char::isDigit).take(6), error = null, info = null)
    }

    /** 扫码结果无法解析时提示。 */
    fun onScanError(message: String) = _uiState.update { it.copy(error = message) }

    /** 应用外部传入的设备登录信息（扫码/深链）。
     *  baseUrl 非空 → 零输入：填入服务器地址并自动发起登录；
     *  为空（旧版 scheme）→ 只填登录码，等待用户确认服务器地址后手动登录。 */
    fun applyExternalLogin(baseUrl: String?, code: String) {
        val digits = code.filter(Char::isDigit).take(6)
        if (digits.isEmpty()) {
            _uiState.update { it.copy(error = "无效的登录二维码") }
            return
        }
        val base = baseUrl?.trimEnd('/')
        if (base.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    deviceMode = true,
                    deviceCode = digits,
                    error = null,
                    info = "已识别设备登录码 $digits，请确认服务器地址后点击「设备码登录」",
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                deviceMode = true,
                serverUrl = base,
                deviceCode = digits,
                error = null,
                info = null,
            )
        }
        deviceLogin()
    }

    /** 刷新验证码（要求已填服务器地址）。 */
    fun refreshCaptcha() {
        viewModelScope.launch {
            val url = normalizedUrlOrError() ?: return@launch
            applyNetwork(url, null)
            _uiState.update { it.copy(busy = true, error = null, info = null) }
            try {
                val captcha = container.requireApi().captcha()
                _uiState.update {
                    it.copy(
                        captchaId = captcha.captchaId,
                        captchaSvg = captcha.svg,
                        captchaCode = "",
                        busy = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(busy = false, error = friendlyError(e)) }
            }
        }
    }

    /** 登录（需要验证码）。第一次点击时若验证码未加载则先拉取。 */
    fun login() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, info = null) }
            val url = normalizedUrlOrError() ?: return@launch
            applyNetwork(url, null)

            val snap = _uiState.value
            if (snap.captchaId.isEmpty()) {
                // 第一步：拉取验证码
                try {
                    val captcha = container.requireApi().captcha()
                    _uiState.update {
                        it.copy(
                            captchaId = captcha.captchaId,
                            captchaSvg = captcha.svg,
                            captchaCode = "",
                            busy = false,
                            info = "请输入验证码，然后再次点击「登录」",
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update { it.copy(busy = false, error = friendlyError(e)) }
                }
                return@launch
            }

            if (snap.username.isBlank() || snap.password.isBlank()) {
                _uiState.update { it.copy(busy = false, error = "请输入用户名和密码") }
                return@launch
            }
            if (snap.captchaCode.isBlank()) {
                _uiState.update { it.copy(busy = false, error = "请输入验证码") }
                return@launch
            }

            try {
                container.requireAuth().apply {
                    login(
                        username = snap.username,
                        password = snap.password,
                        captchaId = snap.captchaId,
                        captchaCode = snap.captchaCode,
                    )
                }
                container.prefs.saveServerUrl(url)
                _loginSuccess.emit(Unit)
            } catch (e: Exception) {
                val err = friendlyError(e)
                _uiState.update { it.copy(busy = false, error = err) }
                // 验证码错误/过期 → 自动刷新验证码
                if (e is ApiException.Http && e.code == 400) {
                    refreshCaptchaAfterError(err)
                }
            }
        }
    }

    /** 设备码登录（免账号密码）：6 位码 → JWT。失败统一提示码无效/过期，429 显示锁定分钟数。 */
    fun deviceLogin() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, info = null) }
            val url = normalizedUrlOrError() ?: return@launch
            applyNetwork(url, null)

            val code = _uiState.value.deviceCode
            if (code.length != 6) {
                _uiState.update { it.copy(busy = false, error = "请输入 6 位设备登录码") }
                return@launch
            }
            try {
                container.requireAuth().deviceLogin(code)
                container.prefs.saveServerUrl(url)
                _loginSuccess.emit(Unit)
            } catch (e: Exception) {
                _uiState.update { it.copy(busy = false, error = deviceLoginError(e)) }
            }
        }
    }

    /** 注册并登录（免验证码）。 */
    fun registerAndLogin() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, info = null) }
            val url = normalizedUrlOrError() ?: return@launch
            applyNetwork(url, null)

            val snap = _uiState.value
            if (snap.username.isBlank() || snap.password.isBlank()) {
                _uiState.update { it.copy(busy = false, error = "请输入用户名和密码") }
                return@launch
            }
            try {
                container.requireAuth().register(snap.username, snap.password)
                container.prefs.saveServerUrl(url)
                _loginSuccess.emit(Unit)
            } catch (e: Exception) {
                if (e is ApiException.Http && e.code == 400 && e.detail.contains("已存在")) {
                    _uiState.update {
                        it.copy(
                            busy = false,
                            error = null,
                            info = "用户名已存在，请输入验证码后点「登录」",
                        )
                    }
                    fetchCaptchaQuietly()
                } else {
                    _uiState.update { it.copy(busy = false, error = friendlyError(e)) }
                }
            }
        }
    }

    private fun refreshCaptchaAfterError(err: String) {
        viewModelScope.launch {
            try {
                val captcha = container.requireApi().captcha()
                _uiState.update {
                    it.copy(
                        captchaId = captcha.captchaId,
                        captchaSvg = captcha.svg,
                        captchaCode = "",
                        error = err,
                    )
                }
            } catch (_: Exception) {
                // 验证码刷新失败不覆盖主错误
            }
        }
    }

    private fun fetchCaptchaQuietly() {
        viewModelScope.launch {
            try {
                val captcha = container.requireApi().captcha()
                _uiState.update {
                    it.copy(captchaId = captcha.captchaId, captchaSvg = captcha.svg, captchaCode = "")
                }
            } catch (_: Exception) {
            }
        }
    }

    /** 归一化服务器地址；失败置错误并返回 null。 */
    private fun normalizedUrlOrError(): String? {
        val url = normalizeServerUrl(_uiState.value.serverUrl)
        if (url == null) {
            _uiState.update {
                it.copy(busy = false, error = "服务器地址无效，示例：http://192.168.1.5:8000")
            }
        }
        return url
    }

    /** 网络层统一配置；登录前还没有 token。 */
    private fun applyNetwork(url: String, token: String?) {
        if (container.baseUrl != url) {
            container.configureNetwork(url, token)
        }
    }

    private fun friendlyError(e: Exception): String = when (e) {
        is ApiException.Unauthorized -> "用户名或密码错误"
        is ApiException.IpLocked -> e.message ?: "登录尝试次数过多，请稍后再试"
        is ApiException.Network -> e.message ?: "无法连接服务器"
        is ApiException.Http -> e.detail.ifBlank { "请求失败 (${e.code})" }
        else -> e.message ?: "未知错误"
    }

    /** 设备码登录的错误提示：非 429 统一提示码无效/过期（见 APP_DEVICE_LOGIN.md）。 */
    private fun deviceLoginError(e: Exception): String = when (e) {
        is ApiException.IpLocked -> e.message ?: "登录失败次数过多，IP 已锁定，请稍后再试"
        is ApiException.Network -> e.message ?: "无法连接服务器"
        is ApiException.Unauthorized, is ApiException.Http -> "登录码无效或已过期，请重新获取"
        else -> e.message ?: "未知错误"
    }
}