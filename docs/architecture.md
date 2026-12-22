# 从 HTTP 请求追到 MyBatis XML

项目用同一个 Spring Boot 镜像运行三种部署。默认 Profile 是 `optimized`。`scripts/start.ps1` 把 `baseline` 或 `optimized` 写入 `MODE`，Compose 再传入 `SPRING_PROFILES_ACTIVE`。`cluster` 使用优化版并将应用实例数设为 2。一次部署只激活一个业务 Profile。

## 可以从哪里开始读代码

| 用例 | 入口和应用逻辑 | 数据访问 |
| --- | --- | --- |
| 用户登录 | [AuthController](../src/main/java/com/example/miaosha/user/controller/AuthController.java) → [AuthService](../src/main/java/com/example/miaosha/user/service/AuthService.java) | [UserMapper.xml](../src/main/resources/mapper/user/UserMapper.xml) |
| 商户查询和券模板 | [MerchantService](../src/main/java/com/example/miaosha/merchant/service/MerchantService.java) 调用数据库或按版本缓存的目录 | [MerchantMapper.xml](../src/main/resources/mapper/merchant/MerchantMapper.xml) |
| 关注和站内消息 | [InboxService](../src/main/java/com/example/miaosha/notification/service/InboxService.java) 同时服务 HTTP 和上新事件 | [InboxMapper.xml](../src/main/resources/mapper/notification/InboxMapper.xml) |
| 活动发布和抢购 | [SeckillController](../src/main/java/com/example/miaosha/seckill/interfaces/SeckillController.java) → [SeckillApplicationService](../src/main/java/com/example/miaosha/seckill/application/SeckillApplicationService.java) | [活动、请求和查询](../src/main/resources/mapper/seckill) |
| 订单查询、关单 | [OrderService](../src/main/java/com/example/miaosha/order/application/OrderService.java) | [订单读写](../src/main/resources/mapper/order) |
| 模拟支付 | [PaymentService](../src/main/java/com/example/miaosha/payment/application/PaymentService.java) | [PaymentMapper.xml](../src/main/resources/mapper/payment/PaymentMapper.xml) |
| 发券、核销、过期 | [VoucherService](../src/main/java/com/example/miaosha/voucher/application/VoucherService.java) | [用户券读写](../src/main/resources/mapper/voucher) |

用户、商户和通知使用传统三层。Controller 解析请求和当前身份，Service 编排业务，Mapper 执行 XML 中的 SQL。商户列表和详情共用 `CatalogReader`，基线版直查，优化版保留空值缓存、逻辑过期和带租约的异步重建。

秒杀、订单、支付和用户券按业务模块分层。以订单为例：

- `interfaces` 负责 HTTP 参数和返回格式。支付入口仍为 `POST /api/me/orders/{id}/mock-pay`，实现放在支付模块。
- `application` 组织用例和事务。只读查询走 `OrderQueries` 投影，保留接口原来的字段名及字符串 ID。
- `domain` 中的 [Order](../src/main/java/com/example/miaosha/order/domain/Order.java) 判断何时可以付款、何时必须关单。[OrderRepository](../src/main/java/com/example/miaosha/order/domain/OrderRepository.java) 声明持久化操作。领域对象不依赖 Spring、MyBatis 或 Redis。
- `infrastructure` 中的 [OrderMapper](../src/main/java/com/example/miaosha/order/infrastructure/persistence/OrderMapper.java) 继承仓储接口，MyBatis 根据 [XML](../src/main/resources/mapper/order/OrderMapper.xml) 创建实现代理。接口为空体是因为方法已在仓储中声明。多参数方法依赖编译参数 `-parameters`，测试会检查参数名和语句绑定。

## 两条建单路径

两版都返回 HTTP 202 和 `requestId`。客户端使用 `GET /api/seckill/result/{id}` 查询，成功后的订单号与请求号相同。重复请求返回 409 和原请求号。

1. **基线单实例**：[BaselineSeckillStrategy](../src/main/java/com/example/miaosha/seckill/application/BaselineSeckillStrategy.java) 用 JVM 同步锁包住数据库事务和提交后的入队。事务检查时段、购买资格和队列容量，通过版本号扣减库存，再保存购买名额和受理记录。进程退出造成内存队列丢失时，[LocalOrderJob](../src/main/java/com/example/miaosha/seckill/application/job/LocalOrderJob.java) 会在队列为空时扫描超过 3 秒的处理中请求。该模式只运行一个应用实例。
2. **优化单实例和双实例**：[reserve.lua](../src/main/resources/lua/reserve.lua) 原子检查时段、购买资格和库存，保存预扣结果并写入 Redis 有序集合。投递任务抢占 15 秒租约后发送 RabbitMQ 消息。消费者按活动和买家加 Redisson 锁，在锁内提交 MySQL 事务，成功后再移除 Redis 重试项。若进程在提交后退出，重复消息会被请求主键拦截。数据库名额或库存冲突时，记录释放任务，由 [release.lua](../src/main/resources/lua/release.lua) 校验原请求号后回补。

两条路径都进入 [OrderPlacement](../src/main/java/com/example/miaosha/seckill/application/OrderPlacement.java)。订单、成功状态和关单事件一起提交。基线版仅在秒杀受理与建单环节使用本地队列，仍需要 Redis 处理会话和 ID，RabbitMQ 处理通知及延迟事件。

## 付款、关单和核销的边界

- 付款和超时关单锁定同一笔订单。支付截止时间前可以支付，达到截止时间后未支付订单可关闭。关闭时归还库存和购买资格，优化版同时写回补事件。
- 记账、支付成功、发券和过期事件共用事务。已支付订单再次付款返回原券号。核销和过期退款锁定同一张券，只有归属正确且未到期的可用券能核销，只有到期未使用的可用券能退款。退款不回补秒杀库存。
- [OutboxJob](../src/main/java/com/example/miaosha/messaging/OutboxJob.java) 使用尝试次数抢占待投递事件，确认发送后删除记录。消息允许重投，消费者需要幂等。[OverdueJob](../src/main/java/com/example/miaosha/messaging/OverdueJob.java) 扫描超期订单和用户券兜底。Redis 全量数据丢失后，尚未落入 MySQL 的预扣任务仍存在丢失风险。

## 回归验证

按 [README](../README.md) 的隔离环境命令运行 `scripts/check.py` 和 `scripts/recovery.py`。后者会停止测试消息代理并强制结束应用，禁止对日常数据环境执行。性能对比及测量范围见 [本轮测试报告](refactor-benchmark.md)。
