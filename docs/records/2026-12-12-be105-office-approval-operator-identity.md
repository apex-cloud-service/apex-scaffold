# BE-105 · 办公审批域操作人绑定登录用户（执行记录）

- 日期：2026-12-12
- 基线：`dev@7cd1bed3` 加当日已在途工作区（含 BE-104）
- 状态：工作区改动，未暂存、未提交、未推送；集成租约 `WAITING`
- 规格：[BE-105 规格](../specs/2026-12-12-be105-office-approval-operator-identity.md)

## 1. 范围

`apex-office-service` 审批路由 `/api/office/approvals` 的五个自助入口：待办列表、发起列表、发起审批、审批动作、已办列表；以及两个请求体 DTO 的操作人字段。

## 2. 改动清单

| 接口 | 修复前 | 修复后 |
| --- | --- | --- |
| `GET /pending` | `approverId` 查询参数必填，按参数查询 | 参数可省略；提供时必须等于登录用户，否则业务码 `FORBIDDEN` |
| `GET /initiated` | `initiatorId` 查询参数必填 | 同上 |
| `POST /` | 请求体 `initiatorId` 必填（`@NotBlank`） | 字段可省略；提供时必须等于登录用户 |
| `POST /{id}/approve` | 请求体 `approverId` 必填（`@NotBlank`） | 字段可省略；提供时必须等于登录用户 |
| `GET /completed` | 缺少主体时通用异常，业务码 `-1` | 缺少主体时业务码 `UNAUTHORIZED`（401）；HTTP 状态码仍为 400，与同类入口一致 |

实现方式：新增私有方法 `currentUser(String declared)`，从 `OfficeRequestIdentity.current()` 取登录用户；声明为空或等于登录用户时按登录用户执行，声明他人时返回 `FORBIDDEN`，缺少主体返回 `UNAUTHORIZED`。五个入口共用同一方法，应用服务签名不变。OpenAPI 的参数/字段说明与必填标记同步更新。

## 3. 验证证据

| 命令 | 结果 |
| --- | --- |
| 隔离副本 `mvnd -T1 -B -o -pl :apex-office-service -am test '-Dtest=com.apex.scaffold.officeservice.**.*Test'` | 469 项，0 失败、1 跳过，BUILD SUCCESS |
| 其中 `OfficeApprovalHandlerTest` | 五个入口覆盖：声明本人、省略声明、缺少主体、声明他人、服务异常、参数校验 |
| 其中 `OfficeIdentityRejectionRouterTest` | 经真实路由与响应写出：缺少主体 `401`、声明他人 `403`、省略/本人时以登录用户调用应用服务，且不触达服务外的路径 |

## 4. 拒绝形态

五个入口的拒绝沿用办公服务既有约定：`RequestHandlerUtil.handleError` 对所有 `BusinessException` 统一输出 **HTTP 400**，拒绝原因在响应体业务码上区分（`UNAUTHORIZED` 401 / `FORBIDDEN` 403）。未改为真 HTTP 401：那会同时改变通知、同步向导等同类入口与既有前端处理，属独立契约变更；OpenAPI 的响应码声明与实际一致。

## 5. 兼容性

- 前端（`apex-admin-web` `src/api/office-approval.ts`、`src/composables/useAgenda.ts`、`src/views/office/approval/index.vue`）当前上送的都是本人 ID（2026-12-12 复核：`useAgenda.ts:102` 取 `userStore.identity.id`；`approval/index.vue:354/435/462/505` 取 `currentUserId`），与绑定登录用户一致，不需要同步发版。
- 以前可以替他人查询、发起或审批的调用现在被拒绝，这是修复目的。没有引入代操作入口。
- 请求体字段由必填改为可选；只上送空串的旧调用按省略处理。

## 6. 未验证与后续

- 未做真实登录态端到端联调（需要认证中心与网关）；路由级用例使用进程内安全上下文。
- 审批域用户标识仍是本系统用户 ID 的字符串形式，第三方平台调用直接上送该标识，没有换算成平台侧身份（对比日历自 BE-038 起有换算）。该功能缺口已登记为 BE-106，不在本卡范围。
- 前端仓库若需要同步更新接口说明（字段改为可选），另行处理，本轮未改前端。

## 7. 回滚方式

只涉及处理器、两个 DTO 与用例，整体回退即可；无迁移、无数据变更。