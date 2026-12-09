# 2026-12-09 改写已部署迁移文件的事故与处置（BE-095 V4）

## 1. 事故摘要

| 项 | 内容 |
| --- | --- |
| 发生时间 | 2026-12-09，提交 `cd6f6446` |
| 涉及文件 | `apex-components-parent/apex-integration/src/main/resources/db/migration/{mysql,postgresql}/V4__add_iot_command_tenant_status_index.sql` |
| 性质 | **修改已推送至 `dev`/`test`/`master` 且可能已在环境中执行的 Flyway 迁移文件** |
| 违反条款 | AGENTS.md 附录 A「不修改、删除、重排已经执行的历史迁移」；`docs/08-project-management/delivery/delivery-scope.md` §4「已执行迁移禁止修改或重排，破坏 Flyway checksum 会导致存量环境启动失败」 |
| 发现方式 | 独立 R5 第二轮复验（实测复现 checksum mismatch） |
| 严重度 | **高**（可导致存量 `apex_integration` 库升级后 `apex-integration-service` 启动失败） |

## 2. 事实链

1. `5ac7512e`（BE-095 原始实现）新增 V4 迁移，该提交已推送到三支（`git branch -r --contains 5ac7512e` 确认）。
2. `cd6f6446` 在处置 R5 首轮的 nit「V4 非幂等」时，改动了同一文件的**内容**：
   - `postgresql/V4`：`CREATE INDEX` → `CREATE INDEX IF NOT EXISTS`
   - `mysql/V4`：追加 2 行解释性注释
3. 文件校验和随之变化：

   | 方言 | `5ac7512e` | `cd6f6446` |
   | --- | --- | --- |
   | postgresql | `9061dda3` | `4572c733` |
   | mysql | `a0c945bf` | `b042cd14` |

4. **关键认知**：Flyway checksum 覆盖整个文件内容，**连注释都计入**。所以「只加两行注释」同样会破坏校验和——这是本轮踩坑的核心。
5. R5 用旧文件先 `migrate`、再用新文件 `validate`，实测复现：
   ```
   Migration checksum mismatch for migration version 4
   -> Applied to database : 52393563
   -> Resolved locally    : 1842360372
   ```
6. 后果：任何已执行过 `5ac7512e` 版本 V4 的 `apex_integration` 库，升级到 `cd6f6446` 后，
   `apex-integration-service` 启动时 Spring Boot 默认的 `validate-on-migrate`（该模块 `application.yml` 未关闭）
   会抛 `FlywayValidateException`，**服务起不来**。

## 3. 责任与反思

**这是我的执行错误，不是 R5 的建议错误。** R5 首轮的 nit 原文是「要么补 `IF NOT EXISTS`，要么在记录里说明「可重复执行」被解释为「全新链一次跑通」」——
它给了两个选项，我在**文件已推送三支之后**选了前者，而正确的选择只有后者。

更深层的问题：我在处置 nit 时只考虑了「技术上是否正确」，没有先问「这个文件是否已经对外发布」。
处置已发布产物的任何改动，都必须先确认发布状态再决定能不能动。

## 4. 处置

### 4.1 立即回退（已完成）

```bash
git checkout 5ac7512e -- <mysql V4> <postgresql V4>
```

回退后逐字节校验与 `5ac7512e` 一致：

| 方言 | 回退后 | 结论 |
| --- | --- | --- |
| mysql | `a0c945bf` | 与原始一致 |
| postgresql | `9061dda3` | 与原始一致 |

即 checksum 恢复到原始值，已部署环境升级不会再报 mismatch。

### 4.2 「PG 幂等」诉求的替代处置

既然不能改 V4，该诉求按 R5 给的第二个选项处理：**在文档中说明幂等口径**，不改迁移文件。
`docs/specs/2026-12-08-be095-timeout-scan-index-evaluation.md` §6 已写明：

> 「可重复执行」按 Flyway 版本表口径：同一版本只跑一次；MySQL 的 `CREATE INDEX` 无 `IF NOT EXISTS`，
> 脚本本身不幂等（PG 侧同理，`pg` 也不在已执行文件上补 `IF NOT EXISTS`）。

若将来确需真正的 SQL 级幂等，只能**新增**一个 V5 迁移（不改 V4）。

### 4.3 未执行的备选方案及理由

| 方案 | 为何不采用 |
| --- | --- |
| 保留改动 + 要求所有环境 `flyway repair` | 需要运维逐环境介入；且与「不得修改已执行迁移」的仓规直接冲突。用一个需要人工兜底的改动去解决一个纯文档问题，代价不对等 |

### 4.4 残余风险窗口（R5 三轮复验补充）

**`cd6f6446`（漂移版 V4）曾在三支上存在约 88 分钟（14:01–15:29）**。

- 若某环境在这 88 分钟内拉取并执行了漂移版 V4，本次回退对它反而是破坏：
  它的 `flyway_schema_history` 记录的是漂移版 checksum（PG `4572c733` / MySQL `b042cd14`），
  而回退后本地是原始字节，会报 `Migration checksum mismatch for migration version 4`。
- R5 用漂移版字节做了对照实验，确认该场景确实会报错：

  ```
  STEP1 apply(cd6f6446 drifted bytes) -> 4
  STEP2 validate(HEAD) -> FAILED: Migration checksum mismatch for migration version 4
  ```

**判定**：窗口极短（88 分钟）且 `cd6f6446` 未打任何发布标签、未发布交付包，实际有环境执行漂移版的
概率很低；但**不能假设为零**。若确有环境在该窗口内拉取过，需对该库执行 `flyway repair`
（重建 `flyway_schema_history` 的 checksum 记录）后再升级。此处如实登记，供运维排查。

## 5. 教训固化

1. **已推送到 `dev`/`test`/`master` 的迁移文件视为「已发布」**，任何改动（含注释、格式）都不允许。
   nit 类诉求若涉及已发布迁移，只能新增迁移或改文档。
2. **Flyway checksum 包含注释**，所以「仅仅加个注释说明」也是破坏性变更。
3. 处置 nit 前先问一句：「这个文件已经发出去过吗？」

## 6. 验证

| 检查 | 结果 |
| --- | --- |
| V4 文件逐字节回退 | mysql `a0c945bf57` / postgresql `9061dda35b`，与 `5ac7512e` 完全一致（原始、暂存、工作区三处 hash 相同） |
| `mvnd -T4 -B clean verify` | **45 / 45 SUCCESS，0 FAILURE** |
| 测试用例 | **6729 个，0 失败 / 0 错误 / 34 跳过** |
| `verify-docs.sh --strict` | 0 项问题 |
| `check-doc-links.sh` | 4511 链接 0 断裂 |

> 注：`clean verify` 覆盖了 integration 域的双库迁移测试（含 V4 在真实 MySQL 9 / PostgreSQL 15 上执行），
> 证明回退后的原始 V4 仍能正确执行。

## 7. 相关

- 任务卡：[BE-095](../tasks/project-tasks.md)
- 复核记录：[2026-12-09-pending-review-third-party-verification.md](../reviews/2026-12-09-pending-review-third-party-verification.md) §3.5
- 台账：#217（本轮）、#218（本次事故处置）