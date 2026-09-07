# 代码文件说明

> 属于 NinebotProbe 项目文档的一部分。
> 路径均相对于仓库根，即 `app/src/main/java/com/digitalsea/ninebotprobe/`；分层协作方式见 [docs/architecture.md](architecture.md)。

## 入口与 DI

| 文件 | 说明 |
| --- | --- |
| [App.kt](../app/src/main/java/com/digitalsea/ninebotprobe/App.kt) | Application，持有全局 `AppContainer` |
| [AppContainer.kt](../app/src/main/java/com/digitalsea/ninebotprobe/AppContainer.kt) | 手动 DI 根容器：偏好/Room/网络层/SyncManager；`configureNetwork()` 重建网络层 |
| [MainActivity.kt](../app/src/main/java/com/digitalsea/ninebotprobe/MainActivity.kt) | 单 Activity：Boot/Login/Main 状态机、401 全局登出事件通道、设备登录深链接收 |

## data 层（数据）

| 文件 | 说明 |
| --- | --- |
| [remote/ApiService.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiService.kt) | Retrofit 接口：全部业务端点（见 [docs/api.md](api.md)） |
| [remote/ApiClient.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt) | OkHttp 构建：AuthInterceptor（Bearer 注入）、TokenRefreshAuthenticator（401 无感续期单飞）、`normalizeServerUrl()` |
| [remote/ApiException.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiException.kt) | 统一错误模型（401/404/Network/Http/429 IP 锁定/Parse）+ `safeApiCall` 包装 |
| [repository/AuthRepository.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/repository/AuthRepository.kt) | 注册/登录/设备码登录/登出，token 落内存与持久化 |
| [repository/VehicleRepository.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/repository/VehicleRepository.kt) | 车辆信息修改（PUT），骑行中校准总里程会被服务端 400 拒绝 |
| [db/AppDatabase.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/db/AppDatabase.kt) | Room DB（v3），MIGRATION_1_2 / MIGRATION_2_3（见 [docs/database.md](database.md)） |
| [dao/](../app/src/main/java/com/digitalsea/ninebotprobe/data/dao/) | StatusDao（筛选/分页/最新）、VehicleDao（observeAll）、SocEstimateDao、SyncCursorDao |
| [model/dto/](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/) | API 传输对象：Auth/Captcha/Status/Poll/Vehicle/SocRange/DebugSnapshot |
| [model/entity/](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/entity/) | Room 实体 + DTO→Entity 转换（`toEntity`）、soc 表 JSON 列解析（`curve/remaining/intervalCounts`） |
| [prefs/UserPrefs.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/prefs/UserPrefs.kt) | DataStore：token/refresh_token/server_url/refresh_interval_min |

## sync 层（同步引擎）

| 文件 | 说明 |
| --- | --- |
| [sync/SyncManager.kt](../app/src/main/java/com/digitalsea/ninebotprobe/sync/SyncManager.kt) | 同步引擎：车辆 → status（增量 start_time / 全量 before_id 翻页 ≤500）→ soc-range；多车并行但全局限速、单车串行防游标竞态，网络抖动指数退避重试（2/4/8s×3）。流程细节见 [docs/sync.md](sync.md) |
| [sync/SyncState.kt](../app/src/main/java/com/digitalsea/ninebotprobe/sync/SyncState.kt) | 全局同步状态（running/stage/vehicleName/syncedCount/error） |

## ui 层（界面）

| 文件 | 说明 |
| --- | --- |
| [ui/home/MainScreen.kt](../app/src/main/java/com/digitalsea/ninebotprobe/ui/home/MainScreen.kt) | 主界面脚手架：顶栏 + 底部三 tab（里程预估/数据记录/车辆信息）+ 设置覆盖页 |
| [ui/home/estimate/](../app/src/main/java/com/digitalsea/ninebotprobe/ui/home/estimate/) | 里程预估页：电量环+拖动、学习曲线卡片、最近记录快讯；VM 聚合车辆/SOC/记录 Flow，前台定时刷新 |
| [ui/home/records/](../app/src/main/java/com/digitalsea/ninebotprobe/ui/home/records/) | 数据记录页：筛选条（车/时间/状态）+ 分页列表；VM 用 Mutex 防并发翻页 |
| [ui/home/vehicles/](../app/src/main/java/com/digitalsea/ninebotprobe/ui/home/vehicles/) | 车辆信息页：卡片+展开详情、编辑弹窗（差分提交）、抓取状态、调试抓包 |
| [ui/login/](../app/src/main/java/com/digitalsea/ninebotprobe/ui/login/) | 登录页：账号密码（验证码）/设备码双模式，扫码与深链自动登录 |
| [ui/settings/](../app/src/main/java/com/digitalsea/ninebotprobe/ui/settings/) | 设置页：服务器地址/自动刷新间隔/全量重同步/退出登录（可清数据） |
| [ui/components/BatteryRing.kt](../app/src/main/java/com/digitalsea/ninebotprobe/ui/components/BatteryRing.kt) | 电量环 Canvas：进度弧 + 空余淡色弧 + 拖动滑块（<> 抓手沿切线方向） |
| [ui/components/SocBarChart.kt](../app/src/main/java/com/digitalsea/ninebotprobe/ui/components/SocBarChart.kt) | 学习曲线柱状图：100 根柱灰→绿渐变、当前电量描边、横拖动选择、纵轴刻度网格 |
| [ui/components/SvgCaptchaImage.kt](../app/src/main/java/com/digitalsea/ninebotprobe/ui/components/SvgCaptchaImage.kt) | androidsvg 渲染内联 SVG 验证码 |
| [ui/components/StateBoxes.kt](../app/src/main/java/com/digitalsea/ninebotprobe/ui/components/StateBoxes.kt) | 通用 LoadingBox / ErrorBox / EmptyBox |

## util 与 theme

| 文件 | 说明 |
| --- | --- |
| [util/DeviceLogin.kt](../app/src/main/java/com/digitalsea/ninebotprobe/util/DeviceLogin.kt) | 设备登录二维码文本解析：新版登录 URL（含服务器地址）/ 旧版 `ninebotprobe://login` scheme（见 [docs/auth.md](auth.md)） |
| [util/RequestLimiter.kt](../app/src/main/java/com/digitalsea/ninebotprobe/util/RequestLimiter.kt) | 全局请求限速（默认 ≥500ms 间隔，令牌桶简化版） |
| [util/TimeUtil.kt](../app/src/main/java/com/digitalsea/ninebotprobe/util/TimeUtil.kt) | naive 墙钟时间格式化/相对时间/筛选起算时间 |
| [ui/theme/](../app/src/main/java/com/digitalsea/ninebotprobe/ui/theme/) | Compose 主题（Material 3，跟随系统深浅色） |