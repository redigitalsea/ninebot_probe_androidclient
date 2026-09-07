# NinebotProbe · 九号电摩 SOC 里程预估客户端

面向自建服务端（FastAPI）的九号（Ninebot）电摩数据查看 App：SOC 里程预估、采集数据记录、车辆信息管理。服务端负责实车采集与学习，客户端负责展示与手动操作。

> 本文件是本仓库的目录：从「代码文件」章节可以按模块跳转源码，代码注释与提交信息（git log）是更细粒度的文档来源。

---

## 目录

1. [项目信息](#项目信息)
2. [功能特性](#功能特性)
3. [技术栈](#技术栈)
4. [架构说明](#架构说明)
5. [代码文件说明](#代码文件说明)
6. [数据库与本地存储](#数据库与本地存储)
7. [接口使用情况](#接口使用情况)
8. [登录与会话管理](#登录与会话管理)
9. [同步引擎](#同步引擎)
10. [UI 结构](#ui-结构)
11. [构建与发布](#构建与发布)
12. [进度](#进度)

---

## 项目信息

| 项 | 值 |
| --- | --- |
| 应用名 | NinebotProbe（ninebotprobe） |
| applicationId | `com.digitalsea.ninebotprobe` |
| 版本 | 1.1（versionCode 2） |
| minSdk / targetSdk / compileSdk | 33 / 36 / 36（minor 1） |
| 语言 | Kotlin 2.2.10，全 Compose（Material 3），单 Activity |
| 构建 | AGP 9.2.1 + KSP + Gradle 版本目录（`gradle/libs.versions.toml`） |
| JDK | 21（AGP 自带 jbr-21） |
| 发布包体 | release ~3.0MB（R8 代码+资源收缩） |
| 仓库结构 | 单模块 `app`，手动 DI（[AppContainer.kt](app/src/main/java/com/digitalsea/ninebotprobe/AppContainer.kt)） |

配套服务端文档（登录码/接口约定）见服务端 `APP_DEVICE_LOGIN.md`（本仓库不含服务端代码）。

## 功能特性

- **登录**：账号密码（SVG 验证码）、注册即登录（免验证码）、设备码登录（6 位一次性码，内置扫码 + `ninebotprobe://login` 深链）
- **无感续期**：登录保存 access+refresh token，业务请求 401 自动刷新重试（OkHttp Authenticator 单飞），刷新失败才登出；网络抖动保持登录态（见 [ApiClient.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt)）
- **里程预估首页**：电量环（可拖动滑块查看任意电量对应里程）、学习曲线柱状图（每 1% SOC 一根柱，区间学习次数灰→绿渐变，当前电量柱描边高亮）、最近一次记录快讯
- **数据记录页**：时间范围（全部/今日/近24小时/近7天）+ 状态筛选（充电/上电/电源）+ 触底无限滚动分页
- **车辆信息页**：车辆卡片列表（在线状态/总里程/最新状态徽标），展开详情可编辑车辆（名称/车型/采集开关/采集间隔/总里程校准，[PUT /api/vehicles/{id}](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiService.kt)）、手动抓取状态（POST /poll）、调试抓包（POST /debug/snapshot，展示各命令耗时与失败原因）
- **设置页**：服务器地址（保存即重建网络层并重同步）、自动刷新间隔（0/1/5/15/30 分钟）、全量重同步、退出登录（可选清空本地数据）
- **状态语义**（与 DTO 注释对齐）：`started`=上电（loc.acc），`powered`=开机（loc.lock=0 / 关机 lock=1），`charging`=充电中。界面只展示 上电/电源/充电 三项

## 技术栈

| 层 | 选型 |
| --- | --- |
| UI | Jetpack Compose（BOM 2026.02.01）+ Material 3 + `pulltorefresh` |
| 网络 | Retrofit 2.11 + OkHttp 4.12 + kotlinx-serialization converter；`explicitNulls=false`（PUT 时省略未修改字段） |
| 本地 | Room 2.7.1（DB v3，4 张表）+ DataStore Preferences |
| 异步 | Kotlin 协程 + StateFlow（`SharingStarted.WhileSubscribed`） |
| 序列化 | kotlinx-serialization（`ignoreUnknownKeys=true`） |
| 附加 | androidsvg（验证码 SVG 渲染）、ZXing Android Embedded（扫码登录） |

## 架构说明

```
┌─ UI 层（compose 可组合 + ViewModel）
│   MainActivity ──▶ Screen 状态机（Boot/Login/Main）
│   各 Screen ──▶ ViewModel（StateFlow 单向数据流）
│   ui/components：BatteryRing / SocBarChart / SvgCaptchaImage / Loading·Error·EmptyBox
├─ 领域/数据访问层
│   Repository（Auth/Vehicle）──▶ ApiService（Retrofit）⇄ OkHttp（AuthInterceptor + TokenRefreshAuthenticator）
│   DAO（Room）⇄ Entity                      Prefs（DataStore）
├─ 同步引擎（SyncManager，全局唯一常驻）
│   启动/下拉/定时/手动操作 → startSync()：车辆列表 → 逐车 status（增量/全量）→ SOC 里程表
└─ 根容器 AppContainer（手动 DI，无框架）
    App.onCreate 构建一次；configureNetwork() 可整体重建网络层（改服务器地址时）
```

要点：

- **单向数据流**：UI 持有 VM `uiState`（`stateIn`），VM 通过 `combine` 多 DataStore/DAO Flow 聚合，写操作集中在 `viewModelScope.launch`
- **可重建网络层**：Repository 以 `() -> ApiService` lambda 注入（[AppContainer.kt](app/src/main/java/com/digitalsea/ninebotprobe/AppContainer.kt)），改服务器地址后 `configureNetwork` 换新实例，VM 无需重建
- **错误收敛**：网络层异常统一收拢为 `ApiException` 密封类（[ApiException.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiException.kt)），登录 VM 再映射为友好文案
- **时间约定**：服务端 timestamp 均为 naive 本地墙钟（无时区），客户端一律 `LocalDateTime` 解析/格式化，严禁转 UTC（见 [TimeUtil.kt](app/src/main/java/com/digitalsea/ninebotprobe/util/TimeUtil.kt)）

## 代码文件说明

> 路径均相对于 `app/src/main/java/com/digitalsea/ninebotprobe/`

### 入口与 DI

| 文件 | 说明 |
| --- | --- |
| [App.kt](app/src/main/java/com/digitalsea/ninebotprobe/App.kt) | Application，持有全局 `AppContainer` |
| [AppContainer.kt](app/src/main/java/com/digitalsea/ninebotprobe/AppContainer.kt) | 手动 DI 根容器：预偏好/Room/网络层/SyncManager；`configureNetwork()` 重建网络层 |
| [MainActivity.kt](app/src/main/java/com/digitalsea/ninebotprobe/MainActivity.kt) | 单 Activity：Boot/Login/Main 状态机、401 全局登出事件通道、设备登录深链接收 |

### data 层（数据）

| 文件 | 说明 |
| --- | --- |
| [remote/ApiService.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiService.kt) | Retrofit 接口：全部业务端点（见[接口使用情况](#接口使用情况)） |
| [remote/ApiClient.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt) | OkHttp 构建：AuthInterceptor（Bearer 注入）、TokenRefreshAuthenticator（401 无感续期单飞）、`normalizeServerUrl()` |
| [remote/ApiException.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiException.kt) | 统一错误模型（401/404/Network/Http/429 IP 锁定/Parse）+ `safeApiCall` 包装 |
| [repository/AuthRepository.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/repository/AuthRepository.kt) | 注册/登录/设备码登录/登出，token 落内存与持久化 |
| [repository/VehicleRepository.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/repository/VehicleRepository.kt) | 车辆信息修改（PUT），骑行中校准总里程会被服务端 400 拒绝 |
| [db/AppDatabase.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/db/AppDatabase.kt) | Room DB（v3），MIGRATION_1_2 / MIGRATION_2_3 |
| [dao/](app/src/main/java/com/digitalsea/ninebotprobe/data/dao/) | StatusDao（筛选/分页/最新）、VehicleDao（observeAll）、SocEstimateDao、SyncCursorDao |
| [model/dto/](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/) | API 传输对象：Auth/Captcha/Status/Poll/Vehicle/SocRange/DebugSnapshot |
| [model/entity/](app/src/main/java/com/digitalsea/ninebotprobe/data/model/entity/) | Room 实体 + DTO→Entity 转换（`toEntity`）、soc 表 JSON 列解析（`curve/remaining/intervalCounts`） |
| [prefs/UserPrefs.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/prefs/UserPrefs.kt) | DataStore：token/refresh_token/server_url/refresh_interval_min |

### sync 层（同步引擎）

| 文件 | 说明 |
| --- | --- |
| [sync/SyncManager.kt](app/src/main/java/com/digitalsea/ninebotprobe/sync/SyncManager.kt) | 同步引擎：车辆 → status（增量 start_time / 全量 before_id 翻页 ≤500）→ soc-range；多车并行但全局限速、单车串行防游标竞态，网络抖动指数退避重试（2/4/8s×3） |
| [sync/SyncState.kt](app/src/main/java/com/digitalsea/ninebotprobe/sync/SyncState.kt) | 全局同步状态（running/stage/vehicleName/syncedCount/error） |

### ui 层（界面）

| 文件 | 说明 |
| --- | --- |
| [ui/home/MainScreen.kt](app/src/main/java/com/digitalsea/ninebotprobe/ui/home/MainScreen.kt) | 主界面脚手架：顶栏 + 底部三 tab（里程预估/数据记录/车辆信息）+ 设置覆盖页 |
| [ui/home/estimate/](app/src/main/java/com/digitalsea/ninebotprobe/ui/home/estimate/) | 里程预估页：电量环+拖动、学习曲线卡片、最近记录快讯；VM 聚合车辆/SOC/记录 Flow，前台定时刷新 |
| [ui/home/records/](app/src/main/java/com/digitalsea/ninebotprobe/ui/home/records/) | 数据记录页：筛选条（车/时间/状态）+ 分页列表；VM 用 Mutex 防并发翻页 |
| [ui/home/vehicles/](app/src/main/java/com/digitalsea/ninebotprobe/ui/home/vehicles/) | 车辆信息页：卡片+展开详情、编辑弹窗（差分提交）、抓取状态、调试抓包 |
| [ui/login/](app/src/main/java/com/digitalsea/ninebotprobe/ui/login/) | 登录页：账号密码（验证码）/设备码双模式，扫码与深链自动登录 |
| [ui/settings/](app/src/main/java/com/digitalsea/ninebotprobe/ui/settings/) | 设置页：服务器地址/自动刷新间隔/全量重同步/退出登录（可清数据） |
| [ui/components/BatteryRing.kt](app/src/main/java/com/digitalsea/ninebotprobe/ui/components/BatteryRing.kt) | 电量环 Canvas：进度弧 + 空余淡色弧 + 拖动滑块（<> 抓手沿切线方向） |
| [ui/components/SocBarChart.kt](app/src/main/java/com/digitalsea/ninebotprobe/ui/components/SocBarChart.kt) | 学习曲线柱状图：100 根柱灰→绿渐变、当前电量描边、横拖动选择、纵轴刻度网格 |
| [ui/components/SvgCaptchaImage.kt](app/src/main/java/com/digitalsea/ninebotprobe/ui/components/SvgCaptchaImage.kt) | androidsvg 渲染内联 SVG 验证码 |
| [ui/components/StateBoxes.kt](app/src/main/java/com/digitalsea/ninebotprobe/ui/components/StateBoxes.kt) | 通用 LoadingBox / ErrorBox / EmptyBox |

### util 与 theme

| 文件 | 说明 |
| --- | --- |
| [util/DeviceLogin.kt](app/src/main/java/com/digitalsea/ninebotprobe/util/DeviceLogin.kt) | 设备登录二维码文本解析：新版登录 URL（含服务器地址）/ 旧版 `ninebotprobe://login` scheme |
| [util/RequestLimiter.kt](app/src/main/java/com/digitalsea/ninebotprobe/util/RequestLimiter.kt) | 全局请求限速（默认 ≥500ms 间隔，令牌桶简化版） |
| [util/TimeUtil.kt](app/src/main/java/com/digitalsea/ninebotprobe/util/TimeUtil.kt) | naive 墙钟时间格式化/相对时间/筛选起算时间 |
| [ui/theme/](app/src/main/java/com/digitalsea/ninebotprobe/ui/theme/) | Compose 主题（Material 3，跟随系统深浅色） |

## 数据库与本地存储

### Room（`ninebotprobe.db`，v3）

| 表 | 主键 | 说明 |
| --- | --- | --- |
| `status_records` | 服务端 id | 采集记录镜像；索引 `(vehicle_id, recorded_at)`、`battery`；@Upsert 幂等 |
| `vehicles` | vehicle_id | /api/vehicles 镜像（采集间隔/在线/总里程等） |
| `soc_estimates` | vehicle_id | 每车一份 SOC 里程表缓存；interval/remaining/learn_counts 以 JSON 字符串列存储 |
| `sync_cursors` | vehicle_id | 同步游标（last_sync_at + max_record_id），增量同步依据 |

- v1→v2：`soc_estimates` 增加 remaining/learn_counts JSON 列与总学习次数列
- v2→v3：`status_records` 增加 `powered` 列（开机状态）

### DataStore（`user_prefs`）

`token`、`refresh_token`、`server_url`、`refresh_interval_min`（默认 5 分钟，0=关闭）。

## 接口使用情况

服务端为 FastAPI 风格，错误 body 统一 `{"detail": "..."}`。定义见 [ApiService.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiService.kt)，认证端点（`/api/auth/*`）不附加 Bearer。

| 接口 | 用途 | 调用点 |
| --- | --- | --- |
| `GET /api/auth/captcha` | SVG 验证码（captcha_id + 内联 svg） | 登录页拉取/刷新验证码 |
| `POST /api/auth/register` | 注册即登录（免验证码） | 登录页「注册并登录」 |
| `POST /api/auth/login` | 账号密码登录（带验证码） | 登录页「登录」 |
| `POST /api/auth/device-login` | 设备码登录（6 位一次性码） | 登录页设备码模式/扫码/深链 |
| `POST /api/auth/refresh` | refresh token 无感续期 | OkHttp Authenticator 内部调用 |
| `GET /api/vehicles` | 车辆列表 | SyncManager 同步第 1 步 |
| `PUT /api/vehicles/{vehicle_id}` | 修改车辆（差量提交，null 字段不发送） | 车辆编辑弹窗保存 |
| `GET /api/vehicles/{id}/status` | 采集记录：`start_time` 增量 / `before_id` 翻页 / `limit`（全量 ≤500，增量 200） | SyncManager 增量/全量同步 |
| `GET /api/vehicles/{id}/soc-range` | 完整 SOC 里程表（remaining_km/interval_km/learn_counts，服务端学习） | 同步第 3 步 + 首页刷新当前车 |
| `POST /api/vehicles/{id}/poll` | 手动触发一次采集 | 车辆信息页「抓取车辆状态」 |
| `POST /api/debug/snapshot` | 调试抓包：依次执行 dynamic/status/vehicle-state，返回各命令耗时/成败 | 车辆信息页「调试抓包」 |

响应模型见 [model/dto/](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/)：

- [AuthDtos.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/AuthDtos.kt)：captcha/登录/注册/设备登录/续期请求与 AuthDto（token + refresh_token + username）
- [StatusDto.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/StatusDto.kt)：单条采集记录（battery/mileage/precise_mileage/total_mileage/坐标/速度/charged·started·powered）
- [SocRangeDto.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/SocRangeDto.kt)：里程表（remaining_km 下标=电量 0..100，interval_km 每 1% 区间里程，learn_count(s)）
- [VehicleDto.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/VehicleDto.kt)：车辆 + VehicleUpdateRequest（全可选）
- [PollDto.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/PollDto.kt) / [DebugSnapshotDto.kt](app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/DebugSnapshotDto.kt) 同理

## 登录与会话管理

- **401 全局登出**：[UnauthorizedListener](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt) 原子防重入（并行请求只触发一次），MainActivity 收到事件后清凭据并回登录页
- **无感续期**：业务端点 401 时 [TokenRefreshAuthenticator](app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiClient.kt) 用 refresh token 换新 token 对：
  - 并发 401 共享同一次刷新（锁 + 等待结果后统一重试，单飞）
  - refresh token 缺失 / refresh 返回错误 → 登出
  - 网络异常 → 不登出，本次请求放行 401（保持登录态）
  - 刷新后仍 401（responseCount ≥ 2）→ 登出，防无限循环
- **设备登录**：二维码文本 = `http(s)://host[:port]/api/auth/device-login?code=XXXXXX`（新版，零输入自动登录）；兼容旧 scheme `ninebotprobe://login?code=XXXXXX`

## 同步引擎

[SyncManager](app/src/main/java/com/digitalsea/ninebotprobe/sync/SyncManager.kt) 全局唯一常驻，触发点：App 启动、三页下拉刷新、定时自动刷新、保存服务器地址/车辆编辑/手动抓取后。流程：

1. `GET /api/vehicles` → upsert 车辆表
2. 逐车 `GET /api/vehicles/{id}/status`：
   - 有游标 → 增量（`start_time=last_sync_at`，翻页直到交集）
   - 无游标或 `forceFull`（设置页全量重同步）→ 全量（`before_id` 循环翻页到空，单页 ≤500，页间 300ms 节流）
   - 单车串行（Mutex）防游标竞态；多车并行但受全局 `RequestLimiter` 限速（≥500ms/请求）
3. 逐车 `GET /api/vehicles/{id}/soc-range` → upsert SOC 表（失败静默，下次再试）
4. 网络抖动指数退避重试（2/4/8s，最多 3 次）；401/错误写入 `SyncState.error`，由网络层统一登出

各页监听 `syncManager.state` 展示进度（顶部状态条/线性进度/下拉刷新指示），Records 页在同步完成后自动重载首页数据。

## UI 结构

```
MainActivity
├─ Screen.Login  ── LoginScreen（账号登录 / 设备码登录）
└─ Screen.Main   ── MainScreen
    ├─ Tab 0 里程预估 ── EstimateScreen（电量环 / 学习曲线 / 最近记录）
    ├─ Tab 1 数据记录 ── RecordsScreen（筛选 + 分页列表）
    ├─ Tab 2 车辆信息 ── VehiclesScreen（卡片列表 + 编辑/抓取/抓包）
    └─ 设置覆盖页  ── SettingsScreen
```

- 多车时各页顶部出现车辆 FilterChip 选择条，VM 记 `selectedId` 自动选中第一辆
- 录制页触底自动加载更早记录（`derivedStateOf` 判断距底 3 项以内）
- 设置页为全屏覆盖页（非导航），返回/退出登录回主界面

## 构建与发布

```bash
./gradlew assembleDebug    # 调试包
./gradlew assembleRelease  # 发布包（R8 开启），产物 app/build/outputs/apk/release/
```

- 发布构建默认不保留调试信息；版本号见 `app/build.gradle.kts`（versionCode/versionName）
- debug 包 `network_security_config` 允许明文 http（局域网自托管服务器需要）；release 包未配置则禁止明文流量
- 安装即用：首次打开需在登录页填写服务器地址（如 `http://192.168.1.5:8000`）

## 进度

### 里程碑（按 git 历史时间序）

| 阶段 | 提交 | 内容 |
| --- | --- | --- |
| ① 工程初始化 | `593d333` | AGP9/KSP/Room/Retrofit 工具链，数据层与网络层骨架 |
| ② 登录闭环 | `27cddf8` | 验证码渲染、登录注册页、启动分流、401 全局登出 |
| ③ 核心价值 | `f319813` | 同步引擎（增量/全量）+ SOC 里程预估首页 |
| ④ 数据记录页 | `666e858` | 筛选条 + 无限滚动分页 |
| ⑤ 全面完成 | `5ed1dcc` | 车辆信息页、设置页与整体打磨 |
| ⑥ 修复轮 | `8b88882` `7b86d3a` `3976c71` | SVG 验证码渲染尺寸/输入框遮挡；edge-to-edge 重叠；设置页布局 |
| ⑦ 体积精简 | `7f49142` | 清理无用代码与依赖，release 34MB → 3.0MB |

### 迭代功能（上线后）

- **车辆编辑**（`40a37c5`）：采集间隔/采集开关/总里程校准，PUT 差量提交
- **设备码登录**（`ba1a679` `5438224`）：网页端生成 6 位码/二维码，扫码或深链零输入登录
- **SOC 预估增强**（`e6ce25d` `39b74af` `7feb646` `63c7889` `f5f12fc` `0777069` `39fb07b`）：
  - 适配 `soc-range`：客户端不再自行计算，全量表查表；柱状图按区间学习次数灰→绿渐变
  - 电量环拖动滑块（<> 抓手沿切线）、100%→当前电量空余淡色弧
  - 学习曲线图拖动选择百分比、卡片布局调整；版本升至 1.1
- **手动运维能力**（`deca904` `8112409`）：车辆页「抓取车辆状态」（/poll）、「调试抓包」（/debug/snapshot）；数据记录/卡片展示上电状态，DB 升 v3
- **状态语义简化**（`8018778` `0d9b86c`）：started=上电、powered=开机，界面统一「上电/电源/充电」三项
- **无感续期**（`1e8bc33`）：access+refresh 双 token，401 自动刷新重试（单飞），刷新失败才登出，网络抖动保持登录态
- **工程配置**（`ddd0cbc`）：提交 IDEA 工程配置（gradle/jdk21 链接设置）

### 最近状态

- 当前版本 **1.1**（versionCode 2），分支 `main`
- 最近一次功能合入：`/api/auth/refresh` 无感续期（`1e8bc33`）