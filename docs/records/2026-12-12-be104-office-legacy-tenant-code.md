# BE-104 · 办公遗留数字租户表的字符串租户收口（执行记录）

- 日期：2026-12-12
- 基线：`dev@7cd1bed3`（三支同点）加当日已在途工作区
- 状态：工作区改动，未暂存、未提交、未推送；集成租约 `WAITING`
- 规格：[BE-104 规格](../specs/2026-12-12-be104-office-legacy-numeric-tenant-tables.md)

## 1. 范围

`office_calendar_event`、`office_approval_process`、`off_approval_cancel_operation`、`office_message` 四张表的实体、PO、Mapper、仓储、应用服务与响应，以及办公域 V12 配对迁移与 H2 基础脚本。

## 2. 改动清单

### 共享租户入口

- 新增 `apex-office` `office/context/TrustedTenant`：只读 Reactor Context 中的原始租户编码，格式 `[A-Za-z0-9_-]{1,64}`；缺失或格式无效（空白、带点号、超长、非文本）以 `FORBIDDEN` 拒绝。
- `DocumentTenant.requireCurrent()` 改为委托该类，文档、日历、审批、平台消息共用同一口径；删除 BE-099 的 `CalendarTenantScope`。

### 四张表

| 表 | 实体 / PO | 仓储与服务 |
| --- | --- | --- |
| `office_calendar_event` | `CalendarEvent`、`CalendarEventPO` 新增 `tenantCode`，旧 `tenantId` 只读 | `CalendarEventMapper` 五个查询改 `tenant_code`；`CalendarEventRepositoryImpl` 全部操作按可信租户限定，写入前校验归属；`OfficeCalendarService`、`OfficeMeetingRoomService` 改传字符串租户 |
| `office_approval_process` | `ApprovalProcess`、`ApprovalProcessPO` 同上 | 端口去掉租户参数，`findByConditions`/`countByConditions` 只按上下文；`OfficeApprovalService.initiateApproval` 先取可信租户再调平台 |
| `off_approval_cancel_operation` | `ApprovalCancelOperation`、PO 同上 | 幂等键查询改为按 `tenant_code`；`completeCancel` 补偿事务同样限定租户 |
| `office_message` | `OfficeMessage` 的 `tenantId` 改为 `tenantCode`，PO 新增 `tenantCode` | Mapper 两个自定义查询改 `tenant_code`；仓储 `save`/`updateStatus` 校验归属，查询全部按上下文；`OfficeMessageService.sendMessage` 先绑定租户再落库。**注意**：该表写入路径另有既有缺陷（`app_id NOT NULL` 而实体无该字段、`updateStatus` 用空 `version` 做 CAS），本次未修，另登记 BE-108 |

响应 `CalendarEventResponse`、`MessageResponse` 新增 `tenantCode`，旧 `tenantId` 标注为可空、不用于授权。

### 迁移

- 新增 `V12__scope_office_legacy_tables_by_tenant_code.sql`（MySQL / PostgreSQL 配对）：
  - 四表新增 `tenant_code VARCHAR(64)`，MySQL `utf8mb4_0900_bin`、PostgreSQL `COLLATE "C"`，精确比较；
  - 旧 `tenant_id` 放宽为可空，原值与索引保留；
  - 每表 `CHECK (tenant_id IS NOT NULL OR tenant_code IS NOT NULL)`；
  - 新索引：日历/审批各一个租户索引；平台消息 `(tenant_code, send_status)`、`(tenant_code, platform)`；撤销编排唯一键 `(tenant_code, idempotency_key, deleted)` 与两个查询索引。
- `db/basic-schema.sql` 同步列与同名约束。

### 用例

- 办公模块：`OfficeCalendarEventServiceTest`、`OfficeMeetingRoomServiceTest`、`OfficeApprovalServiceTest`、`ApprovalProcessRepositoryImplTest`、`OfficeRepositoryTest` 全部改为租户编码口径，并新增：缺少/格式无效租户在任何调用前拒绝、只有数值租户的行为不可见、`041`/`default`/`Acme_01` 按原文绑定、跨租户隔离、消息写入归属校验、装配器 `tenantCode` 映射。
- 办公服务模块：`CalendarTenantRangeTest`（真实 H2 表）、`OfficeMeetingRoomBookingIntegrationTest`、`ApprovalCancelOperationRepositoryIntegrationTest`、`OfficeFlywayMigrationTest`（索引清单扩到 V12）、`OfficeDualDatabaseMigrationIntegrationTest`（真实 MySQL 9 + PostgreSQL 15：全新安装与 V11→V12 升级、列宽与排序规则、数值列可空、无标识行被拒、同租户重复幂等键被拒、索引保留、未绑定行不可见、绑定后仅本租户可见）。

## 3. 验证证据

| 命令 | 结果 |
| --- | --- |
| 隔离副本 `mvnd -T1 -B -o -pl :apex-office-service -am test-compile` | BUILD SUCCESS |
| 隔离副本 `mvnd -T1 -B -o -pl :apex-office-service -am test '-Dtest=com.apex.scaffold.office.**.*Test,com.apex.scaffold.officeservice.**.*Test'` | `apex-office` 250 项、`apex-office-service` 455 项，0 失败。**该行是 `-Dtest` 过滤跑**；四卡解冻记录与台账里的 `251 + 474` 是解除过滤后的全量跑，两者口径不同、不矛盾 |
| 隔离副本 `mvnd -T2 -B -o -pl :apex-office-service -am verify` | 反应堆 13/13 SUCCESS，4:24；控制台聚合 453 个测试类 3106 项，0 失败、0 错误、跳过 20（含 Spotless、PMD、JaCoCo、doclint）。该次非 `clean`，按 XML 求和会混入陈留报告，故只采用控制台聚合；全仓 `clean` 口径见下一行 |
| Spotless `-DspotlessFiles=...` 仅改动文件 | 通过；14 个文件格式化后回写 |
| 隔离副本全仓 `mvnd -T1 -B clean verify`（含本轮全部六卡改动） | 45/45 SUCCESS，40:51；XML 口径 Surefire 6413 + Failsafe 425 = 6838，0 失败、0 错误、34 跳过；较基线 6772 增加 66 项 |

说明：`apex-office-service` 的 `OfficeDualDatabaseMigrationIntegrationTest` 在容器内拉起 `mysql:9.0` 与 `postgres:15`，本轮两次参数化均通过（全新安装、V11 升级）。

## 4. 只读盘点与回填前提

只读盘点（不修改数据，按表统计未绑定行）：

```sql
SELECT 'calendar' AS tbl, COUNT(*) AS unbound FROM office_calendar_event
 WHERE tenant_code IS NULL AND tenant_id IS NOT NULL
UNION ALL SELECT 'approval', COUNT(*) FROM office_approval_process
 WHERE tenant_code IS NULL AND tenant_id IS NOT NULL
UNION ALL SELECT 'cancel_operation', COUNT(*) FROM off_approval_cancel_operation
 WHERE tenant_code IS NULL AND tenant_id IS NOT NULL
UNION ALL SELECT 'message', COUNT(*) FROM office_message
 WHERE tenant_code IS NULL AND tenant_id IS NOT NULL;
```

回填前提（全部满足才可按行回填，且只能由数据所有者执行）：

1. 每张表的历史数值租户能凭权威证据（认证中心租户表、审计记录或业务单据）一一映射到唯一字符串租户编码；
2. 同一数值租户在同一表内不出现映射到多个编码的冲突；
3. 回填使用 `UPDATE ... SET tenant_code = ? WHERE id = ? AND tenant_code IS NULL` 逐行执行，并在备份上演练；
4. 回填后重跑只读盘点，`unbound` 全部为 0；再用租户编码查询验证可见性。

本轮不执行任何回填。

### 升级窗口的行为变化与操作要求

历史行在 `tenant_code` 为空期间对所有租户不可见，以下三类行为会改变，升级前须由业务方确认：

1. **在途撤销记录**：`off_approval_cancel_operation` 中处于 `PENDING`/`REMOTE_CANCELLED` 的历史行不可见，`findByTenantAndKey` 会落空并新建记录，从而**再次调用远端撤销**。升级要求：先排空撤销请求（确认无 PENDING/REMOTE_CANCELLED 记录或已完成补偿），回填 `tenant_code` 后再放开写入。盘点语句：

   ```sql
   SELECT status, COUNT(*) FROM off_approval_cancel_operation
    WHERE tenant_code IS NULL AND status IN ('PENDING','REMOTE_CANCELLED') GROUP BY status;
   ```

2. **会议室预约占用**：历史预约的日历事件 `tenant_code` 为空后不再参与占用判断，同一时间段的历史占用会被视为空闲。回填前应暂停会议室预约，或由业务方书面接受该窗口。
3. **审批与消息列表/详情**：历史审批流程与历史平台消息从列表和详情中消失（不是删除，数据仍在）。回填后恢复可见。

回填完成、上述盘点全部为 0 后，才能放开对应功能的写入。

## 5. 影响面与运行边界

- 行为变化：`default`、字母数字、带前导零与大小写不同的编码都是各自独立的合法租户；BE-099、BE-102 中「仅规范十进制编码可用」的口径随之作废（BE-099 规格已加取代说明）。
- 历史数据：升级后只有数值租户的行对所有租户都不可见，包括数字编码租户，直到按第 4 节回填。
- 部署：新旧 Office 版本不能在同一张表上并行读写；回退旧二进制后旧版本读不到升级后新写入的行。
- 未验证：真实办公平台联调、真实业务库的历史数据分布、生产负载下的迁移耗时。容器内双库迁移只验证 DDL 与查询语义。
- 平台消息写入链不可用（`app_id` 恒空、`version` CAS 恒不命中）是本次改动前就存在的缺陷，独立复核发现并登记为 BE-108；本卡对 `office_message` 的验收限于租户绑定与读路径，不声称 `JSON /api/office/messages` 可用。

## 6. 回滚方式

代码、用例与文档整体回退即可；V12 只新增列、约束与索引并放宽一个非空约束，回退二进制后无需还原表结构。已执行 V12 的库按 Flyway 历史处理，不改写、不删除、不重排迁移文件。升级前须保留备份；不操作共享或生产数据库。