package com.digitalsea.ninebotprobe

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.digitalsea.ninebotprobe.ui.components.LoadingBox
import com.digitalsea.ninebotprobe.ui.home.MainScreen
import com.digitalsea.ninebotprobe.ui.login.LoginScreen
import com.digitalsea.ninebotprobe.ui.theme.NinebotprobeTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

private enum class Screen { Boot, Login, Main }

class MainActivity : ComponentActivity() {

    private val container: AppContainer get() = (application as App).container

    /** 全局 401 → 强制回登录页的事件通道。 */
    private val logoutChannel = Channel<Unit>(Channel.BUFFERED)

    /** 设备码 deep link（ninebotprobe://login?code=XXXXXX）待应用的登录码。 */
    private val pendingDeviceCode = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        pendingDeviceCode.value = extractDeviceCode(intent)

        // 401 全局登出（同步任务并发时只触发一次，见 UnauthorizedListener）
        container.unauthorized.listener = {
            lifecycleScope.launch {
                container.authRepository?.logout()
                logoutChannel.send(Unit)
            }
        }

        setContent {
            NinebotprobeTheme {
                var screen by remember { mutableStateOf<Screen>(Screen.Boot) }

                // 启动分流：有持久化的地址 + token → 直接进主界面
                LaunchedEffect(Unit) {
                    val url = container.prefs.serverUrl.first()
                    val token = container.prefs.readTokenOnce()
                    if (!url.isNullOrBlank() && !token.isNullOrBlank()) {
                        container.configureNetwork(url, token)
                        screen = Screen.Main
                    } else {
                        screen = Screen.Login
                    }
                }

                // 401 事件监听
                LaunchedEffect(Unit) {
                    logoutChannel.receiveAsFlow().collect {
                        if (screen == Screen.Main) {
                            screen = Screen.Login
                        }
                    }
                }

                when (screen) {
                    Screen.Boot -> LoadingBox("启动中…")
                    Screen.Login -> LoginScreen(
                        container = container,
                        pendingDeviceCode = pendingDeviceCode.value,
                        onDeviceCodeConsumed = { pendingDeviceCode.value = null },
                        onLoginSuccess = { screen = Screen.Main },
                    )
                    Screen.Main -> MainScreen(
                        container = container,
                        onLogout = {
                            lifecycleScope.launch { container.authRepository?.logout() }
                            screen = Screen.Login
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeviceCode.value = extractDeviceCode(intent)
    }

    /** 解析 ninebotprobe://login?code=XXXXXX → 6 位登录码；非本 scheme 返回 null。 */
    private fun extractDeviceCode(intent: Intent?): String? {
        val uri: Uri = intent?.data ?: return null
        if (uri.scheme != "ninebotprobe" || uri.host != "login") return null
        return uri.getQueryParameter("code")
    }
}