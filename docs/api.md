# 接口使用情况

> 属于 NinebotProbe 项目文档的一部分。
> 接口定义见 [ApiService.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/remote/ApiService.kt)，登录与会话流程见 [docs/auth.md](auth.md)，同步调用节奏见 [docs/sync.md](sync.md)。

服务端为 FastAPI 风格，错误 body 统一 `{"detail": "..."}`。`baseUrl` 以 `/` 结尾，认证端点（`/api/auth/*`）不附加 Bearer。

## 端点一览

| 接口 | 用途 | 调用点 |
| --- | --- | --- |
| `GET /api/auth/captcha` | SVG 验证码（captcha_id + 内联 svg） | 登录页拉取/刷新验证码 |
| `POST /api/auth/register` | 注册即登录（免验证码） | 登录页「注册并登录」 |
| `POST /api/auth/login` | 账号密码登录（带验证码） | 登录页「登录」 |
| `POST /api/auth/device-login` | 设备码登录（6 位一次性码） | 登录页设备码模式/扫码/深链 |
| `POST /api/auth/refresh` | refresh token 无感续期 | OkHttp Authenticator 内部调用 |
| `GET /api/vehicles` | 车辆列表 | 同步引擎第 1 步 |
| `PUT /api/vehicles/{vehicle_id}` | 修改车辆（差量提交，null 字段不发送） | 车辆编辑弹窗保存 |
| `GET /api/vehicles/{id}/status` | 采集记录：`start_time` 增量 / `before_id` 翻页 / `limit`（全量 ≤500，增量 200） | 同步引擎增量/全量同步 |
| `GET /api/vehicles/{id}/soc-range` | 完整 SOC 里程表（remaining_km/interval_km/learn_counts，服务端学习） | 同步引擎第 3 步 + 首页刷新当前车 |
| `POST /api/vehicles/{id}/poll` | 手动触发一次采集 | 车辆信息页「抓取车辆状态」 |
| `POST /api/debug/snapshot` | 调试抓包：依次执行 dynamic/status/vehicle-state，返回各命令耗时/成败 | 车辆信息页「调试抓包」 |

## 响应模型（DTO）

定义见 [model/dto/](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/)：

| 文件 | 对应接口 | 要点 |
| --- | --- | --- |
| [AuthDtos.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/AuthDtos.kt) | captcha/register/login/device-login/refresh | AuthDto = token + refresh_token + username；CaptchaDto = captcha_id + 内联 svg |
| [StatusDto.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/StatusDto.kt) | status 单条记录 | battery/mileage/precise_mileage/total_mileage/坐标/速度/charging·started·powered/source/recorded_at |
| [SocRangeDto.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/SocRangeDto.kt) | soc-range | remaining_km 下标=电量 0..100；interval_km 每 1% 区间里程；learn_count(s) 学习次数（下标=soc-1）；未学习时 base_km_per_percent=1.7 |
| [VehicleDto.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/VehicleDto.kt) | vehicles | 车辆明细 + VehicleUpdateRequest（全可选，PUT 差量提交） |
| [PollDto.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/PollDto.kt) | poll | message + recorded_at |
| [DebugSnapshotDto.kt](../app/src/main/java/com/digitalsea/ninebotprobe/data/model/dto/DebugSnapshotDto.kt) | debug/snapshot | group_id + results[]（command/ok/elapsed_ms/error） |

## 状态语义（展示约定）

`started`=上电（loc.acc）；`powered`=开机（loc.lock=0）/关机（lock=1）；`charging`=充电。界面只展示 上电/电源/充电 三项，电源文案统一为『电源 · 开机/关机』。