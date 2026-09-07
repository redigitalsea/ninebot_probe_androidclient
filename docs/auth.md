# 登录与会话管理

> 属于 NinebotProbe 项目文档的一部分。
> 接口定义见 [docs/api.md](api.md)；核心实现位于 [ApiClient.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt)、[AuthRepository.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/repository/AuthRepository.kt)、[MainActivity.kt](../app/src/main/java/com/digitalsea/ninebotprobe/MainActivity.kt)。

## 登录方式

| 方式 | 说明 |
| --- | --- |
| 账号密码 | 需验证码（GET /api/auth/captcha），点击登录后回显 SVG 验证码 |
| 注册即登录 | 免验证码（POST /api/auth/register）；用户名已存在时提示并自动拉取验证码转登录 |
| 设备码登录 | 网页端「设备登录」签发 6 位一次性码（5 分钟有效），可扫码或手输 |

## 401 全局登出

- [UnauthorizedListener](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt) 原子防重入：并行请求只触发一次登出
- MainActivity 监听事件 → 清除内存与持久化 token → 回登录页

## 无感续期（access + refresh token）

业务端点 401 时 [TokenRefreshAuthenticator](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt) 用 refresh token 换新 token 对，成功后带新 token 重试原请求：

1. **单飞**：并发 401 共享同一次刷新（锁 + 等待结果后统一重试）
2. **刷新失败才登出**：refresh token 缺失 / refresh 接口返回错误（401/422 等）→ 触发登出
3. **网络抖动保持登录态**：refresh 请求网络异常 → 不登出，本次请求原样返回 401
4. **防死循环**：刷新后仍 401（`responseCount >= 2`）→ 登出

refresh 接口自身（`/api/auth/*`）的 401 不触发续期与登出。

## 设备登录二维码格式

- **新版**：`http(s)://<host>[:port]/api/auth/device-login?code=XXXXXX` → 零输入：填入服务器地址并自动发起登录（解析见 [util/DeviceLogin.kt](../app/src/main/java/com/digitalsea/ninebotprobe/util/DeviceLogin.kt)）
- **旧版兼容**：`ninebotprobe://login?code=XXXXXX` → 只填登录码，等待用户确认服务器地址后手动登录（也通过 AndroidManifest 的 deep link 生效）