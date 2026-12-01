# BE-078 · 日期时间接口与 MySQL 列迁移

关联前端任务：`apex-admin-web` FE-035。执行基线 `4eeda335263d9414c12a95a03d73fa5e5e6ed73e`，不消费原工作区 BE-073 等未提交的修改。

## 持久化

- on-disk Flyway 历史冻结。核对七域基线的真实 schema；在 auth V65 后追加 V66 配对迁移，MySQL 仅修改审核清单中的列，PG 现有 `timestamp without time zone` 保留。对实际列非候选的其他域不新增空迁移。
- 迁移连接采用与应用连接旧列读写一致的会话时区，开发、验收和实际发布均分别核对 `@@session.time_zone`；不能把 JVM 或 `serverTimezone` 当作 SQL 会话的时区证据。迁移执行只保留 `TIMESTAMP` 现有墙钟表现及字段精度、默认、自动更新、NULL、约束。对多个读写时区或非标准结构先阻断发布并制定数据对账方案，不假定固定 UTC/上海对所有环境等价。
- **system 收敛轨（业主 2026-12-01 选定）：**走 BE-073 的 V92 退役 6 张旧 OAuth2 表与 `v_token_health` 视图，而非保留表改型。V92 为成对 MySQL/PostgreSQL 迁移，`DROP ... IF EXISTS` 幂等；不占用新版本、不修改已应用历史、不使用 `repair`。`apex.features.system-oauth2-endpoints` 默认值翻转为 `false`，旧 `/oauth2/**` 与客户端管理端点默认不注册；前端 `system/auth` 的 OAuth2 页签改为只读迁移提示，客户端能力由 `/api/v1/open-apps`（开放平台）承接。已应用 V92 的环境只做核验，不重建表；需要保留旧 OAuth 数据的环境须在发布层阻止 V92 自动执行并另立独立变更，不能静默跳过版本或伪造历史。
- **发布前终态门禁：**`SystemV92ConvergenceIntegrationTest` 在真实 MySQL 与 PostgreSQL 上分别覆盖「V91 → V92 升级」与「空库直达 V92」，断言 30 张孤儿表与视图不存在、MySQL 该批 `TIMESTAMP` 列为 0、Flyway 历史全部成功且重复迁移零动作。

- SQL 类型、JDBC 映射和每列语义分别核对。业务墙钟时间继续用 `LocalDateTime`；令牌、撤销游标和签名的时钟语义、时间单位与比较边界不变。对已有 `(6)`、`(3)` 等列不降低精度。本次不修复 BE-059 的同秒游标批边界问题。

## HTTP 过渡

| 响应 | 新字段 | 原字段 |
| --- | --- | --- |
| 运行日志 | `datetime`，无偏移 ISO 本地时间，保留毫秒 | `timestamp` 保持原空格格式 |
| 统一业务日志、在线会话统计 | `datetime`，无偏移 ISO 本地时间 | `timestamp` 类型与值保持不变 |
| 五类管理监控快照 | `datetime`，同一采样时刻的 UTC ISO 字符串 | `timestamp` 继续是毫秒；Redis 秒级字段不换单位 |

业务查询的原日期时间参数保持兼容。禁止全局替换 Jackson、改变 JWT/OAuth、第三方协议、机器游标和有效时长。

## 验证与恢复

隔离 MySQL/PostgreSQL 比对全新与上一版本升级，检查列结构、代表数据保真、默认与自动更新、原有索引、稳定时区、2038 后写读与 Flyway 校验和。检查应用 JDBC/HTTP 和真实网关关键链路；跳过项单独登记。生产不在执行范围，运维需先盘点表行数、DDL 锁、空间、复制延迟和备份还原；代码回滚不等于撤销 DDL，新写入超出 2038 后不可无损缩窄回旧类型。
