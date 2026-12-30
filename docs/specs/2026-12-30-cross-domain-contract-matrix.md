# 跨域内部契约矩阵（BE-124 W1）

> 状态：2026-12-30 W1 盘点基线；由 `InternalContractRouteSnapshotTest`（25 条路径）与
> `InternalContractSerializationTest`（核心 DTO 字段集合）机器守护。新增/变更内部端点须同步本文件与测试。

## 1. 约束

- 所有跨域调用走 `/internal/v1/**`，不经网关（网关对 `/internal/v1/**` 拒绝）。
- 生产调用沿用既有内部签名、租户与 traceId 透传；本波不改路径、鉴权方式、错误包装（`Result<T>`）与数据库。
- 共享 DTO 位于 `apex-api-contract` 的 `com.apex.scaffold.contract.dto.internal`；现有类不搬迁、不改名、不删字段。
- 业务上下文之间不得直接 import 对方实现包（由 `ContextBoundaryArchTest` 守护）。

## 2. 路径矩阵

| 路径 | 方法 | 提供方 | 主要消费方 | 租户语义 | 鉴权/签名 |
| --- | --- | --- | --- | --- | --- |
| `/internal/v1/users/{accountId}/permissions` | GET | auth | system / 内部权限查询 | 查询参数租户，非活跃/锁定用户返回空集 | 内部签名 / 集群直连 |
| `/internal/v1/tokens/validate` | POST | auth | system 存量令牌校验 | 请求体可选租户，缩小校验范围 | 内部签名 / 集群直连 |
| `/internal/v1/tokens/revocations` | GET | auth | system 撤销流消费 | 受控增量撤销流 | 内部签名 / 集群直连 |
| `/internal/v1/open-apps`（含 `/{clientId}`、`/import`、`/status`、`/reset-secret`） | GET/POST/PUT/DELETE | auth | system 开放应用注册与生命周期 | 租户来自已验证内部调用身份，不读请求体租户 | 内部签名 |
| `/internal/v1/tenants/{code}/status` | GET | system | auth 登录前置校验 | 路径租户编码；未知租户 `exists=false` | 内部签名 / 集群直连 |
| `/internal/v1/tenants/{code}/capabilities` | GET | system | 网关开放接口能力门禁 | 路径租户编码；`unbounded`/`features` 表达订阅 | 内部签名 / 集群直连 |
| `/internal/v1/permissions/check` | GET | system | aggregation 概览权限校验 | 租户与主体由受信参数/上下文确定，fail-closed | 内部签名 |
| `/internal/v1/open-apps/{clientId}/rate-limit-tier` | GET | system | 网关限流档解析 | 按 clientId 查询应用声明档位 | 内部签名 |
| `/internal/v1/org/users/resolve` | POST | system | 组织用户批量解析 | `X-Tenant-Id` 指定目标租户（内部受信头） | 内部签名 |
| `/internal/v1/org` | POST | system | 组织目录内部接口 | 同组织解析链 | 内部签名 |
| `/internal/v1/workflow/stats` | GET | workflow | system / aggregation 只读统计 | 租户参数；只读聚合 | 内部签名 |
| `/internal/v1/workflow/todo/tasks` | GET | workflow | aggregation 统一待办 | 当前用户维度待办，不分页给外部 | 内部签名 |
| `/internal/v1/office/todo` | GET | office | aggregation 统一待办 | 当前用户维度审批/消息待办 | 内部签名 |
| `/internal/v1/office/messages/stats` | GET | office | system 能力用量统计 | 租户参数；只读聚合 | 内部签名 |
| `/internal/v1/notify` | POST | office | system 平台通知发送 | 租户作用域随内部请求透传 | 内部签名 |
| `/internal/v1/file/stats` | GET | file | system / aggregation 统计 | 租户参数；只读聚合 | 内部签名 |
| `/internal/v1/iot/devices/stats` | GET | integration | system / aggregation 统计 | 租户参数；只读聚合 | 内部签名 |
| `/internal/v1/iot/devices/{key}/commands` | POST | integration | 平台/内部设备命令下发 | 设备归属租户校验 | 内部签名 |
| `/internal/v1/iot/mqtt/auth` | POST | integration | EMQX/MQTT 接入认证 | 设备凭据与租户校验 | 内部契约 |
| `/internal/v1/iot/mqtt/acl` | POST | integration | EMQX/MQTT 主题鉴权 | 按设备/租户主题权限 | 内部契约 |
| `/internal/v1/overview` | GET | aggregation | system/前端概览聚合链路 | 租户级只读聚合，权限由 system 权威校验 | 内部签名 |

> 以上 25 条即 `InternalContractRouteSnapshotTest` 的固定集合（含基础路径常量 `/internal/v1/org`）。

## 3. 共享 DTO 字段基线（`apex-api-contract`）

| DTO | 字段基线 |
| --- | --- |
| `UserSnapshotDTO` | `accountId, tenantId, username, nickname, email, deptId, status, createdAt, permissionCodes` |
| `TenantStatusSnapshotDTO` | `exists, status, expired, maxUsers, maxStorageMb`（布尔缺省/显式 null 均为 false） |
| `TokenValidationRequest` | `token, tenantId, source` |
| `TokenValidationDTO` | `valid, reason, accountId, tenantId, clientType, permissionCodes, expiresAt` |
| `UnifiedTodoResponse` | `userId, retrievedAt, degraded, sources`；`SourceSection{status,error,total,items}`；`TodoItem{source,type,title,link,occurredAt,status,refId}` |
| `InternalTodoItem` | `itemType, title, link, occurredAt, status, refId` |
| `OpenAppRegistrationRequest` | `clientId, clientSecret, appName, description, redirectUris, scopes, rateLimitTier, contact, enabled, subjectUserId, subjectValidated` |
| `OpenAppRegistrationResponse` | `clientId, appName, description, redirectUris, scopes, rateLimitTier, contact, enabled, createdAt, clientSecret, subjectUserId` |

## 4. 兼容与回滚

- 本波只新增测试与文档；既有 DTO、内部路径与签名过滤器不改动。
- 回退新增测试/文档提交即可，无数据与运行后果。
