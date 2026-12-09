# BE-088 网关访问日志库数据所有权收口方案

> 登记：2026-12-08 · 任务卡 [BE-088](../tasks/project-tasks.md) · 状态：待业主裁决 · R0/执笔：ZCode

## 1. 问题

`apex-gateway` 声明 R2DBC 数据源指向 `apex_gateway` 库（`application.yml:56`，`r2dbc:mysql://.../apex_gateway`），且写访问日志的 `R2dbcAccessLogRepository` 注释明确说「异步写入独立库 `apex_gateway.sys_gateway_access_log`」。

但实际建表脚本是 **system 域迁移链的 V60**（`apex-components-parent/apex-system/src/main/resources/db/migration/mysql/V60__create_gateway_access_log.sql`，PG 同源），由 system 服务在 `apex_system` 库中执行。网关默认库 `apex_gateway` 中**没有任何建表来源**，system V92 的孤儿表清理也未包含该表。

因此默认部署下启用访问日志（`GATEWAY_ACCESS_LOG_ENABLED:true`）必然写入失败（表不存在）。**当前因默认关闭而暂未暴露，但这是一个会炸的隐患。**

## 2. 事实

| 项 | 实测证据 |
| --- | --- |
| 网关默认库 | `apex_gateway`（`application.yml:56` `spring.r2dbc.url`） |
| 写表代码 | `R2dbcAccessLogRepository` 注释与实现均指向 `apex_gateway.sys_gateway_access_log` |
| 建表脚本 | system 迁移链 V60 建表、V87 增列；属于 `apex_system` 库 |
| system 服务的库 | `apex_system`（由 `apex-system` 组件的迁移链管理） |
| 默认开关 | `GATEWAY_ACCESS_LOG_ENABLED:false` |
| 数据所有权门禁 | 实测网关声明了数据源却无迁移目录，以 `[KNOWN]` 例外展示不阻断 |

## 3. 候选方案

### 方案 A：网关自有迁移链（推荐）

在 `apex-gateway` 运行模块内建 Flyway 迁移目录，把 `sys_gateway_access_log` 的建表与后续变更收回到网关域：

- 新增 `apex-services-bom/apex-gateway/src/main/resources/db/migration/{mysql,postgresql}/V1__create_gateway_access_log.sql`（内容即 system V60 + V87 的合并形态）
- 网关 `application.yml` 开启 Flyway（`spring.flyway.enabled=true`，库为 `apex_gateway`）
- 从 system 迁移链**移除** V60 与 V87（避免双库各建一份导致冲突）
- 数据所有权门禁移除 `apex-gateway` 的 `[KNOWN]` 例外

**优点**：所有权归位（网关的表由网关管）；独立启停不影响 system；后续网关访问日志演进不必改 system 迁移链。
**代价**：网关需引入 Flyway 依赖并开启迁移（与 system/auth 等其他服务一致）；已有 `apex_system.sys_gateway_access_log` 的历史数据需迁移或接受弃用。

### 方案 B：保留 system 管理，网关改默认库指向 `apex_system`

把网关的默认 `spring.r2dbc.url` 改为 `apex_system`，让表归属与建表来源一致：

- 仅改 `application.yml:56` 的默认 URL 与注释
- 网关不再有自己的独立库，访问日志写入业务主库

**优点**：改动最小（一行配置），无迁移链调整。
**代价**：与 V60 注释声明的「独立库 `apex_gateway` 避免高频写入污染业务主库」的设计意图相悖；访问日志与业务表同库。

## 4. 影响面

| 维度 | 方案 A | 方案 B |
| --- | --- | --- |
| 网关默认库 | `apex_gateway`（不变） | `apex_system` |
| system 迁移链 | 移除 V60/V87 | 不变 |
| 网关需引入 Flyway | 是 | 否 |
| 已有数据 | 需迁出或弃用 | 无影响 |
| 运维 | 网关启动需迁移就绪 | 无新增运维动作 |

## 4.1 实施裁决与关键约束（2026-12-08 落地时补充）

**采用方案 A，但不删除 system 的 V60/V87。** 原因：

Flyway 的 `validate` 会校验「已执行的迁移文件是否仍存在」。若删除 system 的 V60/V87，
**所有已部署的 `apex_system` 库启动时会报 `Detected applied migration not resolved locally`，
服务直接起不来**。这也违反 AGENTS.md「不修改、删除、重排已经执行的历史迁移」。

因此落地形态是**两侧并存**：

| 侧 | 内容 | 说明 |
| --- | --- | --- |
| system | 保留 V60/V87 | 已有库的迁移历史完整，不破坏启动 |
| gateway | 新增 `V1__create_gateway_access_log.sql`（mysql + postgresql） | 幂等建表（`CREATE TABLE IF NOT EXISTS`），与 system 的 V60+V87 等价（16 列 + 4 索引） |

新部署时两边都会建这张表，但都是 `IF NOT EXISTS`，不会冲突。数据所有权门禁会因此把
`sys_gateway_access_log` 判为「被多个服务迁移链定义」——这是本方案的已知代价，需要在
门禁的跨服务同名表白名单中登记（或用网关侧的表名区分）。

**网关引入 JDBC + Flyway**：Flyway 只支持 JDBC，故给网关新增 `spring.datasource`（HikariCP，
最大连接 2）与 Flyway 依赖，与既有 R2DBC 并存、连同一个 `apex_gateway` 库。网关仍是
WebFlux（`GatewayArchTest` 只禁 `javax.servlet`/`jakarta.servlet`，不涉及 JDBC），171 个测试全部通过。

> 若业主更希望「单一迁移链」，则需改走方案 B（网关默认库指向 `apex_system`，不改迁移链），
> 或接受删除 system 迁移的启动风险（需同步为所有已部署库做迁移历史清理）。

### 4.2 索引命名的方言差异（2026-12-09 补）

网关 V1 与 system V60/V87 在**同一方言内**索引名一致，但**跨方言不一致**，这是既有形态：

| 方言 | 索引名 | 来源形态 |
| --- | --- | --- |
| MySQL | `idx_trace_id` / `idx_route_create` / `idx_status` | system V60 在 `CREATE TABLE` 内联 `KEY` |
| PostgreSQL | `idx_gateway_access_log_trace_id` / `_route_create` / `_status` | system V60 用独立 `CREATE INDEX` |

两侧的 `client_id` 复合索引都叫 `idx_sys_gateway_access_log_client`。

`GatewayDualDatabaseMigrationIntegrationTest` 按方言分别断言，不要求跨方言同名——
要求跨方言同名会迫使改动已发布的迁移文件，正是 2026-12-09 事故的成因。

## 5. 建议

推荐 **方案 A**（所有权归位），因为：
- V60 注释明确写了「独立库 `apex_gateway`」，当前实现与该设计相悖；
- 访问日志是网关域资产，不应由 system 迁移链管理；
- 方案 B 虽然改动最小，但把访问日志写进业务主库，与架构意图相反。

但**方案 B 的代价显著更低**（一行配置），若近期无启用访问日志的计划，也可先按 B 止血、待 BE-088 后续再按 A 归位。

请业主裁决：**A（收回到网关自有迁移链）** 或 **B（改默认库指向 apex_system）**。

## 6. 验收与回滚

- 验收：迁移后 `apex_gateway` 库含 `sys_gateway_access_log` 表；访问日志启用后写入成功；`check-service-data-ownership.sh --strict` 无 `[KNOWN]` 例外
- 回滚：`git revert` 撤销迁移与配置改动；历史 `apex_system.sys_gateway_access_log` 保留不动
