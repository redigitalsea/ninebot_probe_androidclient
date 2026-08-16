package com.digitalsea.ninebotprobe.ui.login

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.digitalsea.ninebotprobe.App
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.ui.components.SvgCaptchaImage
import com.digitalsea.ninebotprobe.util.DeviceLoginTarget
import com.digitalsea.ninebotprobe.util.parseDeviceLoginText
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/** 登录页：账号密码（验证码）登录 / 设备码登录（扫码或输码，免账号密码）。 */
@Composable
fun LoginScreen(
    container: AppContainer,
    onLoginSuccess: () -> Unit,
    pendingDeviceLogin: DeviceLoginTarget? = null,
    onDeviceLoginConsumed: () -> Unit = {},
    viewModel: LoginViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                LoginViewModel((this[APPLICATION_KEY] as App).container)
            }
        },
    ),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loginSuccess.collect { onLoginSuccess() }
    }

    // 外部传入的登录目标（扫码结果 / ninebotprobe://login 深链）→ 自动应用
    LaunchedEffect(pendingDeviceLogin) {
        pendingDeviceLogin?.let {
            viewModel.applyExternalLogin(it.baseUrl, it.code)
            onDeviceLoginConsumed()
        }
    }

    // 内置扫码：二维码内容 = 登录 URL（含服务器地址），零输入登录
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { text ->
            val parsed = parseDeviceLoginText(text)
            if (parsed == null) {
                viewModel.onScanError("无效的登录二维码")
            } else {
                viewModel.applyExternalLogin(parsed.baseUrl, parsed.code)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))

        // 标题区
        Text(
            text = "🛴",
            fontSize = MaterialTheme.typography.displayMedium.fontSize,
        )
        Text(
            text = "NinebotProbe",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "SOC 里程预估与数据查看",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.height(24.dp))

        // 明文警告条
        if (state.isCleartext) {
            Text(
                text = "⚠ 连接未加密（http）",
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFFF8E1), MaterialTheme.shapes.small)
                    .padding(8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF8D6E0E),
            )
            Spacer(Modifier.height(12.dp))
        }

        // 登录方式切换
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !state.deviceMode,
                onClick = { viewModel.switchToAccountMode() },
                label = { Text("账号登录") },
                enabled = !state.busy,
            )
            FilterChip(
                selected = state.deviceMode,
                onClick = { viewModel.switchToDeviceMode() },
                label = { Text("设备码登录") },
                enabled = !state.busy,
            )
        }
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.serverUrl,
            onValueChange = viewModel::onServerUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("服务器地址") },
            placeholder = { Text("http://192.168.1.5:8000") },
            singleLine = true,
            enabled = !state.busy,
        )
        Spacer(Modifier.height(12.dp))

        if (state.deviceMode) {
            // ---- 设备码登录（免账号密码）----
            Text(
                text = "在网页端点击右上角「设备登录」，扫描二维码或输入 6 位登录码即可登录。登录码 5 分钟有效、一次性。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    scanLauncher.launch(
                        ScanOptions().apply {
                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            setPrompt("对准登录二维码")
                            setBeepEnabled(false)
                            setOrientationLocked(false)
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy,
            ) {
                Text("📷 扫描登录二维码")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.deviceCode,
                onValueChange = viewModel::onDeviceCodeChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("设备登录码") },
                placeholder = { Text("6 位数字，或直接扫码") },
                singleLine = true,
                enabled = !state.busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Spacer(Modifier.height(12.dp))
        } else {
            // ---- 账号密码登录 ----
            OutlinedTextField(
                value = state.username,
                onValueChange = viewModel::onUsernameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("用户名") },
                singleLine = true,
                enabled = !state.busy,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("密码") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                enabled = !state.busy,
            )
            Spacer(Modifier.height(12.dp))

            // 验证码行
            Row(verticalAlignment = Alignment.CenterVertically) {
                val svg = state.captchaSvg
                if (svg != null) {
                    SvgCaptchaImage(
                        svg = svg,
                        onClick = { if (!state.busy) viewModel.refreshCaptcha() },
                    )
                } else {
                    OutlinedButton(
                        onClick = { viewModel.refreshCaptcha() },
                        enabled = !state.busy && state.serverUrl.isNotBlank(),
                    ) {
                        Text("获取验证码")
                    }
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = state.captchaCode,
                    onValueChange = viewModel::onCaptchaCodeChange,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 0.dp),
                    label = { Text("验证码") },
                    singleLine = true,
                    enabled = !state.busy && state.captchaSvg != null,
                )
                if (svg != null) {
                    IconButton(onClick = { viewModel.refreshCaptcha() }, enabled = !state.busy) {
                        Text("🔄", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        // 提示/错误
        state.info?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
        state.error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }

        Spacer(Modifier.height(20.dp))
        if (state.deviceMode) {
            Button(
                onClick = { viewModel.deviceLogin() },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                enabled = !state.busy,
            ) {
                Text("设备码登录", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Button(
                onClick = { viewModel.login() },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                enabled = !state.busy,
            ) {
                Text(
                    if (state.captchaSvg == null) "获取验证码并登录" else "登  录",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { viewModel.registerAndLogin() },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                enabled = !state.busy,
            ) {
                Text("注册并登录（免验证码）")
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}