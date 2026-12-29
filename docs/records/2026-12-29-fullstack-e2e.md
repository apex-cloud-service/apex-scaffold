# 2026-12-29 前后端全功能联调记录（BE-123 / FE-044）

> 前端侧编排、套件与用例结果正文见 `apex-admin-web/docs/records/2026-12-29-fullstack-e2e.md`；本文件为后端修复与验证记录。

## 范围与环境

- 真实隔离全栈：独立 Podman 项目 `apex-fe029-verify`、空库 Flyway、tmpfs 数据、动态端口，结束清理，不触碰既有运行实例。
- 真实登录与真实 API/浏览器，不使用打桩或自签 JWT；外部依赖缺凭据/不可达项显式 `BLOCKED`。
- 套件：前端 `e2e/real-backend/` 共 29 条（5 条外部 `BLOCKED`），含真实菜单树逐页巡检。

## 联调发现并修复的后端缺陷

| 域 | 文件/位置 | 问题 | 修复 |
| --- | --- | --- | --- |
| file | `DocumentServiceImpl`、`ChartServiceImpl` | 异步链取租户上下文错误导致创建 200 空体 | 改用 `TenantContext.currentTenantIdReactive()` |
| Long ID 序列化 | knowledge/file/system/workflow/office/integration 多响应 DTO、`ConnectorDefinition` | 雪花 ID 以 JSON number 返回，前端精度丢失，更新/删除 404 或校验找不到 ID | `id` 字段 `@JsonSerialize(using = ToStringSerializer.class)` |
| system | `OpenAppAdminHandler` | 开放应用列表分支无租户上下文，MyBatis 报租户未装配 500 | 用 `TenantContext.withTenant(Flux)` 包装并保留调用 |
| system | `ConnectorConfigRepositoryImpl`（integration 库 connector 域） | 仓储 mapper 调用无租户 ThreadLocal | `TenantContext.callWithTenant(...)` 包裹 |
| aggregation | `OverviewPermissionChecker`、`IdentityRelayAuthenticationFilter` | 内部权限校验未带租户头；主体取认证中心用户 ID 导致权限判断失败 403 | 透传 `InternalServiceSigner.HEADER_TENANT`；优先取 JWT `accountId`（系统用户主体） |
| system | `SearchService`、`SearchRepository`、`MeilisearchAdapter` | 租户编码 `default` 被 `Long.parseLong` 解析抛 400 | 租户参数统一为 `String` 并做空白保护 |
| system | `JwtConfigDTO`、`SecurityPolicyDTO`、`SessionConfigDTO` | DTO `tenantId` 为 `Long` 与字符串租户编码不匹配，配置有数据时映射抛 `NumberFormatException` 400 | 类型修正为 `String`，Schema 示例改 `default` |
| system | `AuthHandler`、`AuthService`、`JwtAuthenticationFilter` | 认证中心 RS256 令牌登出用旧本地密钥解析失败 500；内部权限路径被 JWT 过滤器拦截 | 登出先经 `TokenVerifier` 验签再按主体/会话撤销；内部权限路径放行（内部签名过滤器仍校验） |

说明：未修改任何历史 Flyway 迁移；JWT/会话/安全策略默认配置行与权限码夹具仅写入隔离栈 `fullstack-permissions.sql`，不进入生产迁移。

## 验证结果

- 后端构建：`mvnd -T4 -B -pl :apex-system-service -am -DskipTests package` 等多轮受影响模块构建成功；`AuthHandlerTest`/`AuthServiceTest` 通过。
- 受影响模块单测：`mvnd -T4 -B -pl :apex-system,:apex-system-service,:apex-integration,:apex-integration-service,:apex-file,:apex-file-service,:apex-knowledge,:apex-knowledge-service,:apex-office,:apex-office-service,:apex-workflow,:apex-workflow-service,:apex-aggregation-service -am test` → **BUILD SUCCESS**（`apex-system` Tests run 1979, Failures 0, Errors 0）。
- 格式与治理：上述受影响模块 `spotless:check` **BUILD SUCCESS**；`bash scripts/governance/audit-backend-rules.sh` 无阻断项；`bash scripts/governance/verify-docs.sh` **0 项问题**。
- 真实隔离全栈（fresh 空库，run13）：**24 passed / 0 failed / 5 skipped**（外部依赖 `BLOCKED`）。
- 覆盖矩阵：`apex-admin-web/reports/e2e-real/coverage-matrix.{md,json}`（unexpected=0, flaky=0）。

## 未覆盖边界与回滚

- 5 条外部依赖用例 `BLOCKED`：Keycloak/SSO、EMQX/MQTT、外部模型 RAG 凭据、外部对象存储、XXL/Seata 真实 TC。
- 未执行全仓 `mvnd -T4 -B clean verify`（既有全量约 36min）；已执行受影响 13 模块及依赖单测、spotless、构建、红线审计与文档自检，未将其表述为全仓门禁结果。
- 回滚：后端按文件 `git diff` 精确回退上述修复；不涉及迁移脚本与配置默认值变更，不触碰已有未提交文档改动。
- 未提交、未推送 Git。
