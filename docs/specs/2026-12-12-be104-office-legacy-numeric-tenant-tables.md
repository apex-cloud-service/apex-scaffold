# BE-104 · 办公遗留数字租户表的字符串租户收口

> 登记日期：2026-12-12。状态：待复核（工作区改动，未提交）。执行与验证证据见 [修复记录](../records/2026-12-12-be104-office-legacy-tenant-code.md)。

范围是办公库仍以 `BIGINT` 保存租户的四张在用表：`office_calendar_event`（含会议室预约写入的本地事件）、`office_approval_process`、`off_approval_cancel_operation` 与平台消息表 `office_message`，以及 `apex-office`、`apex-office-service` 中对应的实体、PO、仓储、服务与响应。做法沿用 [BE-077 文档域方案](../plans/2026-12-01-office-document-tenant-isolation.md)，该方案当时明确不改审批与日历存储。

不在范围内：认证令牌与各服务的身份中继、跨服务租户解析接口、审批操作人的取值口径（另见 BE-105）、发往第三方平台的请求内容。

## 1. 背景

以下事实来自代码与迁移脚本核对，登记时未在运行环境复现。

- 认证中心签发的是租户编码（`claims.put("tenantId", user.getTenantId())`），平台默认租户编码为 `default`，建租户只校验非空。
- 全平台其余各域的租户列都是字符串，只有上述四张表仍是 `BIGINT`。审批仓储用 `Long.valueOf` 转换编码，非数字编码直接抛错；日历与会议室预约自 BE-099、BE-102 起只接受规范十进制编码，其余返回 `FORBIDDEN`。结果是租户 `default` 与任何非数字编码的租户用不了这四张表承载的功能。
- 平台消息仓储按线程本地租户取数，而办公服务的身份中继只写 Reactor Context；`save` 不写租户，而表上 `tenant_id` 非空。
- 独立复核发现的既有缺陷（**不在本卡范围**）：`office_message.app_id` 是 `BIGINT NOT NULL` 且无默认值，而领域实体 `OfficeMessage` 没有 `appId` 字段、发送请求体也不带应用 ID，写入时该列恒为空；`updateStatus` 又用插入后回读为空的 `version` 做 CAS。因此 `JSON /api/office/messages` 发送与开放消息端点在本次改动前就不可用，与租户列无关。本卡只处理租户隔离与迁移；该写入路径另登记 BE-108，本轮不修 `app_id`/`version`，也不以本卡验收它的可用性。

## 2. 目标

四张表与文档域采用同一口径：以已认证请求的原始租户编码做等值隔离，不再把编码折叠成数值，也不再从线程本地或请求头取租户。

## 3. 影响面

### 模块与代码

| 位置 | 改动 |
| --- | --- |
| `apex-office` `context/TrustedTenant` | 新增。文档、日历、审批、平台消息共用的可信租户入口：只读 Reactor Context 中的原始租户编码，格式为 1 至 64 位字母、数字、下划线或连字符（与列宽对齐，不收点号）。`DocumentTenant` 改为委托该类，BE-099 引入的 `CalendarTenantScope` 删除。 |
| 四个领域实体与 PO | 新增 `tenantCode` 作为权威归属；旧 `tenantId` 保留数值类型只读，PO 两列的更新策略均为不更新。 |
| 四个仓储及其端口 | 端口不再接收数值租户参数。全部读写语句（含按主键的详情、更新与逻辑删除）显式带 `tenant_code` 等值条件，含撤销补偿事务内的两处更新（按 `tenant_code` + `id` + `version` 定位）；写入前先校验实体归属与可信租户一致。 |
| `OfficeCalendarService`、`OfficeMeetingRoomService`、`OfficeApprovalService`、`OfficeMessageService` | 先取可信租户再调用平台或仓储；新记录只写租户编码，历史数值列为空。会议室预约写入会议室自身的字符串租户，占用查询与取消校验按同一编码比对。平台消息的租户绑定与读路径按本规格收口；其写入路径仍受 §1 所述 `app_id`/`version` 既有缺陷阻塞（BE-108）。 |
| `CalendarEventResponse`、`MessageResponse` | 新增权威字段 `tenantCode`；旧 `tenantId` 保留并标注可空、不用于授权。 |

请求路径、查询参数、请求体、权限码与路由不变。

### 数据

办公域追加 MySQL / PostgreSQL 配对迁移 V12，H2 基础脚本同步：

- 四张表各新增 `tenant_code VARCHAR(64)`，按二进制排序规则精确比较（MySQL `utf8mb4_0900_bin`，PostgreSQL `COLLATE "C"`）：区分大小写，不忽略尾部空格。
- 旧 `tenant_id` 放宽为可空，原值与既有索引、唯一键保留。
- 每行至少保留一种租户标识（`CHECK (tenant_id IS NOT NULL OR tenant_code IS NOT NULL)`），不允许出现两种标识都为空的行。
- 按新列补索引：日历、审批流程各一个租户索引；平台消息的 `(tenant_code, send_status)` 与 `(tenant_code, platform)`；撤销编排的唯一键 `(tenant_code, idempotency_key, deleted)` 与两个查询索引。
- 不自动回填。`tenant_code` 为空的行原样保留，不进入正常业务查询，也不按数值回退。

## 4. 兼容性

- 编码形态：`default`、字母数字、数字与带前导零的编码都原样保存并精确比较。`41` 与 `041`、`Acme` 与 `acme` 是不同租户。BE-099、BE-102 中「`041` 这类别名必须拒绝」的口径随之作废。
- 缺少可信租户，或编码格式无效（空白、带点号、超过 64 位、非文本值）时，在任何数据库或平台调用之前以 `FORBIDDEN` 拒绝。只设置线程本地租户、Reactor Context 没有租户的调用同样拒绝。
- 历史数据：升级后只有数值租户的行对所有租户都不可见，包括数字编码的租户，直到凭权威归属证据按行回填。回填前提与只读盘点语句见修复记录；迁移与代码不执行回填。
- 并行与回退：新旧 Office 版本不能在同一张表上并行读写。回退到旧二进制后，旧版本读不到升级后新写入的行；只写数值租户的旧写入仍被数据库接受。

## 5. 回滚方案

代码与用例可整体回退。已执行 V12 的目标库按 Flyway 历史处理，不改写、不删除、不重排迁移文件。V12 只新增列、约束与索引，并放宽一个非空约束，回退二进制后不需要还原表结构。升级前须保留备份。不操作共享或生产数据库。

## 6. 验收标准

- 双库迁移测试（真实 MySQL 9 与 PostgreSQL 15）覆盖全新安装与 V11 升级：列宽与排序规则、数值列可空、无租户标识的行被拒绝、同租户重复幂等键被拒而不同租户同键互不冲突、历史数值与既有索引保留、未绑定行不可见、绑定后仅本租户可见。
- 仓储、服务与路由回归覆盖：`default`、字母数字、数字、带前导零、大小写与尾部空格边界；缺少或格式无效的租户在数据库调用前拒绝；相同组织者、审批人或会议室在不同租户下互不可见；只有数值租户的行即使数字相同也不可见。
- 平台消息的回归限于仓储层的租户绑定与归属校验（`save` 写 `tenant_code`、`tenant_id` 置空、跨租户与未绑定写入被拒、`findById`/`findByPlatformMessageId`/`updateStatus` 按 `tenant_code` 限定），不声称整条 HTTP 发送链可用；写入链的可用性由 BE-108 负责。
- `:apex-office-service -am verify` 零失败，随后全仓 `clean verify`；独立 R5 复核，不由执行者自审。
