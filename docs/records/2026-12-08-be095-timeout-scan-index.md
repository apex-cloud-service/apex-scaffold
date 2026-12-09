# 2026-12-08 超时扫描租户枚举索引评估与落地（BE-095）

## 1. 背景与目标

BE-093 / BE-094 为超时扫描补上了跨租户枚举（定时任务无请求上下文，`DefaultTenantLineHandler` 会拒绝裸查询），
两条 `SELECT DISTINCT tenant_id` 每 30 秒执行一次。R5 复核时提出建议修项（非阻断）：
`iot_command` 与 `wf_task` 均无 `(tenant_id, status)` 组合索引，随数据量增长可能退化，
登记为 [BE-095](../tasks/project-tasks.md)。

任务卡明确要求：**先在目标环境用 `EXPLAIN` 取证，禁止凭推断直接加索引**。
评估方案与完整取证数据见[方案文档](../specs/2026-12-08-be095-timeout-scan-index-evaluation.md)。

角色：R0 / 执行 ZCode；基线 `dev` @ `34671d31`。R5 已完成两轮复核（首轮 APPROVE_WITH_NITS、次轮 REQUEST_CHANGES），见 §5。

## 2. 取证结果摘要

用本机 Podman 拉起 `mysql:9.0` 与 `postgres:15`，直接执行仓库内真实迁移脚本建表，
两表各灌入 **20 万行 / 2000 个租户**，分两轮数据分布（目标行占 40% 与 10%）做 `EXPLAIN ANALYZE`。

| 表 | 结论 | 关键数据 |
| --- | --- | --- |
| `iot_command` | **加** `(tenant_id, status)` | MySQL：1820ms（40%）/ 156ms（10%）→ 108ms / 66ms，计划变为 `Covering index skip scan for deduplication`；PG：40% 时 70ms → 41ms（Index Only Scan，Heap Fetches=0），10% 时基本持平（高位轻微回退） |
| `wf_task` | **不加** | MySQL：3 种候选索引一律不被选中（现状 51-64ms，`FORCE INDEX` 反而 530ms）；PG：仅 `(status, timeout_at, tenant_id)` 改善 10%（18.2→16.3ms） |

### 2.1 列顺序只有一种可用

MySQL 只接受 `(tenant_id, status)`；`(status, tenant_id)` **完全不被优化器选中**（实测 871ms，仍走全索引扫描）。
PG 两种都可以，且 `(status, tenant_id)` 略优（33ms vs 41ms），但差距仅 8ms。
统一取 `(tenant_id, status)`，避免给同一张高频写入表挂两份索引。

### 2.2 方法学教训：分布决定结论

第一轮只测「目标行占 40%」，据此认为 PG 也从 70ms 改善到 41ms。
补测「目标行占 10%」（贴近生产的「待办是少数」）后才看清：**PG 在真实分布下本就够快（24-29ms），
新索引没有可测改善**；真正的刚需在 MySQL。`wf_task` 的第一轮结论同样被分布问题影响
（当时 PENDING 占 25%、`timeout_at` 非空占 86%），改按 5% PENDING 重测后才得到可用结论。

**取证必须匹配生产的数据分布**，30% vs 40% 这类「看起来差不多」的假设会把结论带偏。

## 3. 改动清单

| 文件 | 改动 |
| --- | --- |
| `apex-components-parent/apex-integration/src/main/resources/db/migration/mysql/V4__add_iot_command_tenant_status_index.sql` | 新增。`CREATE INDEX idx_iot_command_tenant_status ON iot_command (tenant_id, status);` 头注释记录两轮分布的实测数字与列顺序取舍 |
| `.../postgresql/V4__add_iot_command_tenant_status_index.sql` | 新增。同名列同定义，头注释说明 PG 侧的价值主要是「高占比时改善、低占比时不吃亏」，真正刚需在 MySQL |
| `docs/specs/2026-12-08-be095-timeout-scan-index-evaluation.md` | 新增。取证方法、两表两轮分布的完整数据、列顺序取舍、影响面、验收标准 |
| `docs/tasks/project-tasks.md` | BE-095 状态改为「已完成（执行完成，待 R5 复核）」，补执行结果与两处引用 |

`wf_task` 侧**不产生迁移**，结论与证据记录在方案文档与本文。

## 4. 验证证据

| 检查 | 方式 | 结果 |
| --- | --- | --- |
| 迁移按序可执行 | 在 mysql:9.0 / postgres:15 上依次执行 integration V1→V4 | 两库均成功，无报错 |
| 索引建成 | MySQL `SHOW INDEX FROM iot_command` / PG `\di` | 两库均列出 `idx_iot_command_tenant_status`，列序 `tenant_id, status` |
| 索引被采纳 | MySQL `EXPLAIN ANALYZE` | `Covering index skip scan for deduplication on iot_command using idx_iot_command_tenant_status` |
| 与既有索引不冗余 | 对照 `uk_iot_command`、`idx_iot_command_device`、`idx_iot_command_timeout` | 前两者第二列不同、第三者供到期扫描使用，均不构成前缀冗余 |
| 双库版本配对 | `verify-distribution.sh` 第 6 项 | 见 §6 全量门禁 |
| 全量门禁 | `mvnd -T4 -B clean verify` | 见 §6 |

## 5. 未验证项与复核状态

- **R5 已完成两轮复核**：首轮 APPROVE_WITH_NITS（EXPLAIN 结论自洽）；次轮 REQUEST_CHANGES —— 处置 nit 时改写了**已推送的** V4 迁移文件导致 Flyway checksum 漂移，已回退至 `5ac7512e` 原始字节（[事故记录](./2026-12-09-incident-modified-applied-migration.md)）。原「自查」说明作废；
  任务卡状态标为「已完成（执行完成，待 R5 复核）」。
- **未在生产规模验证**：20 万行 / 2000 租户是中型的合成数据；生产若数据量或分布差异很大，收益幅度会变，
  但「MySQL 只接受该列顺序」这一结论与数据量无关。
- **未测写入侧影响**：`iot_command` 多维护一个两列索引的写入开销未做基准测试，属定性判断（远小于每 30 秒全表扫描）。
- **回滚未演练**：已执行环境需要手工 `DROP INDEX` 或追加回滚迁移。

## 6. 全量门禁与 CI

### 6.1 全量门禁

`mvnd -T4 -B clean verify`：

| 项 | 结果 |
| --- | --- |
| 反应堆 | **45 / 45 SUCCESS，0 FAILURE** |
| 测试用例 | **6729 个，0 失败 / 0 错误 / 34 跳过**（聚合 1384 份 surefire + failsafe XML） |
| Spotless / PMD / JaCoCo | 随 `verify` 绑定，全部通过 |
| `IntegrationDualDatabaseMigrationIntegrationTest` | **2 / 2 通过**（真实 MySQL 9 + PostgreSQL 15，V1–V4 全链迁移） |

配套治理门禁：

| 检查 | 结果 |
| --- | --- |
| `bash scripts/governance/verify-docs.sh --strict` | 0 项问题 |
| `bash scripts/governance/check-doc-layout.sh` | 0 项 |
| `bash scripts/ci/check-doc-links.sh` | 966 md / 17 html / 4490 链接，0 断裂 |
| `bash scripts/governance/check-service-data-ownership.sh --strict` | exit=0，135 张表无跨服务重复 |
| `git diff --check` | 干净 |

迁移文件计数实测（用于校正交付基线）：system 92 / auth 23 / workflow 6 / file 7 / office 11 / integration **4** / knowledge 2，MySQL 与 PostgreSQL 各 145，合计 290。

## 7. 回滚方式

`git revert` 本笔提交即可撤掉 V4 迁移文件；**已执行过 V4 的数据库不会自动回滚**（Flyway 的 undo 需商业版），
需手工执行：

```sql
DROP INDEX idx_iot_command_tenant_status ON iot_command;   -- MySQL
DROP INDEX idx_iot_command_tenant_status;                   -- PostgreSQL
```

删索引不影响数据与表结构，也不影响任何查询的正确性（只是回到优化前的执行计划）。
