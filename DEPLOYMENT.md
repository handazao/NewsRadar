# 生产部署文档

本文档面向生产环境部署 NewsRadar，默认以 Docker/Docker Compose 方式交付。

**前置条件**

- Docker 24+ 与 Docker Compose v2
- 可用的 MySQL 8.x 与 Redis 7.x（可使用 Compose 内置服务或外部托管）
- 具备持久化存储（用于 MySQL 与 Redis）

**部署目录建议结构**

```
newsradar/
  docker-compose.yml
  .env
  config/
    rss-sources.json
```

**步骤 1：准备环境变量**

1. 复制 `.env.example` 为 `.env`。
1. 更新 MySQL、Redis 与 Telegram 参数。

`.env` 中既包含应用的 `SPRING_DATASOURCE_*`，也包含数据库容器需要的 `MYSQL_*` 变量。

**步骤 2：准备 RSS 源文件**
编辑 `config/rss-sources.json`，示例：

```json
[
  {"name": "Example RSS", "url": "https://example.com/rss.xml", "enabled": false}
]
```

**步骤 3：构建并启动**

```bash
docker compose up -d --build
```

**步骤 4：验证**

```bash
curl http://localhost:8080/api/rss/fetch
```

**生产配置建议**

- 为 MySQL 与 Redis 使用独立磁盘或挂载卷。
- 建议设置 `JAVA_OPTS`，例如：

```bash
JAVA_OPTS="-Xms512m -Xmx1024m"
```

- 若对外提供服务，使用反向代理（Nginx/Caddy）与 HTTPS 终端。
- 生产中建议关闭端口直连，只暴露应用或通过网关访问。

**日志与数据**

- MySQL 数据存放于 `mysql_data` 卷。
- Redis 数据存放于 `redis_data` 卷。
- 应用日志通过容器标准输出收集，建议使用日志采集系统。

**升级流程**

1. 更新代码并重新构建镜像。
1. 重新启动服务。

```bash
docker compose up -d --build
```

**安全提醒**

- 请替换默认的数据库账号和密码。
- Telegram Token 与 AI Key 需要通过环境变量注入，避免写入镜像。
