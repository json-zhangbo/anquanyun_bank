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

## EVO 事件订阅

`EvoEventService` 调用 `POST /evo-apigw/evo-event/1.0.0/subscribe/mqinfo` 完成事件订阅，监听地址指向本服务的 `POST /sm/report/alarm`（EVO 平台需能访问该地址，配置项 `EVO_MONITOR_BASE_URL` / `EVO_MONITOR_PATH`；订阅者名称 `EVO_SUBSYSTEM_NAME`）。默认订阅 `alarm` + `state`，请求体按文档带齐 `subscribeAll` / `domainSubscribe` / `scheme` / `eventType` / `grades` 等字段。

接口：

- `POST /api/evo/event/subscribe` — 订阅；可选请求体 `{"categories":["alarm","state","business","perception"]}`
- `DELETE /api/evo/event/subscribe` — 按订阅者名称取消订阅
- `POST /sm/report/alarm` — EVO 事件推送接收端点（无鉴权，JSON）
- `GET /api/evo/event/received` — 查看最近收到的推送事件（最多 200 条）

## 运行

```bash
mvn spring-boot:run
```

启动后自动声明持久化交换机 `bankand.exchange`、队列 `bankand.queue` 及绑定关系（routing key: `bankand.routing`）。

## 测试

```bash
curl -X POST "http://localhost:8090/api/messages/send?content=hello"
curl "http://localhost:8090/api/evo/token"
```

## 工程结构

```
src/main/java/com/bankand/
├── BankandApplication.java           # 启动类
├── config/RabbitMQConfig.java        # 队列/交换机/绑定声明
├── config/EvoProperties.java         # EVO 配置绑定
├── service/MessageProducer.java      # RabbitMQ 生产者
├── service/EvoAuthService.java       # EVO 鉴权（公钥→RSA→token，带缓存）
├── listener/MessageListener.java     # RabbitMQ 消费者
└── controller/MessageController.java # 消息测试接口
└── controller/EvoController.java     # EVO token / status 接口
src/main/resources/application.yml    # 连接与业务配置
```
