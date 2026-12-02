# system V92 生产发布操作手册（BE-073 / BE-078）

> **适用范围**：在**生产或准生产** `apex_system` 库上线 system V92（收敛删除历史孤儿表与旧 OAuth2 表）。
> **本手册不由仓库自动执行**：生产库访问凭据只由发布方持有，仓库侧仅提供脚本与校验口径。
> **回滚性质**：V92 是 `DROP TABLE`，**不可用 `git revert` 回滚数据**；只能依靠执行前的可还原备份。
> 关联：[BE-073 交接](../records/2026-11-30-be073-handover.md)、[BE-078 执行记录](../records/2026-12-01-be078-datetime-migration.md)。

## 0. 前置条件（缺一不可）

| 项 | 要求 | 核对方式 |
| --- | --- | --- |
| 备份 | 目标库有可还原的物理或逻辑备份，且**已在隔离副本演练过还原** | 发布方书面确认 + 还原演练记录 |
| 归属确认 | 业务方确认 V92 删除的 31 表 + 1 视图在 `apex_system` 内无业务数据、无代码消费 | `check-service-data-ownership.sh` + 业务方确认 |
| 维护窗口 | 已安排窗口；应用侧可停止写入 | 变更单 |
| 会话时区 | 迁移连接与应用连接 `@@session.time_zone` 一致 | 见 §2 第 1 节输出 |
| 复制延迟 | 若有从库，IO/SQL 线程 `Yes` 且 `Seconds_Behind ≤ 30` | 见 §2 第 7 节输出 |
| 应用开关 | `apex.open-app.registry` 必须为 `auth`（`local` 已在 V92 后不可用，装配期直接失败） | 配置核对 |
| OAuth2 端点 | 确认 `apex.features.system-oauth2-endpoints` 保持默认 `false`；如有临时开启须先关闭 | 配置核对 |

## 1. Flyway 执行方式

V92 以**正常迁移**方式执行（不是手工 SQL）：

- 镜像/制品必须包含 `db/migration/mysql/V92__drop_orphan_domain_tables.sql`（或 postgresql 同名件）。
- `spring.flyway.enabled=true` 且 `locations` 指向 `classpath:db/migration/<vendor>`。
- **禁止** `flyway repair`、禁止 `baseline-on-migrate` 给非空未知库打标、禁止 `out-of-order` 回填。

## 2. 执行前只读核查（必须全部通过）

```bash
APEX_DT_DB_HOST=<host:port> \
APEX_DT_DB_USER=<user> \
APEX_DT_DB_PASSWORD='<password>' \
APEX_DT_EXPECT_SESSION_TZ='<期望的会话时区，如 +08:00>' \
  bash scripts/dev/check/preflight-mysql-v92.sh --database apex_system --expect pending
```

**退出码**：`0` 通过 / `1` 存在阻断 / `2` 用法错误 / `3` 数据库查询或连接失败。

脚本逐项检查：会话时区与 `sql_mode`、Flyway 历史（须为 V91、无失败记录）、6 张旧 OAuth2 表与 `v_token_health` 存在性、该批 `TIMESTAMP` 列数、**升级前逐表行数（非空则告警，须业务方确认）**、表规模估算、`innodb_trx` 锁等待与 >60s 长事务、复制延迟。

> 任一 `[FAIL]` 必须处理后重跑；**不要**在告警未确认的情况下执行迁移。

## 3. 执行

1. 停止应用到 `apex_system` 的写入（滚动停服或摘流量）。
2. 部署包含 V92 的制品，由 Flyway 在启动时执行（或按发布方既定迁移任务执行）。
3. 观察迁移日志：应出现 `Migrating schema ... to version "92 - drop orphan domain tables"` 与 `Successfully applied 1 migration`。

## 4. 执行后核查（必须全部通过）

```bash
APEX_DT_DB_HOST=<host:port> APEX_DT_DB_USER=<user> APEX_DT_DB_PASSWORD='<password>' \
  bash scripts/dev/check/preflight-mysql-v92.sh --database apex_system --expect applied
```

脚本断言：当前版本为 **92**、无失败迁移、6 张旧表与 `v_token_health` **均不存在**、该批 `TIMESTAMP` 列数为 **0**。

补充核对（脚本外的应用侧）：
- `/api/v1/open-apps` 开放应用列表可读（`registry=auth` 单源）；
- 旧 `/admin-api/v1/auth/config/oauth2/clients` 不再注册（预期 404/403）；
- 登录、刷新、会话统计、日志查询正常；
- 若使用 PostgreSQL：确认旧表已删且其余 `timestamp without time zone` 列类型未被改动。

## 5. 已知不可回滚项与处置

| 场景 | 处置 |
| --- | --- |
| 迁移后需恢复旧 OAuth2 数据 | 从备份还原到**新库**，或将旧表数据导入认证中心体系；**不要**把字符串/编码字段转回数字 |
| 迁移后应用报缺表 | 立即回滚应用制品到 V91 版本并恢复备份；V92 无法在库内撤销 |
| 需要临时恢复旧 OAuth2 端点 | 可设 `apex.features.system-oauth2-endpoints=true` 恢复路由，但**表已删除，仍不可用**；必须先从备份恢复表 |
| `apex.open-app.registry=local` | 已在装配期阻断；改用 `auth` |

## 6. PostgreSQL 差异

- PG 侧 V92 删除清单与 MySQL 一致（31 表 + 1 视图），`off_*` 六表由 `postgresql/V42` 创建、需显式删除。
- PG 的 `timestamp without time zone` 列**不换型**，本手册的 `TIMESTAMP` 列断言仅适用于 MySQL。
- 核查脚本当前实现 MySQL（`information_schema.columns.data_type='timestamp'`、`SHOW REPLICA STATUS`）；PG 环境请用 `pg_catalog`/`SHOW TimeZone` 等价核对，或参考 `SystemV92ConvergenceIntegrationTest` 的 PG 分支。

## 7. 演练证据（隔离环境，供参考）

在隔离 MySQL 8.0.46 上验证过脚本的四个用例：

| 用例 | 结果 |
| --- | --- |
| `datetime_system --expect applied` | exit 0（无复制连接，正确跳过延迟检查） |
| `v91_fixture --expect pending` | exit 0，逐表打印 6 张旧表行数 |
| `v91_fixture --expect applied` | exit 1，4 项阻断（版本 / 旧表 / 视图 / TIMESTAMP 列） |
| 不存在的库 | exit 3（查询失败显式报错，不静默中止） |

真实双库迁移由 `SystemV92ConvergenceIntegrationTest`（MySQL 9 + PostgreSQL 15，V91→V92 与空库直达、checksum 前缀不变、重复 migrate 零动作）覆盖。

### 全流程演练（可复跑）

`scripts/dev/check/drill-mysql-v92.sh <container> <root-password>` 在隔离容器内一次性走完
「构造 V91 形态库 → pending 核查 → 执行 V92 → applied 核查 → 幂等重跑 → 负向提示」六步。
2026-12-02 在 MySQL 8.0.46 实测六步全通过，输出「演练结论：手册第 2/3/4 节命令序列可照做」。
生产执行前建议先在目标环境的副本库跑一遍本脚本，确认脚本与手册在该环境同样成立。

## 8. 被删对象的新归属（业务方核对用）

下表证明 V92 删除的表并非「功能丢失」，而是数据所有权已迁至独立服务库。核对时逐行确认目标库的对应表已存在且有数据。

| 被删对象（apex_system） | 新归属库 | 权威建表脚本 |
| --- | --- | --- |
| `wf_workflow_definition`、`wf_process_instance`、`wf_task`、`wf_task_history`、`wf_rollback_history`、`wf_approval_record` | `apex_workflow` | `apex-workflow-service` 的 `V1__init_workflow_schema.sql`（MySQL/PG 成对） |
| `office_platform_app`、`office_identity_binding`、`office_organization_mapping`、`office_sync_task`、`office_message`、`office_approval_process`、`office_calendar_event`、`office_document_info` | `apex_office` | `apex-office-service` 的 `V1__init_office_schema.sql` |
| `off_message`、`off_message_template`、`off_message_recipient`、`off_department`、`off_employee`、`off_sync_history` | `apex_office` | `apex-office-service` 的 `V2__create_off_msg_org.sql`（MySQL）/ PG 侧由 `V42__add_office_platform_tables.sql` 创建后由 V92 删除 |
| `oauth2_authorization`、`oauth2_registered_client`、`oauth2_authorization_consent`、`oauth2_scope_permission`、`oauth2_audit_log`、`oauth2_client_secret_history` | `apex_auth` | `apex-auth-service` 的 `V53__create_oauth2_authorization_tables.sql` 等 |
| `biometric_auth`、`device_trust`、`ip_access_control`、`mfa_config` | `apex_auth` | `apex-auth-service` 的 `V50`/`V62` 等 |
| `oauth2_authorization_backup_v` | 无（历史迁移从未创建） | `DROP IF EXISTS` 无副作用 |
| 视图 `v_token_health` | 无（依赖已删表） | 随表一并删除 |

> 代码侧也已核对：`apex-system` 模块内以上表仅剩 `oauth2_registered_client` / `oauth2_authorization_consent` 两处 `@TableName` 映射，均位于默认关闭的 OAuth2 端点组内，正常请求不可达。

