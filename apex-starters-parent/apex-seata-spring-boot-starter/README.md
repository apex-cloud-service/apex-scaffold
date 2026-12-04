# apex-seata-spring-boot-starter（多模式分布式事务边界）

> 模块坐标：`com.apex.scaffold:apex-seata-spring-boot-starter` · 打包：`jar` · 上级：`apex-starters-parent`
> 依据：本模块 `pom.xml`、`src/main/java`、`src/main/resources` 与 `META-INF/spring/...AutoConfiguration.imports`

## 模块定位

默认关闭的 Seata 分布式事务边界，通过 `apex.seata.mode` 选择 AT/TCC/SAGA/XA。提供受保护的 XID 传播、SAGA 执行器与 Outbox 写入防护。自动配置入口为 `com.apex.scaffold.seata.SeataAutoConfiguration`。

## 职责边界

- `SeataProperties` 承接 `apex.seata` 配置，缺省模式 `AT`。
- `SeataTransactionExecutor` 提供事务执行边界；AT/XA 包装单 JDBC 数据源，TCC 由扫描器代理动作。
- `SeataXidPropagation` 仅允许显式配置的入站路径、来源与独立凭据传播 XID。
- `SeataOutboxGuard` 拒绝在全局事务内写入 Outbox；`SagaExecutor` / `SagaReportOwnership` 支撑 SAGA 模式。
- `src/main/resources/sql/saga/{mysql,postgresql}/seata_state_machine.sql` 提供 SAGA 状态机建表脚本。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 共享基础能力 |

外部依赖：`seata-all` 为 `optional`（排除 `spring-webmvc`）；`spring-boot-starter-webflux`、`spring-boot-starter-aop`、`spring-jdbc`。

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.seata` | 自动配置、属性、事务执行器、XID 传播、SAGA 与 Outbox 防护 |
| `sql/saga/{mysql,postgresql}` | SAGA 状态机建表脚本 |
| `META-INF/spring/...AutoConfiguration.imports` | 注册 `SeataAutoConfiguration` |

## 使用方式

引入依赖：`com.apex.scaffold:apex-seata-spring-boot-starter`（版本由父 POM 统一管理）。

关键开关：`apex.seata.enabled=true`（缺省关闭）；`apex.seata.mode=AT|TCC|SAGA|XA`（缺省 `AT`）；其余包括 `application-id`、`transaction-service-group`、`timeout-millis`、`inbound-path-prefix`、`propagation-secret`、`allowed-origins` 与 `apex.seata.saga.*`。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-seata-spring-boot-starter -am test
```

## 相关文档

- [根 README](../../README.md)
- [Seata 集成](../../docs/05-operations/seata-integration.md)
