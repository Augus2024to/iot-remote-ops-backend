# iot-remote-ops (后端)

Spring Boot + MySQL + MQTT(Paho) + Netty(预留) 的远程运维系统后端示例代码，包含：
- 账号体系 + JWT 登录
- RBAC（厂商/经销商）权限控制
- 经销商数据隔离（经销商只能访问自己的 DealerId 数据；厂商可查看全部）
- 设备注册/鉴权（为 EMQX/Mosquitto 等 MQTT Broker 提供 HTTP Auth/ACL）
- MQTT 上报（心跳/运行状态）接入与落库
- MQTT 下发指令（发布到 down topic）
- 在线状态维护（心跳 60s；阈值判离线）

> 商用提示：本项目以 **MIT License** 形式提供，你可以在商业项目中直接使用与改造。第三方依赖均为主流开源组件，请自行核对许可证与合规要求。

---

## 1. 运行环境
- JDK 17
- MySQL 8
- MQTT Broker：建议 **EMQX**（可用 Docker 快速启动）
- Maven 3.9+

## 2. 数据库
创建库：
```sql
CREATE DATABASE iot_ops DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
应用启动会自动执行 `src/main/resources/db/migration` 下的 Flyway 脚本。

默认管理员账号（首次迁移插入）：
- 厂商：`admin / Admin@123456`
- 经销商管理员：`dealer1 / Dealer@123456`

## 3. MQTT 主题约定
- 设备 -> 云：`v1/{productKey}/{deviceId}/up`
- 云 -> 设备：`v1/{productKey}/{deviceId}/down`

上报 JSON（示例）：
```json
{ "type":"heartbeat", "ts": 1730000000000 }
```

```json
{
  "type":"telemetry",
  "ts": 1730000000000,
  "kv": { "runState": 1, "temp": 42.3 },
  "changed": true
}
```

> 约束：  
> 1) 心跳周期 60s  
> 2) 运行状态数值改变立即上报一次 + 固定 5 分钟上报一次（设备侧策略）；云端按消息落库

## 4. 设备鉴权：TLS(单向) + HTTP Auth/ACL
TLS(单向)在 Broker 端开启即可（设备只验证 Broker 证书）。

本后端提供 EMQX 的 HTTP 认证/鉴权接口：
- Auth：`POST /api/emqx/auth`
- ACL： `POST /api/emqx/acl`

设备连接 MQTT 时：
- username = `deviceId`
- password = `deviceSecret`（设备密钥，DB 内存储 bcrypt hash）

ACL 规则（默认实现）：
- 设备允许 `PUB` 自己的 `.../up`
- 设备允许 `SUB` 自己的 `.../down`

云端 ingest client（配置在 application.yml 的 app.mqtt.*）应具有 wildcard 订阅权限：
- `SUB v1/+/+/up`
- `PUB v1/+/+/down`

### EMQX 配置示例（仅参考）
EMQX 支持 HTTP Auth/ACL 插件/配置（具体方式随版本变化，请以 EMQX 官方文档为准）：
- Auth URL 指向：`http://{backend}:8080/api/emqx/auth`
- ACL  URL 指向：`http://{backend}:8080/api/emqx/acl`

## 5. 启动
修改 `application.yml` 中：
- MySQL 账号密码
- `app.security.jwt-secret`
- `app.mqtt.*`（指向你的 broker）

运行：
```bash
mvn -q -DskipTests package
java -jar target/iot-remote-ops-1.0.0.jar
```

## 6. 主要 REST API
- 登录：`POST /api/auth/login`
- 设备列表：`GET /api/devices`
- 设备详情：`GET /api/devices/{id}`
- 下发指令：`POST /api/devices/{id}/commands`
- 经销商管理（厂商）：`/api/dealers/*`

## 7. 扩展与 1W 在线建议
- Broker：EMQX 集群/高可用（10k 在线轻松覆盖）
- 后端：无状态多实例 + 负载均衡；在线状态可放 Redis（本示例用 MySQL last_seen）
- Telemetry：建议落到时序库（InfluxDB/TimescaleDB）或 Kafka -> 流式计算；本示例落 MySQL，适合 PoC/中小规模

## 8. 跨域与 MyBatis
- 已增加全局 CORS 配置：`CorsConfig`（开发默认允许 *；生产请改为白名单域名）。
- 已增加 MyBatis（不包含 MyBatis-Plus（Spring Boot3 Starter 3.5.16）

## 10. 全量迁移到 MyBatis-Plus
- 已移除 Spring Data JPA（不再使用 Repository），全部 CRUD/查询改为 MyBatis-Plus BaseMapper + Wrapper。
- 设备列表/详情/下发/数据查询、EMQX Auth/ACL、在线离线扫描、MQTT 上报处理均已迁移。
- MQTT ingestion 写入 device_data 仍使用 JdbcTemplate（高吞吐），查询使用 MyBatis-Plus。

### 设备分页
- `GET /api/devices?page=1&size=20&q=&online=&dealerId=&includeDealer=false`
- 返回：`PageResp<DeviceResp>`（records/total/page/size）

## MQTT 启动修复（不阻塞 HTTP）
- MQTT 不再在 Spring 启动阶段阻塞连接；改为 ApplicationReadyEvent 后异步启动。
- 连接失败默认不影响 HTTP 服务（app.mqtt.fail-fast=false）；可用 app.mqtt.fail-fast=true 强制失败。
- 支持 app.mqtt.retry-seconds 重试间隔。


## 性能优化（10k 在线设备）
- MQTT client 改为 HiveMQ MQTT Client（Netty），订阅/发布非阻塞
- device 元信息本地缓存：MQTT ingest 不再每条消息查 device 表
- EMQX HTTP Auth 本地缓存：connect 校验命中缓存后不查库；ACL 不查库
- device_data 批量写入（batch insert），减少 JDBC 往返
- 心跳 last_seen 更新节流（默认 30s 触发一次更新），减少 device 表写放大

### 建议 EMQX 配置
- 对 HTTP Auth/ACL 开启缓存（或降低每次 publish 的回调频率）
- 设置合理的 HTTP 超时（比如 1s）与最大并发，避免堆积导致断连

### 建议 MySQL 索引
- device(product_key, device_id) 唯一/联合索引
- device_data(device_id, ts) 索引


## 实时设备详情（SSE）
### 接口
- `GET /api/devices/{id}/realtime`：SSE 实时推送（snapshot + telemetry/heartbeat/cmd_ack）
- `GET /api/devices/{id}/shadow`：获取 device shadow（缓存的最新 metrics）

### 实现过程
1. MQTT ingest 收到 `v1/{productKey}/{deviceId}/up` 后解析 JSON，提取 `type/ts/metrics`。
2. 写入 `device_data` 历史表（批量 insert），并节流更新 `device.last_seen_at/online`。
3. 将最新 metrics 写入 `DeviceShadowCache`（Caffeine，本地 device shadow）。
4. 通过 `DeviceRealtimeHub` 把事件推送到所有订阅该设备的 SSE 连接（前端详情页）。
5. `DeviceOfflineJob` 定时把 last_seen 超时的设备置为离线。

### 多实例扩展（商用）
- 当前实现为单实例直接可用。
- 多实例时：建议把 MQTT ingest 作为独立消费服务（或只在一个实例启用），并把实时事件写入 Redis PubSub/Kafka，再由每个 API 实例订阅并推送 SSE。
