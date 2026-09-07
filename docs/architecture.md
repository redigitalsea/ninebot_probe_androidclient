# 架构说明

> 属于 NinebotProbe 项目文档的一部分。
> 代码文件职责说明见 [docs/structure.md](structure.md)，接口与 DTO 见 [docs/api.md](api.md)，界面结构见本文末尾。

## 分层架构

```
┌─ UI 层（compose 可组合 + ViewModel）
│   MainActivity ──▶ Screen 状态机（Boot/Login/Main）
│   各 Screen ──▶ ViewModel（StateFlow 单向数据流）
│   ui/components：BatteryRing / SocBarChart / SvgCaptchaImage / Loading·Error·EmptyBox
├─ 数据访问层
│   Repository（Auth/Vehicle）──▶ ApiService（Retrofit）⇄ OkHttp（AuthInterceptor + TokenRefreshAuthenticator）
│   DAO（Room）⇄ Entity                      Prefs（DataStore）
├─ 同步引擎（SyncManager，全局唯一常驻，见 docs/sync.md）
│   启动/下拉/定时/手动操作 → startSync()：车辆列表 → 逐车 status（增量/全量）→ SOC 里程表
└─ 根容器 AppContainer（手动 DI，无框架，见 docs/structure.md「入口与 DI」）
    App.onCreate 构建一次；configureNetwork() 可整体重建网络层（改服务器地址时）
```

依赖方向单向向下：UI → ViewModel →（SyncManager / Repository / DAO）。ViewModel 不直接持有 ApiService 实例，而是通过容器传入的 lambda 取用，见「可重建网络层」。

## 设计要点

- **单向数据流**：UI 持有 VM `uiState`（`stateIn`），VM 通过 `combine` 聚合 DAO/DataStore/SyncManager 多路 Flow，写操作集中在 `viewModelScope.launch`
- **可重建网络层**：Repository 以 `() -> ApiService` lambda 注入（[AppContainer.kt](../app/src/main/java/com/digitalsea/ninebotprobe/AppContainer.kt)），修改服务器地址后 `configureNetwork` 整体换新实例（token 保持），VM 无需重建
- **错误收敛**：网络层异常统一收拢为 `ApiException` 密封类（[ApiException.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiException.kt)，401/404/Network/Http/429 IP 锁定/Parse），UI 按类型映射友好文案；`safeApiCall` 提供统一包装
- **时间约定**：服务端 timestamp 均为 naive 本地墙钟（无时区），客户端一律 `LocalDateTime` 解析/格式化，严禁转 UTC（见 [TimeUtil.kt](../app/src/main/java/com/digitalsea/ninebotprobe/util/TimeUtil.kt)）
- **登录防重入**：401 全局登出事件用原子标志防重入（并行请求只触发一次），见 [docs/auth.md](auth.md)

## 界面结构

```
MainActivity
├─ Screen.Login  ── LoginScreen（账号登录 / 设备码登录）
└─ Screen.Main   ── MainScreen
    ├─ Tab 0 里程预估 ── EstimateScreen（电量环 / 学习曲线 / 最近记录）
    ├─ Tab 1 数据记录 ── RecordsScreen（筛选 + 分页列表）
    ├─ Tab 2 车辆信息 ── VehiclesScreen（卡片列表 + 编辑/抓取/抓包）
    └─ 设置覆盖页  ── SettingsScreen
```

- 多车时各页顶部出现车辆 FilterChip 选择条，VM 记录 `selectedId` 并自动选中第一辆
- 记录页触底自动加载更早记录（`derivedStateOf` 判断距底 3 项以内）
- 设置页为全屏覆盖页（非导航），返回/退出登录回主界面
- 各页监听全局 `SyncManager.state` 展示同步进度（顶部状态条/线性进度/下拉刷新指示）；记录页在同步完成后自动重载首页数据