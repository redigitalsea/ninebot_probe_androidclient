# 同步引擎

> 属于 NinebotProbe 项目文档的一部分。
> 实现见 [SyncManager.kt](../app/src/main/java/com/digitalsea/ninebotprobe/sync/SyncManager.kt)，全局状态见 [SyncState.kt](../app/src/main/java/com/digitalsea/ninebotprobe/sync/SyncState.kt)。

全局唯一常驻实例（AppContainer 持有）。触发点：App 启动、三页下拉刷新、前台定时刷新、保存服务器地址、车辆编辑保存、手动抓取完成后。

## 同步流程

1. `GET /api/vehicles` → upsert 车辆表
2. 逐车 `GET /api/vehicles/{id}/status`：
   - **有游标 → 增量**：`start_time=last_sync_at`，`before_id` 翻页直到与已同步区间重合
   - **无游标 / `forceFull`**（设置页「重新同步全部数据」）→ **全量**：`before_id` 循环翻页到空，单页 ≤500，页间 300ms 节流
   - 单车串行（Mutex）防游标竞态；多车可并行但受全局 `RequestLimiter` 限速（≥500ms/请求，见 [util/RequestLimiter.kt](../app/src/main/java/com/digitalsea/ninebotprobe/util/RequestLimiter.kt)）
3. 逐车 `GET /api/vehicles/{id}/soc-range` → upsert SOC 表（失败静默，下次再试）
4. 网络抖动指数退避重试（2/4/8s，最多 3 次，仅 Network 异常）；401/其他错误写入 `SyncState.error`，登交由网络层统一处理

## 游标更新

增量成功后游标前移到本地最新记录：`sync_cursors(last_sync_at, max_record_id)`（以 recorded_at 倒序第一条为准）。

## 状态传播

各页监听 `container.syncManager.state`：

- 首页：顶部状态条（阶段/车辆名/已同步条数）+ 运行时线性进度指示
- 记录页：下拉刷新指示 + 同步 `Done` 后自动重载首页数据
- 车辆页：下拉刷新指示

## 触发接口一览

| 入口 | 行为 |
| --- | --- |
| App 启动 / 各页下拉刷新 | `startSync()` 增量 |
| 前台定时（设置页 0/1/5/15/30 分钟） | 首页 VM 内定时器调 `refresh()`（增量 + 刷新当前车 soc-range） |
| 设置页「重新同步全部数据」 | `startSync(forceFull = true)` 全量 |
| 车辆编辑保存 / 手动抓取（/poll）完成后 | `startSync()` 增量拉新 |