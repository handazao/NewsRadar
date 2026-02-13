# NewsRadar

NewsRadar 是一个基于 Spring Boot 的 RSS 监测与推送服务，支持去重、过滤、调度与 Telegram 通知。

**功能亮点**

- RSS 源管理与抓取接口
- Redis + MySQL 去重与持久化
- 调度抓取与运行日志
- Telegram 机器人推送
- 简单的 AI 规则判断与摘要接口

**快速开始（Docker Compose）**

1. 准备配置与环境变量。
1. 启动服务。

```bash
# 1) 编辑配置文件与环境变量
cp .env.example .env
# 2) 启动
docker compose up -d --build
```

服务默认监听 `8080`，可访问 `http://localhost:8080`。

**本地开发（Maven）**

1. 启动 MySQL 与 Redis。
1. 更新 `src/main/resources/application.yml` 或通过环境变量覆盖。
1. 运行应用。

```bash
mvn spring-boot:run
```

**常用接口**

- `GET /api/rss/fetch` 拉取全部 RSS 源
- `GET /api/rss/fetch?sources=foo,bar` 拉取指定源
- `GET /api/rss/sources` 查看所有源（含文件与数据库）
- `GET /api/rss/sources/db` 查看数据库源
- `POST /api/rss/sources/db` 新增数据库源
- `PUT /api/rss/sources/db/{id}` 更新数据库源
- `DELETE /api/rss/sources/db/{id}` 删除数据库源
- `POST /api/ai/judge` AI 判断
- `POST /api/ai/summary` AI 摘要

**环境变量说明**
以下变量均为可选，若未设置会使用 `application.yml` 默认值。Docker Compose 会读取 `.env` 并注入到容器环境中。Spring Boot
支持大写下划线形式进行覆盖。

| 变量名                                   | 对应配置                                  | 默认值                                                                     | 说明                   |
|---------------------------------------|---------------------------------------|-------------------------------------------------------------------------|----------------------|
| `SERVER_PORT`                         | `server.port`                         | `8080`                                                                  | HTTP 端口              |
| `SPRING_DATASOURCE_URL`               | `spring.datasource.url`               | `jdbc:mysql://localhost:3306/newsradar?useSSL=false&serverTimezone=UTC` | MySQL 连接             |
| `SPRING_DATASOURCE_USERNAME`          | `spring.datasource.username`          | `root`                                                                  | MySQL 用户名            |
| `SPRING_DATASOURCE_PASSWORD`          | `spring.datasource.password`          | 空                                                                       | MySQL 密码             |
| `SPRING_DATA_REDIS_HOST`              | `spring.data.redis.host`              | `localhost`                                                             | Redis 主机             |
| `SPRING_DATA_REDIS_PORT`              | `spring.data.redis.port`              | `6379`                                                                  | Redis 端口             |
| `SPRING_DATA_REDIS_DATABASE`          | `spring.data.redis.database`          | `0`                                                                     | Redis DB             |
| `SCHEDULER_RSS_DELAY_MINUTES`         | `scheduler.rss.delay-minutes`         | `5`                                                                     | RSS 抓取间隔（分钟）         |
| `SCHEDULER_RSS_INITIAL_DELAY_SECONDS` | `scheduler.rss.initial-delay-seconds` | `10`                                                                    | 启动后首次抓取延迟（秒）         |
| `TELEGRAM_BOT_TOKEN`                  | `telegram.bot-token`                  | 空                                                                       | Telegram Bot Token   |
| `TELEGRAM_BOT_USERNAME`               | `telegram.bot-username`               | 空                                                                       | Telegram Bot 用户名     |
| `TELEGRAM_DEFAULT_CHAT_ID`            | `telegram.default-chat-id`            | 空                                                                       | 默认推送 chat_id         |
| `ALERT_ENABLED`                       | `alert.enabled`                       | `true`                                                                  | 是否启用告警逻辑             |
| `ALERT_TELEGRAM_ENABLED`              | `alert.telegram-enabled`              | `true`                                                                  | 是否启用 Telegram 告警     |
| `RSS_FILTER_WHITELIST`                | `rss.filter.whitelist`                | 空列表                                                                     | 逗号分隔关键词白名单           |
| `RSS_FILTER_BLACKLIST`                | `rss.filter.blacklist`                | 空列表                                                                     | 逗号分隔关键词黑名单           |
| `RSS_SOURCE_FILES`                    | `rss.source-files`                    | `config/rss-sources.json`                                               | 逗号分隔源文件路径            |
| `DEDUP_REDIS_KEY`                     | `dedup.redis-key`                     | `newsradar:dedup:urls`                                                  | 去重 Redis key         |
| `DEDUP_REDIS_TTL`                     | `dedup.redis-ttl`                     | 空                                                                       | 去重 TTL，支持 `PT24H` 格式 |
| `AI_API_KEY`                          | `ai.api-key`                          | 空                                                                       | AI Key（如需对接外部服务）     |

`RSS_FILTER_WHITELIST` 与 `RSS_FILTER_BLACKLIST` 使用逗号分隔，如 `AI,投融资,安全`。

**RSS 源配置**
默认从 `config/rss-sources.json` 加载。示例：

```json
[
  {"name": "Example RSS", "url": "https://example.com/rss.xml", "enabled": false}
]
```

**构建镜像**

```bash
docker build -t newsradar:latest .
```
