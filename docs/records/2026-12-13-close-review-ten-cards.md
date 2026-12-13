# BE-104/105/052/054/057/059/108~111 关闭前独立复核与整改（记录）

- 日期：2026-12-13
- 基线：`dev@6aad4cb5`（三支同点）
- 目的：十张卡从「待复核」流转为「已完成」前，补齐治理规范 §0.9.8 要求的独立 R5 结论
- 关联记录：[BE-104](./2026-12-12-be104-office-legacy-tenant-code.md)、[BE-105](./2026-12-12-be105-office-approval-operator-identity.md)、[四卡解冻](./2026-12-12-be052-054-057-059-unfreeze.md)、[BE-108~111](./2026-12-12-be108-111-review-followups.md)

## 1. 为什么需要补这一次复核

关闭卡片要求同时具备 R5 结论、集成 commit、治理校验、记录索引与台账。逐卡核对后，集成 commit、三支同点、四份记录、台账 #246–#255 均已具备，但 R5 覆盖有五个缺口：

| 卡 | 此前 R5 覆盖 |
| --- | --- |
| BE-104 | 第 4 次 `APPROVE`（四仓储租户隔离与复合游标）+ 第 7 次 `APPROVE_WITH_NITS`（必须修项已整改） |
| BE-105 | 第 5 次 `APPROVE`（五入口身份）+ 第 7 次（拒绝形态文档口径修正） |
| BE-052 / BE-054 | 第 5 次 `APPROVE`（SQL 侧未读过滤、单次验签） |
| BE-059 | 第 4 次 `APPROVE` |
| **BE-057** | **无独立复核**（只由执行者核对了「已修复」结论） |
| **BE-108 / BE-109 / BE-110 / BE-111** | **无独立复核**（第 7 次评审时它们只是建议项，实现后未再评审） |

## 2. 本次复核结论：`REQUEST_CHANGES`

逐卡结论：

| 卡 | 结论 | 要点 |
| --- | --- | --- |
| BE-108 | `APPROVE_WITH_NITS` | `app_id` 取 `office_platform_app.id`（BIGINT 主键）正确，非平台侧 ClientId 字符串；无循环依赖；用例可捕获原两处缺陷（删 `appId` → 插入失败，删回填 → CAS 不命中） |
| BE-109 | `REQUEST_CHANGES` | 见 §3 必须修项 |
| BE-110 | `APPROVE_WITH_NITS` | 两处均绑定登录用户，无其它读 `userId` 的日历入口；缺主体业务码与审批入口不一致 |
| BE-111 | `APPROVE` | 删除确无调用方；`then(Mono.defer(...))` 先校验后查询短路语义保持 |
| BE-057 | `APPROVE_WITH_NITS` | 结论成立，但「写入阶段直接受 90 秒约束」表述不准：写入在独立线程，靠退出等待超时后销毁子进程解阻，总量受 90s+5s 界限；用例能捕获旧缺陷，但不校验进程及后代是否真被销毁 |

## 3. 必须修项与修复

**幂等键未与请求流程绑定（越权重放）** — 位置：`OfficeApprovalService.cancelApproval` 三参重载。

- 缺陷：归属校验只查请求的 `processInstanceId`，随后 `findByTenantAndKey(effectiveKey)` 命中既有记录就直接 `resumeCancel`，而 `resumeCancel` 按记录内的 `processInstanceId` 继续执行。自定义幂等键可跨流程复用，因此：命中他人的 `FAILED` 记录会以其发起人身份重放远端撤销；命中他人的 `REMOTE_CANCELLED` 会完成他人本地状态落库。缺省键 `auto:<processInstanceId>` 可猜，进一步放大风险。
- 修复：命中记录后先核对 `processInstanceId.equals(operation.getProcessInstanceId())`，不一致返回 `NOT_FOUND`，不进入重放分支。
- 用例：新增 `cancelApproval_rejectsIdempotencyKeyBoundToAnotherProcess`——本人是请求流程的发起人、但幂等键命中他人 `REMOTE_CANCELLED` 记录时，断言 `NOT_FOUND`、不调用 `completeCancel`、不触达远端平台。

## 4. 采纳的建议项

- `isCurrentApprover` 对「非空但无法解析」的审批人列表改 fail-closed（原为放行）。空数组仍按「平台动态指定」处理。补用例 `approveProcess_rejectsWhenApproverListIsMalformed`。
- 日历两个查询接口的 OpenAPI `userId` 参数去掉 `required = true`，与「可省略、省略时按登录用户」的实际行为一致。

未采纳（记录为已知限制）：BE-108 的 `findApp` 失败分支无单测（H2 用例直连仓储，Handler 用例全 mock）；BE-110 缺主体业务码与审批入口的 401 不一致（属既有约定，改状态码映射会波及其它入口）；BE-110 `event.getOrganizerId()` 潜在空指针（既有代码，接口未返回空组织者）；BE-057 用例不校验进程销毁（既有用例范围）。

## 5. 验证

| 命令 | 结果 |
| --- | --- |
| 副本 `mvnd -T1 -B -o -pl :apex-office-service -am test '-Dtest=OfficeApprovalServiceTest,OfficeApprovalHandlerTest,OfficeCalendarHandlerTest,OfficeCalendarRouterTest,OfficeIdentityRejectionRouterTest'` | 全部通过 |
| 副本 `spotless:apply` 三处改动文件 | 无需变更（已合规） |
| 副本全仓 `mvnd -T1 -B clean verify` | 见任务盘结果登记 |

## 6. 结论

复核提出的必须修项已修复并补用例，两条建议已采纳。**这构成十张卡关闭所需的独立 R5 依据**：BE-104/105/052/054/059 由前几轮 `APPROVE` 覆盖，BE-057/108/110 由本轮 `APPROVE_WITH_NITS` 覆盖，BE-109 由本轮 `REQUEST_CHANGES` → 必须修项整改后关闭，BE-111 由本轮 `APPROVE` 覆盖。

未验证：真实办公平台联调、真实网关到认证中心的撤销流拉取、生产库历史数据分布与迁移耗时。这些在各自记录中已列为边界，不外推。
