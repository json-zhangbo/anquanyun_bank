# message（消息服务）

Spring Boot + Spring RabbitMQ 消息服务工程，同时作为第三方 EVO/ICC 平台的鉴权代理：凭据只保存在 Java 后端，前端不接触 clientSecret / username / password。

> 本工程由原 `bankand` 工程改名而来，Java 包名仍为 `com.bankand`（内部实现不变），工程名 / 应用名 / jar 名已统一改为 `message`。

## 环境要求

- JDK 17+
- Maven 3.6+（或使用 IDE 内置 Maven）

## RabbitMQ 连接

默认连接 `47.92.80.247:5672`，vhost `/`，账号 `aqadmin`。可通过环境变量覆盖：

| 环境变量 | 默认值 |
|---|---|
| `RABBITMQ_HOST` | 47.92.80.247 |
| `RABBITMQ_PORT` | 5672 |
| `RABBITMQ_USER` | aqadmin |
| `RABBITMQ_PASSWORD` | AqRb_eq6xsbcti7 |
| `RABBITMQ_VHOST` | / |

## EVO 平台鉴权

凭据配置在 `application.yml` 的 `evo.api` 下，可用环境变量覆盖（`EVO_URL` / `EVO_CLIENT_ID` / `EVO_CLIENT_SECRET` / `EVO_USERNAME` / `EVO_PASSWORD`）。

后端完成完整鉴权流程：获取公钥 → RSA(PKCS#1 v1.5) 加密密码 → `extend/token` 取 `access_token`，并在内存中缓存（提前 60 秒过期）。平台为自签证书且用 IP 访问，`EvoAuthService` 对单次连接关闭证书/主机名校验（等同 Node 版 `rejectUnauthorized:false`），不影响其他 HTTPS 连接。

接口：

- `GET /api/evo/token` → `{ accessToken, tokenType, expireAt }`
- `GET /api/evo/status` → `{ tokenReady, expireAt }`（不下发 token）

## 平台账号配置读取

智联卫士、建大仁科的账号密码配置在 `application.yml` 的 `platform.accounts` 下，可用环境变量覆盖（`ZLWS_USERNAME` / `ZLWS_PASSWORD` / `ZLWS_BASE_URL`、`JDRC_USERNAME` / `JDRC_PASSWORD` / `JDRC_BASE_URL`）。

内部接口（不在 `/api/**` 下，不受 HMAC 过滤器影响）：

- `GET /internal/platform-accounts` — 读取全部平台账号
- `GET /internal/platform-accounts/{id}` — 读取单个平台账号，`id` 为 `zlws` 或 `jdrc`

安全规则：

- `app.internal-token` 为空时，仅允许本机 `127.0.0.1` / `::1` 访问。
- 远程调用需配置 `APP_INTERNAL_TOKEN`，并在请求头带 `X-Internal-Token`。
- 接口会返回明文密码，请不要暴露到公网或写入前端代码。

智联卫士初始密码需登录后到 `https://admin.zhilianweishi.com/` 的「个人信息」修改；修改后同步更新 yml 或环境变量。

## EVO 事件订阅

`EvoEventService` 调用 `POST /evo-apigw/evo-event/1.0.0/subscribe/mqinfo` 完成事件订阅，监听地址指向本服务的 `POST /sm/report/alarm`（EVO 平台需能访问该地址，配置项 `EVO_MONITOR_BASE_URL` / `EVO_MONITOR_PATH`；订阅者名称 `EVO_SUBSYSTEM_NAME`）。默认订阅 `alarm` + `state`，请求体按文档带齐 `subscribeAll` / `domainSubscribe` / `scheme` / `eventType` / `grades` 等字段。

接口：

- `POST /api/evo/event/subscribe` — 订阅；可选请求体 `{"categories":["alarm","state","business","perception"]}`
- `DELETE /api/evo/event/subscribe` — 按订阅者名称取消订阅
- `POST /sm/report/alarm` — EVO 事件推送接收端点（无鉴权，JSON）
- `GET /api/evo/event/received` — 查看最近收到的推送事件（最多 200 条）

## 多品牌传感器 MQ 设计

### 拓扑（部署到 47.92.80.247 后自动声明）

- 交换机：`sensor.data.exchange`（Topic、持久化）
- routing key：`sensor.<品牌短码>.<传感器类型短码>.<设备ID>`，例：`sensor.zlws.smoke.DEV_001`
- 品牌短码：`智联卫士 → zlws`、`建大仁川 → jdrc`
- 传感器类型短码：

  | 传感器 | 短码 |
  |---|---|
  | 电流传感器 | `current` |
  | 控烟报警器 | `smoke-control` |
  | 智能烟感 | `smoke` |
  | 智能温湿度传感器 | `temp-humidity` |
  | 智能水浸报警器 | `water-leak` |

- 队列：
  - `sensor.data.queue` ← `sensor.#`：业务处理，并发 2~5，manual ack，5 分钟未消费转死信
  - `sensor.archive.queue` ← `sensor.#`：全量归档，不设 TTL
  - `sensor.dlq` ← `sensor.dlx`（routing key `sensor.dlq`）：失败/超时消息
- 统一信封：`messageId / brand / sensorType / deviceId / value / unit / timestamp / receivedAt / raw`；`brand`、`sensorType` 保留中文原名，消息头同时携带 `brandCode`、`sensorTypeCode`。

### 接入方式

1. **HTTP 统一接入（推荐）**：品牌网关 `POST /api/ingest/{brand}`，可带 `X-Api-Key` 头做品牌级鉴权；批量用 `/api/ingest/{brand}/batch`。
2. **AMQP 直连**：支持 AMQP 的品牌可直接向 `sensor.data.exchange` 按上述 routing key 发布；给每个品牌分配独立账号并限制可发布的 routing key 即可隔离。

品牌字段映射在 `application.yml` 的 `sensor.mq.brands.*` 中配置点分路径（如 `data.sensors.0.value`）；未配置的品牌按常见键名递归猜测，可先接入再精细化。

### 接口

- `POST /api/ingest/{brand}` — 单条上报，`{brand}` 可用中文名（URL 编码）或短码，如 `智联卫士`、`zlws`、`建大仁川`、`jdrc`
- `POST /api/ingest/{brand}/batch` — 批量上报（数组或 `data`/`records`/`items` 数组）
- `GET /api/ingest/received` — 最近 200 条接入记录

### 扩展点

- 新增品牌：`sensor.mq.brands` 增加映射（必要时配置 api-key），无需改代码。
- 品牌专属处理：新增 `sensor.<brand>.queue` 绑定 `sensor.<brand>.#` 并挂独立消费者。
- 按传感器类型分流：绑定 `sensor.*.<type>.#` 到专属队列。
- 归档持久化：在 `SensorArchiveListener` 中接入时序库/ES/对象存储。

## 统一鉴权

**所有 `/api/**` 接口**均已启用 HMAC-SHA256 签名校验，由 `UnifiedAuthFilter` 统一处理。放行清单：文档页（`/docs/**`、`/swagger-ui/**`、`/v3/api-docs`）和 EVO 回调（`/sm/report/alarm`）。

- 必带请求头：`X-Timestamp`（秒级）、`X-Nonce`（唯一随机串）、`X-Signature`
- 签名原文：`X-Timestamp 原样字符串 + "\n" + X-Nonce + "\n" + 原始 body`，GET/DELETE 等无 body 请求用空串
- 签名值：`Base64(HMAC-SHA256(secret, 签名原文))`，也接受 hex
- 时间偏差 ±300 秒，nonce 缓存 300 秒防重放，失败返回 401
- 密钥来源：
  - `/api/thirdparty/push/**` → `thirdparty.auth.platforms.<平台短码>.secret`（zlws/jdrc 原有密钥不变）
  - Vue 前端（`X-Client-Id: vue`）→ `app.auth.web-secret`（环境变量 `APP_WEB_SECRET`）
  - 其他 `/api/**` → `app.auth.secret`（环境变量 `APP_API_SECRET`）
- `X-Client-Id` 头用于区分密钥：不传或传其他值用全局密钥，传 `vue` 用前端专用密钥；同时用于日志和 nonce 去重
- multipart 图片上传的签名 body 按空串计算（文件内容不参与签名），请求仍需带上述三个头

## 第三方平台推送接收

通用接收端点：接收、解析后立即归一化发布到 RabbitMQ，再应答第三方平台。

- `POST /api/thirdparty/push` — 平台名取 `X-Platform` 头，未传记为 `default`
- `POST /api/thirdparty/push/{platform}` — 平台名在路径上
- `GET /api/thirdparty/recent` — 最近 200 条原始报文（联调排查用）

- 兼容 JSON 与非 JSON：JSON 解析为 `JsonNode`，其他报文原样保留。
- 保留全部请求头和 query 参数（已剔除 `Authorization`）以便后续做签名校验。
- 立即返回 `{success:true, data:{id}}`，`id` 可用于去重和链路追踪。
- 数据经 `ThirdPartyPushService.store(...)` 按平台归一化后发布到 `sensor.data.exchange`，routing key 为 `sensor.<平台短码>.<类型短码>.<设备ID>`，同时进入 `sensor.data.queue`（处理）和 `sensor.archive.queue`（归档）。
- 收到的原始报文会完整打印到日志，并单独写入 `/opt/message/logs/thirdparty-received.log`（按天滚动，保留 30 天）；应用主日志仍在 `logs/app.log`。
- 内存队列仅用于排查，`GET /api/thirdparty/recent` 可查看每条消息对应的 `routingKey`。

### 签名鉴权

`POST /api/thirdparty/push/**` 已启用 HMAC-SHA256 签名校验（`GET /api/thirdparty/recent` 不受影响）。

公网 HTTPS 地址（自签名证书，需客户端信任或跳过校验）：

```
https://47.92.80.247/api/thirdparty/push/{platform}
```

证书：`/opt/message/certs/message-selfsigned.crt`（有效期 10 年，含 IP SAN）。配置脚本 `deploy-https.ps1`。

第三方推送需带请求头：

| 头 | 说明 |
|---|---|
| `X-Timestamp` | 当前 Unix 时间戳（秒，毫秒也可） |
| `X-Nonce` | 每次请求唯一的随机串 |
| `X-Signature` | `Base64(HMAC-SHA256(secret, timestamp + "\n" + nonce + "\n" + rawBody))`，也接受 hex |

- 签名原文中的 `timestamp` 必须是 `X-Timestamp` 头的**原样字符串**，body 是**原始报文**（未重新序列化）。
- 服务端允许时间偏差 ±300 秒，nonce 缓存 300 秒防重放。
- 密钥按平台配置在 `thirdparty.auth.platforms.<短码>.secret`，环境变量 `THIRDPARTY_SECRET_ZLWS` / `THIRDPARTY_SECRET_JDRC`。
- 校验失败返回 401；关闭鉴权可设 `thirdparty.auth.enabled=false`。

#### 智联卫士来源 IP 白名单（免签名）

`POST /api/thirdparty/push/zlws` 支持来源 IP 白名单：命中白名单的请求直接放行，**无需携带签名请求头，即使未配置密钥也可推送**；未命中则仍走完整 HMAC 校验。仅对 `zlws` 生效，不影响其他平台。

- 配置项：`thirdparty.auth.platforms.zlws.whitelist-ips`，环境变量 `THIRDPARTY_WHITELIST_IPS_ZLWS`，默认 `47.107.98.138`（智联卫士出口 IP）。
- 取值为逗号分隔的 IP / CIDR 列表，支持 IPv4 / IPv6，例如 `THIRDPARTY_WHITELIST_IPS_ZLWS=203.0.113.10,203.0.113.0/24`；置空则全部需要签名。
- 来源 IP 默认取直连地址；经 Nginx 等反向代理时，仅当直连地址命中 `thirdparty.auth.trusted-proxies`（环境变量 `THIRDPARTY_TRUSTED_PROXIES`，默认 `127.0.0.1,::1`）才采用 `X-Forwarded-For` 中最右侧有效 IP，其余来源的该头直接忽略，防止伪造。
- 白名单命中时日志输出 `[Auth] zlws 来源 IP 白名单放行`，便于核对放行记录。

## 前端小盒子设备上报

独立于第三方平台推送的接收端点，收到后**发布到专用 RabbitMQ 拓扑**：

- `POST /api/box/push` — 设备名取 `X-Device-Id` 头，未传记为 `unknown`
- `POST /api/box/push/{deviceId}` — 设备名在路径上
- `GET /api/box/recent` — 最近 200 条上报记录（联调排查）

HTTPS 地址：`https://47.92.80.247/api/box/push/{deviceId}`；HTTP 地址：`http://47.92.80.247:8090/api/box/push/{deviceId}`。

- 兼容 JSON 与非 JSON，保留全部请求头和 query 参数（剔除 `Authorization`）
- 返回 `{"success":true,"data":{"id":"..."}}`
- 原始报文完整写入 `/opt/message/logs/box-received.log`（按天滚动，保留 30 天）
- `BoxPushService.store(...)` 将报文发布到 RabbitMQ

### 小盒子 MQ 拓扑

- 交换机：`box.data.exchange`（Topic、持久化）
- routing key：`box.<设备ID>.<上报类型>`，如 `box.magecube-a99e89.alarm_event`
- 队列：
  - `box.data.queue` ← `box.#`：业务处理，并发 2~5，manual ack，5 分钟超时转死信
  - `box.archive.queue` ← `box.#`：全量归档，不设 TTL
  - `box.dlq` ← `box.dlx`（`box.dlq`）：失败/超时消息
- 消息头携带 `messageId` / `deviceId` / `reportType`

### 图片上传

- `POST /api/box/upload/{deviceId}` — multipart 上传，表单字段名为 `file`
- `POST /api/box/image/{deviceId}` — 原始二进制上传，`Content-Type` 为 `image/jpeg` / `image/png` 等，body 直接是图片字节
- 支持 jpg / png / gif / webp / bmp，单张最大 10MB
- 文件保存到 `/opt/aqyun/images/{deviceId}/{yyyy-MM-dd}/{uuid}.{ext}`
- 返回 `url`（如 `/uploads/BOX001/2026-12-15/xxx.jpg`），完整访问地址为 `https://47.92.80.247/uploads/BOX001/2026-12-15/xxx.jpg`
- 上传日志写入 `/opt/message/logs/box-received.log`
- 业务存储入口在 `BoxImageService.afterSave(...)` 的 TODO 处

## 在线接口文档

- **静态文档页（推荐，纯 HTML 无 JS 依赖）**：`https://47.92.80.247/docs/`
- Swagger UI：`https://47.92.80.247/swagger-ui/index.html`
- OpenAPI JSON：`https://47.92.80.247/v3/api-docs`

文档按「第三方平台推送 / 小盒子设备上报 / 传感器数据接入 / 统一消息查询」分组，包含签名规则、请求参数说明和返回结构，可直接在线调试。文档地址无需鉴权。

## 查看接收到的消息（从 MQ 拉取）

统一入口 `GET /api/messages/received`：**主动从 RabbitMQ 展示队列拉取**消息（方案2），按接收时间倒序。

- `type`：来源过滤，`box` / `thirdparty` / `sensor` / `evo`（`thirdparty` 归一化后进 sensor exchange，为 `sensor` 别名），不传为全部
- `limit`：最多拉取条数，默认 200，总数精确控制不会超
- 返回：`{success, code, message, data:{mode:"rabbitmq-receive", total, limit, items}}`，每条含 `source`、`sourceLabel`、`id`、`subject`、`receivedAt`、`routingKey`、`payload`
- 该接口在 `/api/**` 下，需带 HMAC 三头；Vue 前端带 `X-Client-Id: vue` 使用前端专用密钥

**MQ 拓扑（展示专用队列，与业务解耦）**

应用启动声明三个持久化展示队列，分别绑定到各业务 exchange 的 `#`（fan-out 复制一份），业务消费者的队列不受影响：

- `message.display.box.queue` ← `box.data.exchange`
- `message.display.sensor.queue` ← `sensor.data.exchange`（含第三方归一化消息）
- `message.display.evo.queue` ← `evo.event.exchange`

**注意：拉取即消费**。`RabbitTemplate.receive()` 取走的消息会从展示队列永久移除，接口采用 round-robin 从三类队列各取一条，保证各类消息都有机会展示。多次调用同一条消息不会重复出现；业务处理/归档/DLQ 队列不受影响。展示队列需有消息才有返回，若为空 `items` 为空数组。

## 运行

```bash
mvn spring-boot:run
```

启动后自动声明上述 `sensor.*` 拓扑，以及 EVO 事件拓扑与展示队列。

## 网页日志面板

浏览器打开 `https://47.92.80.247/logs/index.html`（自签名证书，需信任），输入内部访问令牌（`app.internal-token`，环境变量 `APP_INTERNAL_TOKEN`）即可查看：

- 第三方推送原始报文：最新在前，最多 100 条，每 5 秒自动刷新
- 鉴权事件：白名单放行 / 签名校验失败，最多 50 条，失败记录红色标注
- 服务状态与服务器时间

数据接口 `GET /logs/api/overview` 不在 `/api/**` 下，不走 HMAC 签名，由 `X-Internal-Token` 请求头校验；令牌留空时仅允许本机访问。页面是 jar 内静态资源，随部署自动更新，无需额外配置 Nginx。

## 测试

```bash
curl -X POST "http://localhost:8090/api/ingest/zlws" -H "Content-Type: application/json" -d '{"deviceNo":"DEV_001","deviceType":"智能烟感","data":{"value":12.5,"unit":"%"},"time":"2026-12-15T10:00:00Z"}'
curl -X POST "http://localhost:8090/api/thirdparty/push/zlws" -H "Content-Type: application/json" -d '{"deviceNo":"DEV_001","value":12.5}'
curl "http://localhost:8090/api/ingest/received"
curl "http://localhost:8090/api/thirdparty/recent"
curl "http://localhost:8090/api/messages/received?limit=50"
curl "http://localhost:8090/api/messages/received?type=box"
curl "http://localhost:8090/api/evo/token"
```

## 工程结构

```
src/main/java/com/bankand/
├── BankandApplication.java              # 启动类
├── common/Result.java                   # 统一响应结构
├── model/SensorData.java                # 传感器统一信封
├── model/ThirdPartyMessage.java         # 第三方推送原始消息
├── adapter/BrandAdapter.java            # 品牌适配器接口
├── adapter/ConfigurableBrandAdapter.java# 配置驱动的字段映射与兜底猜测
├── adapter/BrandAdapterRegistry.java    # 品牌注册表
├── config/SensorMqConfig.java           # 传感器 MQ 拓扑声明
├── config/SensorMqProperties.java       # 传感器配置绑定
├── config/EvoProperties.java            # EVO 配置绑定
├── service/SensorDataPublisher.java     # 传感器数据发布（按品牌/类型路由）
├── service/SensorIngestStore.java       # 最近接入记录缓存
├── service/ThirdPartyPushService.java   # 第三方推送接收（store 方法留 TODO）
├── service/EvoAuthService.java          # EVO 鉴权（公钥→RSA→token，带缓存）
├── controller/SensorIngestController.java # 多品牌接入端点
├── controller/ThirdPartyPushController.java # 第三方平台推送接收端点
├── controller/MessageController.java    # 消息测试接口
├── controller/EvoController.java        # EVO token / status 接口
├── listener/SensorProcessListener.java  # 业务处理消费者
├── listener/SensorArchiveListener.java  # 全量归档消费者
├── listener/SensorDlqListener.java      # 死信消费者
└── listener/MessageListener.java        # 基础 MQ 消费者
src/main/resources/application.yml       # 连接与业务配置
```
