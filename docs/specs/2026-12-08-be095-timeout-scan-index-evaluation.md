# BE-095 超时扫描租户枚举索引评估与落地（iot_command / wf_task）

> 登记：2026-12-08 · 任务卡 [BE-095](../tasks/project-tasks.md) · R0/执行：ZCode

## 1. 背景与目标

BE-093 / BE-094 为超时扫描补上了跨租户枚举（定时任务无请求上下文，不能用租户拦截器），
两条查询每 30 秒执行一次：

```sql
-- integration：DeviceCommandRepositoryImpl.listTenantsWithPendingCommands()
SELECT DISTINCT tenant_id FROM iot_command
 WHERE status IN ('PENDING', 'SENT') AND tenant_id IS NOT NULL;

-- workflow：TimeoutTaskScanAdapter.listTenantsWithPendingTasks()
SELECT DISTINCT tenant_id FROM wf_task
 WHERE status = 'PENDING' AND timeout_at IS NOT NULL AND tenant_id IS NOT NULL;
```

任务卡 BE-095 登记时的判断是「两表均无 `(tenant_id, status)` 组合索引，随数据量增长将退化为大范围扫描」，
但**明确要求先在目标环境用 `EXPLAIN` 取证，禁止凭推断直接加索引**。本文记录实测过程与结论。

## 2. 取证方法

| 项 | 做法 |
| --- | --- |
| 环境 | 本机 Podman 拉起 `mysql:9.0` 与 `postgres:15`（与默认 Failsafe 双库迁移测试同版本） |
| 建表 | 直接执行仓库内真实迁移脚本：integration `V2__init_iot_device_schema.sql`、workflow `V1__init_workflow_schema.sql`，再执行候选的 V4 索引迁移 |
| 数据量 | 两表各 **20 万行 / 2000 个租户** |
| 数据分布 | 两轮：① 目标行占 40%（压力场景）② 目标行占 10%（贴近生产的「待办是少数」）。**分布对结论有决定性影响**，见 §3.2 的方法学教训 |
| 取证手段 | MySQL `EXPLAIN ANALYZE`（实际耗时 + 行数）；PostgreSQL `EXPLAIN (ANALYZE, BUFFERS)`，3 次取稳定值 |
| 候选索引 | A `(tenant_id, status)`、B `(status, tenant_id)`；`wf_task` 另测 3 列 `(tenant_id, status, timeout_at)` 与 `(status, timeout_at, tenant_id)` |

## 3. 实测结果

### 3.1 iot_command

**MySQL**（20 万行；两轮分布均测）：

| 索引 | 目标行 40%（8 万） | 目标行 10%（2 万） | 执行计划 |
| --- | ---: | ---: | --- |
| 现状（无新索引） | **1820 ms** | **156 ms** | `Index scan on uk_iot_command`（全索引扫 20 万行） |
| A `(tenant_id, status)` | **108 ms** | **66 ms** | **`Covering index skip scan for deduplication`** |
| B `(status, tenant_id)` | 871 ms（未被选中） | — | 仍走 `uk_iot_command` |

MySQL 上候选 A 是唯一有效方案：被识别为「覆盖索引 + 跳过扫描去重」，正是 `SELECT DISTINCT` 枚举的最优形态；
候选 B **完全不被优化器选中**。10% 分布下 A 仍有 2.4 倍收益。

**PostgreSQL**（20 万行；两轮分布均测）：

| 索引 | 目标行 40% | 目标行 10% | 执行计划 |
| --- | ---: | ---: | --- |
| 现状（无新索引） | **70 ms**（Bitmap Heap Scan，hit=2983） | **24 – 29 ms** | `Bitmap Index Scan on idx_iot_command_timeout` |
| A `(tenant_id, status)` | **38 – 43 ms**（Index Only Scan，Heap Fetches=0） | **27 – 40 ms**（与基线 24-29ms 基本持平、高位有轻微回退；`enable_bitmapscan=off` 强制时 43 ms 明显更慢） | 视代价选择 |
| B `(status, tenant_id)` | 33 – 35 ms | — | Index Only Scan |

PG 的表现依赖分布：目标行占比高（40%）时新索引明显更快；
占比低（10%，更接近生产）时 PG 的 bitmap 方案已经很优（24-29ms），新索引**没有可测改善**。

### 3.2 方法学教训：第一轮结论被不真实的分布带偏

第一轮只用了 40% 待处理的分布，据此得出「PG 也从 70ms 改善到 41ms」。
补充 10% 分布后才看清：**40% 是一个不真实的压力场景**（生产中待处理命令/任务是少数），
PG 在真实分布下本就够快，新索引的价值主要落在 MySQL。

`wf_task` 的第一轮结论同样被分布问题影响：当时 PENDING 占 25%、`timeout_at` 非空占 86%，
候选索引全都不被选中；改按 5% PENDING + 仅 PENDING 行有 `timeout_at` 重测后才得到可用结论。

### 3.3 wf_task —— 双库均无需加索引

**MySQL**（20 万行 / 1 万 PENDING，5% 分布，3 次）：

| 索引 | 实际耗时 |
| --- | ---: |
| 现状 `idx_wf_task_status_assignee(status, assignee_id)` | **51 – 64 ms** |
| A `(tenant_id, status)` | 同计划，未被选中（45 – 47 ms，噪声） |
| 3 列 `(tenant_id, status, timeout_at)` | 未被选中；`FORCE INDEX` 反而更差（530 ms，索引全扫 20 万行） |
| 3 列 `(status, timeout_at, tenant_id)` | 未被选中 |

**PostgreSQL**（同上，3 次）：

| 索引 | 耗时 |
| --- | ---: |
| 现状（`BitmapAnd` 组合 `idx_wf_task_timeout` + `idx_wf_task_status_assignee`） | **18.1 – 18.2 ms** |
| 3 列 `(tenant_id, status, timeout_at)` | 未被选中，18.2 ms |
| 3 列 `(status, timeout_at, tenant_id)` | 走新索引，16.3 ms（改善 10%，不显著） |

`wf_task` 现状能撑住的原因：`idx_wf_task_status_assignee` 的 status 前缀已能定位目标行，
且 PENDING 占比低、回表量可控；PG 还能 BitmapAnd 组合两个单列索引。
新增索引在 MySQL 上一律不被选中，在 PG 上只换来 10%，不值得承担写入放大。

### 3.4 结论

| 表 | 是否加索引 | 依据 |
| --- | --- | --- |
| `iot_command` | **加** `(tenant_id, status)` | MySQL 双轮分布均有显著收益（1820→108ms / 156→66ms），且是唯一被优化器采纳的顺序；PG 在该顺序下走 Index Only Scan，高占比时更快、低占比时基本持平（高位有轻微回退） |
| `wf_task` | **不加** | MySQL 优化器一律不选新索引（现状 51-64ms 可接受）；PG 仅改善 10%；写入放大不值 |

## 4. 落地设计（仅 iot_command）

### 4.1 列顺序的选择

MySQL 只认 A（`tenant_id, status`），PG 两种都可用且 B 略优。取舍：**统一取 A**，理由：

1. MySQL 上 B **完全不被选中**（实测 871ms，仍走全索引扫描）；A 是 MySQL 唯一有效方案。
2. PG 上 A 也走 `Index Only Scan`（Heap Fetches=0），高占比时 41ms 优于基线 70ms；低占比时与基线基本持平（实测 27-40ms vs 基线 24-29ms，高位有轻微回退）。
3. 若为两种方言各建一个索引，等于给同一张高频写入表挂两份索引，写入放大翻倍 —— 不划算。

### 4.2 与既有索引的关系

| 索引 | 列 | 与新增的关系 |
| --- | --- | --- |
| `uk_iot_command` | `(tenant_id, command_id)` UNIQUE | 前缀相同、第二列不同，不能互相替代 |
| `idx_iot_command_device` | `(tenant_id, device_key, create_time)` | 前缀相同、第二列不同 |
| `idx_iot_command_timeout` | `(status, timeout_at)` | 供 `findDueTimeout()` 的到期扫描使用，**保留不动** |

新增 `idx_iot_command_tenant_status (tenant_id, status)` 与上述三者都不构成前缀冗余。

### 4.3 迁移脚本

| 文件 | 内容 |
| --- | --- |
| `apex-components-parent/apex-integration/src/main/resources/db/migration/mysql/V4__add_iot_command_tenant_status_index.sql` | `CREATE INDEX idx_iot_command_tenant_status ON iot_command (tenant_id, status);` |
| `.../postgresql/V4__add_iot_command_tenant_status_index.sql` | 同名列同定义 |

`wf_task` 侧**不产生迁移**，结论与证据记录在本文与变更记录中。

## 5. 影响面

| 维度 | 影响 |
| --- | --- |
| 接口 | 无变更 |
| 数据 | 仅新增索引，不改表结构、不改数据 |
| 写入性能 | `iot_command` 每次写入多维护一个两列索引；该表写入由设备命令驱动，单次写入的索引维护成本远小于每 30 秒全表扫描 |
| 升级 | Flyway 追加 V4，不触碰 V1–V3 历史迁移 |
| 回滚 | `git revert` 迁移文件；已执行环境需手工 `DROP INDEX idx_iot_command_tenant_status`，或追加回滚迁移 |

## 6. 验收标准与实测结果

| 项 | 标准 | 结果 |
| --- | --- | --- |
| EXPLAIN 取证 | 真实 MySQL 9.0 / PostgreSQL 15，不得凭推断 | 已完成，见 §3 |
| 迁移可执行 | 两库按序执行 V1–V4 成功，索引建成 | 实跑通过，`SHOW INDEX` / `\di` 均列出 `idx_iot_command_tenant_status`。「可重复执行」按 Flyway 版本表口径：同一版本只跑一次；MySQL 的 `CREATE INDEX` 无 `IF NOT EXISTS`，脚本本身不幂等（PG 侧已补 `IF NOT EXISTS`） |
| 索引被采纳 | MySQL 执行计划显示走新索引 | `Covering index skip scan for deduplication on iot_command using idx_iot_command_tenant_status` |
| 迁移双库配对 | `verify-distribution.sh` 第 6 项 integration 域版本集合一致 | 通过（实测「apex-integration 4 个版本配对，最新 V4」） |
| 全量门禁 | `mvnd -T4 -B clean verify` 45/45 SUCCESS | 通过（45/45 SUCCESS，6729 用例 0 失败） |
| 独立复核 | R5 `APPROVE` | 已完成两轮：首轮 APPROVE_WITH_NITS；次轮 REQUEST_CHANGES（V4 文件被改写导致 checksum 漂移，已回退至原始字节，见[事故记录](../records/2026-12-09-incident-modified-applied-migration.md)） |

## 7. 明确不做的事

- **不**用「加索引」替代 BE-093 / BE-094 已完成的语义修复（跨租户枚举 + 逐租户上下文装配）。
  索引只降低枚举查询成本，租户隔离语义由那两个任务负责。
- **不**给 `wf_task` 加索引（§3.3 实测结论）。
- **不**改 `iot_command` 已有索引的定义或顺序。
- **不**为 PostgreSQL 单独选 `(status, tenant_id)`（§4.1 的取舍理由）。
