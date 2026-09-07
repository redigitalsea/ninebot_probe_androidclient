# NinebotProbe · 九号电摩 SOC 里程预估客户端

面向自建服务端（FastAPI）的九号（Ninebot）电摩数据查看 App：SOC 里程预估、采集数据记录、车辆信息管理。服务端负责实车采集与学习，客户端负责展示与手动操作（改服务器地址、手动采集、调试抓包等）。

> 本文只保留最基本的项目说明。架构、代码文件、接口、数据库、登录会话、同步引擎、进度等完整内容均拆分在 `docs/` 独立文档，从文末 [文档索引](#文档索引)（推荐从这开始）查看。

## 目录

1. [项目信息](#项目信息)
2. [功能特性](#功能特性)
3. [技术栈](#技术栈)
4. [构建与发布](#构建与发布)
5. [版本约定](#版本约定)
6. [文档索引](#文档索引)

## 项目信息

| 项 | 值 |
| --- | --- |
| 应用名 / applicationId | NinebotProbe / `com.digitalsea.ninebotprobe` |
| 版本 | 1.1（versionCode 2） |
| minSdk / targetSdk / compileSdk | 33 / 36 / 36（minor 1） |
| 语言 / UI | Kotlin、全 Compose（Material 3）、单 Activity |
| 构建 | AGP 9.2.1 + KSP + Kotlin 2.2.10 + Gradle 版本目录，JDK 21 |
| 发布包体 | release ~3.0MB（R8 代码+资源收缩） |
| 结构 | 单模块 `app`，手动 DI（AppContainer） |

## 功能特性

- **三种登录方式**：账号密码（SVG 验证码）、注册即登录、设备码登录（6 位码，内置扫码 + `ninebotprobe://login` 深链）
- **无感续期**：access + refresh 双 token，业务 401 自动刷新重试（OkHttp Authenticator 单飞），刷新失败才登出；网络抖动保持登录态
- **里程预估首页**：电量环（可拖动滑块查任意电量对应里程）+ 学习曲线柱状图（100 根柱，区间学习次数灰→绿渐变）+ 最近记录快讯
- **数据记录页**：时间范围与状态筛选（充电/上电/电源）+ 触底无限滚动分页
- **车辆信息页**：车辆卡片 + 详情（编辑车辆 / 手动抓取状态 / 调试抓包）
- **设置页**：服务器地址（改后可整体重建网络层重同步）、自动刷新间隔、全量重同步、退出登录（可选清数据）

## 技术栈

| 层 | 选型 |
| --- | --- |
| UI | Jetpack Compose（BOM 2026.02.01）+ Material 3（含 pulltorefresh） |
| 网络 | Retrofit 2.11 + OkHttp 4.12 + kotlinx-serialization converter |
| 本地 | Room 2.7.1（DB v3，4 张表）+ DataStore Preferences |
| 异步 | 协程 + StateFlow（`SharingStarted.WhileSubscribed`） |
| 附加 | androidsvg（验证码渲染）、ZXing Android Embedded（扫码） |

## 构建与发布

```bash
./gradlew assembleDebug    # 调试包
./gradlew assembleRelease  # 发布包（R8 开启），产物 app/build/outputs/apk/release/
```

- 版本号见 `app/build.gradle.kts`（versionCode/versionName）
- debug 包允许明文 http（局域网自托管服务器需要，见 `app/src/debug/res/xml/network_security_config.xml`）；release 包未配置则禁止明文流量
- 首次使用：登录页填写服务器地址，如 `http://192.168.1.5:8000`

## 版本约定

服务端版本号唯一声明于 [`backend/app/version.py`](../backend/app/version.py)（后端独立仓库，本仓库不含服务端代码）：

```python
APP_VERSION = "1.0.0"
```

公开查询（免登录）核对实际部署版本：

- `GET /api/health` → `{"status": "ok", "version": "1.0.0"}`
- `GET /api/info` → 含 `"version": "1.0.0"`

> 已用 Docker 实测两个入口均返回正确。

递增规则（语义化版本）：

| 版本位 | 名称 | 递增时机 | 示例 |
| --- | --- | --- | --- |
| Z | 小版本（补丁） | bug 修改（含数据修复/兼容性修正） | 1.0.0 → 1.0.1 |
| Y | 次版本（特性） | 功能添加（新功能/新端点/新采集字段） | 1.0.1 → 1.1.0 |
| X | 大版本（里程碑） | 阶段性进步/批量需求完成 | 1.1.0 → 2.0.0 |

配套约定：

- 同一发版含多种变更取最高位（批量功能完成即使含 bug 修复也只升大/次版本）
- 镜像产物与版本号一一对应，升级部署后以 `GET /api/health` 核对是否到位

初始定为 1.0.0（近期已批量完成行程分段重设计、使用循环、电压采集等阶段交付）；后续每次发版按本约定修改 `backend/app/version.py` 一处即可。

> Android 客户端版本独立管理（`versionCode`/`versionName`，见 [app/build.gradle.kts](app/build.gradle.kts)），与服务端版本无关。

## 文档索引

| 主题 | 文档 | 内容概要 |
| --- | --- | --- |
| **架构** | [docs/architecture.md](docs/architecture.md) | 分层架构图、设计要点（单向数据流/可重建网络层/错误收敛/时间约定）、界面结构 |
| **代码文件** | [docs/structure.md](docs/structure.md) | 全部 Kotlin 文件逐模块职责说明（入口与 DI / data / sync / ui / util 与 theme） |
| **数据库** | [docs/database.md](docs/database.md) | Room 四张表结构、字段语义、迁移记录（v1→v2→v3）、DataStore 键 |
| **接口使用** | [docs/api.md](docs/api.md) | 11 个业务端点（方法/用途/调用点）、DTO 模型、状态语义约定 |
| **登录与会话** | [docs/auth.md](docs/auth.md) | 三种登录方式、401 无感续期四条规则、设备登录二维码格式（新版/旧版兼容） |
| **同步引擎** | [docs/sync.md](docs/sync.md) | 同步流程（增量/全量）、游标、限速与退避重试、触发入口一览 |
| **进度** | [docs/progress.md](docs/progress.md) | 当前版本、里程碑时间线、迭代功能清单（对应 git 提交） |

> 配套服务端文档（登录码/接口约定）见服务端 `APP_DEVICE_LOGIN.md`（本仓库不含服务端代码）；代码注释与 `git log` 是更细粒度的文档来源。