# Flashsale

Java 21、Spring Boot 4.2.1 模块化单体。用户通过 Postman 抢购商户优惠券，完成模拟支付、核销、超时关单和到期模拟退款。没有前端，没有真实资金交易。纯后端开发环境。

## Docker 部署

启动 Docker Desktop（Linux 容器），在项目根目录打开 PowerShell。首次构建需要联网下载镜像和 Maven 依赖。Spring Boot、Nginx、MySQL、Redis 和 RabbitMQ 都由 Docker 启动。

### 首次配置开发密码

如果已有 `.env`，保留原文件。新克隆的项目先执行以下命令，再打开 `.env`，在单引号内分别填入 MySQL 和 RabbitMQ 的密码。

```powershell
if (!(Test-Path .env)) { Copy-Item .env.example .env }
```

| 本机 .env 变量 | 服务端变量 | Spring Boot 变量 |
| --- | --- | --- |
| `MIAOSHA_MYSQL_PASSWORD` | `MYSQL_PASSWORD` | `SPRING_DATASOURCE_PASSWORD` |
| `MIAOSHA_RABBITMQ_PASSWORD` | `RABBITMQ_DEFAULT_PASS` | `SPRING_RABBITMQ_PASSWORD` |

Compose 自动读取项目根目录的 `.env`，当前终端的同名环境变量优先。用 `docker compose config --quiet` 检查配置，避免在终端输出密码。Git 忽略 `.env`，只提交空模板 `.env.example`。

初版和优化版默认读取同一份密码配置，数据卷各自独立。复用已有数据卷时，请填写服务中现有的账号密码。仅修改 `.env` 不会更新已有账号的密码。

### 启动服务

| 部署方式 | 启动命令 | Spring Boot 实例数 | 健康检查 |
| --- | --- | ---: | --- |
| 初版 | `./scripts/start.ps1 baseline` | 1 | http://localhost:8081/api/health |
| 优化版（默认） | `./scripts/start.ps1 optimized` | 1 | http://localhost:8080/api/health |
| 优化版集群 | `./scripts/start.ps1 cluster` | 2 | http://localhost:8080/api/health |

初版使用独立的 Compose 项目 `miaosha-baseline` 和数据卷，可与优化版同时运行。优化版单实例和双实例共用 `miaosha` 项目及数据卷，直接执行对应命令即可切换。双实例由 Nginx 分发请求，多次访问健康检查接口可通过 `node` 查看处理请求的实例。

Nginx、MySQL 和 Redis 只向本机发布端口。模拟验证码会出现在应用日志中，请勿将此配置暴露到公网。

本机 Redis 客户端连接 `127.0.0.1`，初版端口为 `6381`，优化版单实例和集群为 `6380`，密码留空。直接运行 Compose 时默认使用 `6380`，并行启动其他项目时请设置不同的 `REDIS_PORT`。容器内仍使用 `redis:6379`。

在 Navicat 中新建 MySQL 连接，主机填 `127.0.0.1`，初版端口为 `3308`，优化版单实例和集群为 `3307`。用户名为 `sale`，密码取自初始化数据库时的 `MIAOSHA_MYSQL_PASSWORD`，数据库为 `miaosha`。直接运行 Compose 时，端口默认是 `3307`，并行启动其他项目时请设置不同的 `MYSQL_PORT`。

| 操作 | 初版 | 优化版单实例或集群 |
| --- | --- | --- |
| 查看日志和验证码 | `docker compose -p miaosha-baseline logs -f app` | `docker compose -p miaosha logs -f app` |
| 停止并移除容器 | `docker compose -p miaosha-baseline down` | `docker compose -p miaosha down` |

MySQL、Redis 和 RabbitMQ 各用独立的命名卷。上述停止命令保留数据卷，重新启动同一项目会复用原数据。

## 第一次用 Postman

1. 导入 [接口集合](docs/miaosha.postman_collection.json) 和 [本地环境](docs/local.postman_environment.json)，选中“天天秒杀本地”。默认 baseUrl 为 http://localhost:8080。初版改为 8081。
2. 发送“商户验证码”。从 app 日志找到 Demo OTP 和手机号 13800000001，把六位数字填到环境变量 shopCode，发送“商户登录”。第二个商户为 13800000002。
3. 发送“用户验证码”，把 13900000001 对应的验证码填到 code，发送“用户登录”。首次登录自动开户。每个手机号 30 秒可发送一次，3 分钟内有效，尝试一次即失效。登录成功自动保存 Token，闲置 30 分钟失效。
4. 依次发送关注、新建券、创建活动、发布、消息。集合会传递编号并设置活动时间。示例售价 7900 分，面值 10000 分，100 张，有效期自支付起 3600 秒。修改或核销接口会改变测试数据。
5. 抢券返回 HTTP 202 和 requestId。重复发送“查询结果”直至 SUCCESS，表示已创建待付订单。PROCESSING 时继续查询，FAILED 时查看 reason。409 表示业务拒绝，重复抢购可取回原编号。下单 15 分钟后仍未付款，系统自动关闭订单，库存和名额可再次使用。
6. 模拟支付后查看核销码并由所属商户核销。若要测试退款，新建一张 validSeconds 为 10 的券，支付后等十几秒再查订单，状态应为 REFUNDED。已付款的券即使过期也不回补库存。用另一个手机号重试同场，验证每人每场一张。

## 代码导航

- [建表脚本](src/main/resources/db/migration/V1.sql) 在启动时幂等执行，含 12 张表和两家商户。并非自动升级旧表结构的迁移工具。
- [架构与调用链](docs/architecture.md) 说明分层、事务和补偿机制。登录、商户、通知采用 Controller → Service → Mapper，秒杀、订单、支付、用户券按领域拆分。
- [MyBatis XML](src/main/resources/mapper) 集中维护应用 SQL。[秒杀入口](src/main/java/com/example/miaosha/seckill/interfaces/SeckillController.java) 调用应用服务，Spring Profile 选择 [基线策略](src/main/java/com/example/miaosha/seckill/application/BaselineSeckillStrategy.java) 或 [优化策略](src/main/java/com/example/miaosha/seckill/application/OptimizedSeckillStrategy.java)。
- [消息与补偿](src/main/java/com/example/miaosha/messaging) 负责发布确认、消费重试、延迟关单和过期退款。消息消费失败重投一次，若仍失败则进入 failed 队列，需排查。
- order、payment、voucher 共用 MySQL 本地事务。时间戳用 Unix 毫秒，价格为分。默认支付时限 PAY_SECONDS=900。延迟消息可能晚到，支付和核销接口独立校验截止时间。
- 边界：应用进程退出可恢复。Redis 存储整体丢失时，尚未进入 RabbitMQ 且只保存在 Redis 的请求无法还原。此时暂停销售、核对数据库与队列后再恢复。当前无自动全量恢复、生产级密钥管理或真实短信通道。

## 自动验收

业务运行只依赖 Docker。辅助脚本另需宿主机 Python 3.11，使用标准库和 Docker CLI。命令在仓库根目录执行。脚本会在指定环境创建活动、账号和订单，直接从测试 Redis 读取验证码。以下 PowerShell 命令放在独立窗口执行，避免环境变量影响后续演示。

```powershell
$env:COMPOSE_PROJECT_NAME='verify-sale'
$env:MYSQL_PORT='3309'
$env:REDIS_PORT='6382'
$env:PORT='18082'
$env:PAY_SECONDS='8'
docker compose up --build -d --scale app=2 --wait
python scripts/check.py
python scripts/recovery.py
docker compose down
```

check.py 覆盖登录、关注、越权、重复发布和抢购、支付失败重试、并发支付幂等、核销互斥、退款、关单与重抢。recovery.py 仅允许指定的隔离项目，会停 RabbitMQ 并强制结束测试应用，重启后重复投递并核对库存。镜像构建运行无需中间件的 JUnit 检查，依赖真实服务的 Spring 上下文测试由 RUN_INTEGRATION=true 显式启用。

## JMeter 压测

参见 [MyBatis 重构前后对比](docs/refactor-benchmark.md) 和 [历史测试报告](docs/benchmark.md)。使用独立项目，脚本会写入专用用户和临时 Token。三种配置逐一执行，避免并行共用 tokens.csv。再次运行使用新的结果前缀。

```powershell
$env:COMPOSE_PROJECT_NAME='demo-bench'
$env:MYSQL_PORT='3310'
$env:REDIS_PORT='6383'
$env:PORT='18081'
$env:MODE='optimized'
docker compose up --build -d --wait
python scripts/bench.py sample1
docker compose up -d --scale app=2 --wait
python scripts/bench.py sample2
docker compose down
$env:COMPOSE_PROJECT_NAME='single-bench'
$env:MYSQL_PORT='3311'
$env:REDIS_PORT='6384'
$env:MODE='baseline'
docker compose up --build -d --wait
python scripts/bench.py sample3
docker compose down
```

JMeter 在容器内运行，原始 .jtl 保存在 perf/jmeter。脚本检查 HTTP 状态、有效订单数、唯一用户数、MySQL 库存及优化版 Redis 库存。HTTP 409 在售罄测试中属于预期业务拒绝。
