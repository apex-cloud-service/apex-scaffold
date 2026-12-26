# apex-infrastructure-messaging（共享消息与事件投递能力）

> 模块坐标：`com.apex.scaffold:apex-infrastructure-messaging` · 打包：`jar` · 上级：`apex-shared-parent`
> 依据：本模块 `pom.xml`（description：共享基础设施能力：messaging）与 `src/main` 实际结构

## 模块定位

共享消息能力模块，封装 RocketMQ 生产者与消费者、领域事件发布与桥接、Outbox 可靠投递以及通知发布，供业务库装配使用。

## 职责边界

- 领域事件：内存事件总线、事件发布实现、事件到 MQ 的桥接与 Outbox 调度。
- 可靠投递：Outbox 实体 / Mapper / 服务 / 调度器，以及 `TransactionalOutboxExecutor` 事务内写入。
- 消息队列：RocketMQ 生产者 / 消费者配置、消费组注册、`@Idempotent` 幂等切面、死信队列处理、积压监控与告警、收发指标。
- 通知：`NotificationService` / `NotificationPublisher` 与广播监听。
- 不负责：业务消息语义与消费逻辑；具体业务库不得复制本模块的 MQ 框架。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-domain` | 复用共享领域事件基类与端口契约 |
| `apex-common` | 复用共享上下文、常量与工具约定 |
| `apex-infrastructure-persistence` | Outbox 实体与 Mapper 所需的持久化基础能力 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com/apex/scaffold/infrastructure/event` | 领域事件总线、发布实现、MQ 桥接与 Outbox 事件记录 |
| `com/apex/scaffold/infrastructure/mq` | RocketMQ 收发配置、幂等切面、死信、积压监控、指标与告警 |
| `com/apex/scaffold/infrastructure/outbox` | Outbox 实体、Mapper、服务与调度器、事务执行器 |
| `com/apex/scaffold/infrastructure/notification` | 通知发布与通知服务契约 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-infrastructure-messaging -am test
```

## 相关文档

- [根 README](../../README.md)
- [MQ 架构](../../docs/02-architecture/legacy/mq-architecture.md)
