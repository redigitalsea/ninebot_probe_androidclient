# 数据库与本地存储

> 属于 NinebotProbe 项目文档的一部分。
> 表结构代码见 [AppDatabase.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/db/AppDatabase.kt) 与 [model/entity/](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/entity/)。

## Room（`ninebotprobe.db`，v3）

| 表 | 主键 | 说明 |
| --- | --- | --- |
| `status_records` | 服务端 id | 采集记录镜像；索引 `(vehicle_id, recorded_at)`、`battery`；@Upsert 幂等，重复同步安全 |
| `vehicles` | vehicle_id | /api/vehicles 镜像（采集间隔/在线/总里程等） |
| `soc_estimates` | vehicle_id | 每车一份 SOC 里程表缓存；interval/remaining/learn_counts 以 JSON 字符串列存储 |
| `sync_cursors` | vehicle_id | 同步游标（last_sync_at + max_record_id），增量同步依据（见 [docs/sync.md](sync.md)） |

### 迁移记录

- v1→v2：`soc_estimates` 增加 remaining/learn_counts JSON 列与总学习次数列
- v2→v3：`status_records` 增加 `powered` 列（开机状态）

> 表结构变更需在 [AppDatabase.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/db/AppDatabase.kt) 中同步增加 Migration 并升 version。

### 字段语义（status_records）

| 字段 | 含义 |
| --- | --- |
| `battery` | SOC % |
| `mileage` | estimate_mileage 基础续航估算 |
| `precise_mileage` | 官方剩余里程（展示用） |
| `total_mileage` | 该次采集总里程快照 |
| `started` | 上电状态（loc.acc） |
| `powered` | 开机状态（loc.lock=0 为开机，lock=1 为关机） |
| `charging` | 充电中 |
| `source` | 采集来源（polling 等） |
| `recorded_at` | naive 本地墙钟 ISO，禁止转换时区 |

## DataStore（`user_prefs`）

| key | 含义 |
| --- | --- |
| `token` / `refresh_token` | access / refresh token（无感续期用，见 [docs/auth.md](auth.md)） |
| `server_url` | 服务器地址（已归一化 `http(s)://host[:port]/`） |
| `refresh_interval_min` | 前台自动刷新间隔（分钟），默认 5，0=关闭 |