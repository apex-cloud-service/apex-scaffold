# BE-108 / BE-109 / BE-110 / BE-111 复核遗留项修复（执行记录）

- 日期：2026-12-12
- 基线：`dev@7cd1bed3` 加六卡在途改动（BE-104/105/052/054/057/059）
- 状态：工作区改动，未暂存、未提交、未推送；集成租约 `WAITING`
- 关联：[BE-104 记录](./2026-12-12-be104-office-legacy-tenant-code.md)、[四卡解冻记录](./2026-12-12-be052-054-057-059-unfreeze.md)

这四项都是前几轮独立复核中**明确推迟**的遗留缺陷，本轮一次性闭合。六张原卡状态不变，仍为「待复核」。

## 1. BE-108 · 平台消息写入链

**问题**：`office_message.app_id` 为 `BIGINT NOT NULL` 且无默认值，而领域实体 `OfficeMessage` 没有 `appId`、请求体也不带应用 ID，写入时该列恒为空；`updateStatus` 又用插入后回读为空的 `version` 做 CAS，条件恒不命中并抛「消息状态更新冲突」。两条合起来使 `JSON /api/office/messages` 与开放消息端点在本次改动前就不可用。

**改动**：

| 位置 | 改动 |
| --- | --- |
| `OfficeMessage` | 新增 `appId` 字段（对应 `office_platform_app.id`） |
| `OfficeMessageRepositoryImpl.save` | 插入后若 `version` 为空则回读并回填 `version`/`createdAt`/`updatedAt`，使后续 CAS 可用 |
| `OfficeMessageService` | 构造器新增 `OfficeRepository`；发送前按可信租户解析平台应用（`findApp`），解析不到以 `BUSINESS_ERROR` 明确失败，不再写空 `app_id` |

**验证**：新增 `OfficeMessageWriteChainTest`（真实 H2 + 乐观锁插件）——保存后版本非空、`tenant_code` 落库而 `tenant_id` 为空、`app_id` 为解析出的应用主键、`updateStatus` 成功且版本 +1；缺 `app_id` 时数据库非空约束拒绝写入。`OfficeMessageSendServiceTest` 构造参数同步。

## 2. BE-109 · 审批撤销与审批动作的业务归属

**问题**：撤销入口只校验租户，同租户具备 `office:approval:cancel` 的用户可以撤销他人流程；`approveProcess` 不校验操作人是否在当前审批人列表内。

**改动**：

- `OfficeApprovalService` 新增三参重载 `cancelApproval(processInstanceId, idempotencyKey, operatorId)`：`operatorId` 非空时先校验其为流程发起人，不通过抛 `FORBIDDEN`，且校验发生在写编排记录与调用远端之前；旧两参重载保留（内部/兼容调用不做操作人校验）。
- `approveProcess` 增加 `isCurrentApprover` 校验：`currentApproverIds` 非空数组时操作人必须在其中；空数组、空白或解析失败视为「平台动态指定」不拦截（本地发起阶段本就不预置审批人）。
- `OfficeApprovalHandler.cancelApproval` 改为经 `currentUser(null)` 取登录用户后调用三参重载。

**验证**：新增 5 条用例——越权撤销被拒且不触达仓储与平台、发起人可撤销、非当前审批人审批被拒且不触达平台、列表内审批人可推进、空列表放行；`OfficeApprovalHandlerTest` 的撤销用例改为带认证上下文并新增「缺少主体」用例。

## 3. BE-110 · 日历「我的」查询的客户端用户参数

**问题**：`getMyCalendarEvents` 与 `getUpcomingEvents` 直接用查询参数 `userId`，同租户内可查他人日历（同租户 IDOR）。

**改动**：两处改为取登录用户，`userId` 参数降为一致性校验（省略或等于本人放行，声明他人 `FORBIDDEN`，缺主体 `UNAUTHORIZED`）；新增私有方法 `requireSameUser` 复用既有 `getCurrentUserId`。

**验证**：`OfficeCalendarHandlerTest` 补三条用例（声明他人被拒且不触达服务、省略按登录用户、缺主体被拒），原有两条用例补认证上下文；`OfficeCalendarRouterTest` 的 `/my` 与 `/upcoming` 两条路由用例补认证上下文。

## 4. BE-111 · 清理项

- 删除 `OfficeMessageMapper.findFailedMessages`：无调用方的自定义查询，带 `tenant_code` 参数容易误导后续维护。
- `OfficeMeetingRoomService.isRoomAvailable` 去掉未使用的 `tenantId` 参数（占用查询本身已按可信上下文限定），并在注释中写明这一点；三个调用点同步。
- 网关 `epoch` 毫秒与 `LocalDateTime` 往返在亚毫秒精度库上的精度风险**不改**：auth-service 的 Flyway 只指向 `db/migration/mysql`，MySQL `DATETIME` 为秒级，PG 不是受支持运行面。已在前一份记录中列为已知限制。
- 去掉 `findAvailableMeetingRooms` 与 `isAvailable` 中因参数精简而变成未使用的 `scopedTenantId` 绑定，改用 `then(...)` 保持「先校验租户一致、再按可信上下文查询」的顺序；`buildBooking` 与 `cancelBooking` 两处仍需该值写入/核对预订租户，保留。
- 补撤销入口的路由级未认证用例（`DELETE /api/office/approvals/{id}` 缺主体 → HTTP 400 + 业务码 401），使撤销的身份要求也落入「无法失败的验收项」清单之外。
- **修掉归属校验自身的一个漏洞**：`operatorId` 非空但流程不存在时，`findByProcessInstanceId` 返回空流，`flatMap` 不执行，`then(...)` 把空流当作成功放行，等于绕过归属校验。已加 `switchIfEmpty(NOT_FOUND)` 明确拒绝，并补用例 `cancelApproval_rejectsMissingProcessInsteadOfSkippingOwnershipCheck`（断言流程不存在时报 `NOT_FOUND` 且不触达编排仓储与平台）。这是本轮新引入校验的缺陷，在最终全仓验证前发现并修复。

## 5. 验证汇总

| 命令 | 结果 |
| --- | --- |
| 受影响三模块 `mvnd -T2 -B -o -pl :apex-office-service,:apex-auth-service,:apex-gateway -am test` | 反应堆全部 SUCCESS，4:25，0 失败 |
| Spotless `-DspotlessFiles=...`（68 个改动 Java 文件） | 通过；7 个文件格式化后回写。**首轮全仓验证因 `OfficeCalendarRouterTest` 未格式化失败**（我新增用例后未再格式化，属执行者疏漏，非代码缺陷），单独补格式后 `spotless:check` 五模块全过 |
| 全仓 `mvnd -T1 -B clean verify`（含归属校验漏洞修复与补充用例后的最终一轮） | **45/45 SUCCESS，40:34**；XML 口径 Surefire 6430 + Failsafe 426 = **6856** 项，0 失败、0 错误、34 跳过 |

## 6. 未验证与回滚

- 未验证：真实办公平台的消息发送与审批联调（需要平台凭据）；`app_id` 取值口径（取 `office_platform_app.id` 而非平台侧 ClientId 字符串）在真实部署中的数据一致性。
- 回滚：四项均为代码与用例改动，可整体回退；无迁移、无数据变更。BE-109 的三参重载与旧两参重载并存，回退时无需改动调用方。
