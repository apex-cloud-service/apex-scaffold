# BE-059 · 撤销流复合游标 `(revoked_at, id)`

> 登记日期：2026-12-12。状态：待复核（工作区改动，未提交）。执行与验证证据见 [修复记录](../records/2026-12-12-be052-054-057-059-unfreeze.md)。

范围：认证中心撤销流 `GET /internal/v1/tokens/revocations` 的游标语义，以及网关 `RevocationCacheService` 的拉取与游标推进。不改变撤销记录的写入路径、令牌校验、租户隔离与网关鉴权行为，不新增迁移。

## 1. 背景

- `auth_token.revoked_at` 是 `DATETIME`（V66 由 `TIMESTAMP` 归一），MySQL 默认秒级精度。撤销流查询用 `revoked_at > since` 并以 `LIMIT` 截断，按 `revoked_at` 升序。
- 同一秒内撤销的令牌超过单批上限时，被截断的剩余记录与游标处于同一秒，后续批次用 `revoked_at > since` 永远取不到，网关本地撤销缓存缺条目，被撤销令牌在缓存保留窗口内仍可用。
- 既有「游标回退 1 秒」方案已被测试证伪并回退：游标无法推进，记录被永久重放。正确做法是引入 `(revoked_at, id)` 复合游标，`id` 为 `auth_token` 主键（雪花 ID，单调且唯一）。
- 单批上限与排序：`limit` 收敛到 `[1, 1000]`；批内按 `revoked_at ASC, id ASC`。

## 2. 目标

同秒被截断的撤销记录在下一批可见；游标严格单调推进；新旧网关与认证中心可任意顺序滚动升级，不丢记录、不重复停摆。

## 3. 影响面

### 接口契约（内部端点）

`GET /internal/v1/tokens/revocations?since=<ms>&limit=<n>[&sinceId=<id>]`

- 新增可选参数 `sinceId`：显式传入非负整数时与 `since` 组成复合游标，条件为
  `revoked_at > since OR (revoked_at = since AND id > sinceId)`；省略时只按时间取
  （严格 `revoked_at > since`），保持未升级调用方的既有语义。
- 响应 `data` 保持 `{revocations:[...], cursor}` 形状，并新增 `cursorId`：
  - 每条撤销记录新增 `id`（`auth_token` 主键）；
  - `cursor` 仍为本批最大 `revoked_at`（epoch 毫秒，数字）；
  - `cursorId` 为复合游标中取得最大 `(revoked_at, id)` 的记录主键。
- 兼容：旧网关只发 `since`、只读数字 `cursor`，行为与修复前一致（同秒截断的已知缺陷在旧网关侧保留，升级后消除）；新网关对缺少 `cursorId` 的旧响应按 `cursorId=0` 处理，且首批拉取即携带 `sinceId=0`。

### 模块

| 位置 | 改动 |
| --- | --- |
| `apex-auth` `TokenRevocation`、`TokenRepository`、`TokenRepositoryImpl` | 记录增加 `cursorId`；端口增加 `sinceId`；查询改为复合条件与复合排序，`select` 增加 `id`。 |
| `apex-auth` `InternalAuthService` | 增量方法与响应记录增加 `cursorId` / 条目 `id`，按复合游标计算下一游标。 |
| `apex-auth-service` `InternalAuthHandler` | 解析可选 `sinceId`（非负整数，非法返回 400），更新说明。 |
| `apex-gateway` `RevocationCacheService` | 维护 `(cursor, cursorId)`；拉取带 `sinceId`；解析 `cursorId` 与条目 `id`，按复合序单调推进；容忍旧响应格式。 |

请求头、权限、响应封装（`Result`）与缓存保留期不变。

## 4. 兼容性

- 旧认证中心 + 新网关：旧响应无 `cursorId`，新网关按 `cursorId=0` 推进，退化为时间游标，不倒退、不重放。
- 新认证中心 + 旧网关：旧网关忽略 `sinceId` 与 `cursorId`，行为与修复前一致。
- 数据库：不改表结构，不新增索引；`revoked_at` 排序已有既有查询路径，`id` 为主键，`(revoked_at, id)` 排序可利用主键，无需迁移。

## 5. 回滚方案

代码与用例整体回退；无迁移、无数据变更。已推进的网关游标在回退后按时间语义继续使用，不丢缓存条目。

## 6. 验收标准

- 真实 H2（basic Profile）撤销流端点：同一秒 5 条撤销、`limit=3` 时首批 3 条、第二批 2 条；游标复合单调；空批幂等。
- 网关缓存单测：新格式响应按 `(cursor, cursorId)` 推进；旧格式响应可解析且不倒退；拉取 URI 由包内可见的 `buildPullUri()` 直接断言——首批带 `sinceId=0`，同秒续批与时间前进后两个参数同步变化，地址已带查询串时用 `&` 连接（三条用例，删除 `sinceId` 拼接会使它们失败）。
- `:apex-auth-service` 与 `:apex-gateway` 的 `-am test` 零失败；独立 R5 复核。
