# 2026-12-24 架构评审重构变更摘要（BE-118 / FE-040）

> 性质：本次重构的**变更摘要**（便于评审、发布与交接）；完整过程证据见 [架构评审整改记录](./2026-12-24-architecture-remediation.md)、[整改实施计划](../plans/2026-12-24-architecture-remediation-plan.md)、[架构评审报告](../reviews/2026-12-24-architecture-review.md) 与 [ADR：跨域聚合边界与数据库运行时口径](../specs/2026-12-24-aggregation-boundary-and-runtime-db.md)。
> 状态：后端与前端改动均在工作区（未 commit / 未 push）；后端全量 `mvnd -T4 -B clean verify` BUILD SUCCESS。

## 1. 范围

| 项 | 内容 |
| --- | --- |
| 触发 | 2026-12-24 对后端（`/Users/work/apex-scaffold`）与前端（`/Users/work/apex-admin-web`）全量评审：1 项 P0、4 项 P1、9 项 P2、3 项 P3 |
| 任务 | `BE-118`（后端整改）、`FE-040`（前端整改）及后续五项遗留任务 |
| 改动规模 | 后端 84 个已跟踪文件（+1421 / −2476 行）+ 28 个新增文件/目录；前端 24 个文件 |
| 原则 | 不破坏既有对外 API/DTO 契约（除明确评审通过的 refresh token Cookie 迁移）、不放宽质量门禁、不删除断言、可回滚 |

## 2. 改动清单（按主题）

### 2.1 部署与配置
- `k8s/deployment.yaml`、Helm `values.yaml`/`templates/deployment.yaml`：补齐生产必需环境变量（`DB_USERNAME/DB_PASSWORD`、`DB_MASTER_URL/DB_SLAVE_URL`、`APEX_SYSTEM_BASE_URL`、`APEX_OVERVIEW_*` 等）、网关直连路由与独立管理端口 18080（容器端口/Service/探针/健康检查）。
- `apex-tools-build/bin/apex.sh`、`KubernetesReleaseContractTest`：部署预检与契约测试校验生产必需环境变量与网关管理端口。
- `podman-compose.yml`：数据库与 Redis 凭据改为必填变量；网关管理端口仅绑定本机回环。
- 前端 `container/nginx.conf`：增加 CSP、`Referrer-Policy`、`Permissions-Policy` 与入口 HTML `no-store`。

### 2.2 安全与运行时
- 存储配额内部调用接入 `InternalAuthExchangeFilter` 并显式传递目标租户内部头，修复未签名导致校验静默放行。
- 能力用量查询收紧租户边界：普通租户仅可查本租户，平台全量/跨租户需管理员角色，否则 403；计量客户端按目标租户设置内部签名租户头。
- `VaultKmsService`、`JwksFetcher` 增加连接超时（Vault 另设 5s 响应超时）。
- `RequestLoggingFilter` 访问日志异步落库补齐错误消费者，避免未订阅错误。
- 前端权限 fail-closed：权限接口失败/未加载时隐藏操作入口，路由 `meta.perms` 统一校验；SSE 通知流与知识库问答遇 401 经单例 `refreshAccessTokenOnce` 刷新一次后重放。

### 2.3 门禁与架构守卫
- 后端 `release.yml` 发布前由 `test` 改为 `clean verify`；前端 `ci.yml` PR 触发补 `dev`，`release-image.yml` 增加 `verify` 前置 job。
- DDD 分层守卫收紧：`BusinessDddLayeringArchTest` 只读查询例外由后缀匹配收敛为显式白名单，最终清空；Application 直接依赖 `interfaces`/`infrastructure` 即失败。

### 2.4 DDD 读模型收口
- 工作流业务库：新增 `domain/query/*`（`PageSlice`、实例/任务/定义视图、`WorkflowQueryPort`、`WorkflowStatisticsPort`）与 `infrastructure/query/*`（`WorkflowQueryAdapter`、`WorkflowStatisticsAdapter`）；`WorkflowQueryService`/`WorkflowStatisticsService`/`WorkflowInternalStatsService` 改依赖领域端口，对外契约与租户 fail-closed 不变。
- system：新增 `domain/log/UnifiedBusinessLogRecord`、`UnifiedBusinessLogQueryPort` 与 `UnifiedBusinessLogQueryPortImpl`；`UnifiedBusinessLogService` 仅负责汇总/排序/分页/DTO 转换，不再直接依赖日志 Mapper。
- 补齐适配器与服务单测，调整 `BlockingIoIsolationTest`。

### 2.5 聚合层长期迁移（五项遗留任务①）
- `apex-aggregation-service` 承接跨域概览：`OverviewFacadeService`、`OverviewProperties`、`OverviewResponse`、`PlatformOverviewRouter/Handler`（`GET /api/v2/overview`）、`InternalOverviewRouter/Handler`（`GET /internal/v1/overview`）及 6 个测试，原 `apex-system` 对应实现删除。
- 权限保持 system 单一口径：system 新增 `InternalPermissionRouter/Handler`（`GET /internal/v1/permissions/check`，内部签名 + `X-Internal-Tenant` 可信租户，基于 `PermissionService` 的「角色权限 ∩ 租户套餐」）；聚合服务新增 `OverviewPermissionChecker` 校验 `system:monitor:view`，下游不可达/未认证/无权限一律 fail-closed（403/401）。
- `InternalAuthProperties.callers` 为 `apex-aggregation-service` 放行四个 stats 端点与权限校验端点。
- 网关 `/api/v2/overview` 由 `system-domain` 改路由至 `aggregation-domain`（`application.yml`、`application-prod.yml`、`config/nacos/apex-gateway.yaml`）。
- K8s/Helm/Compose/`apex.sh` 为聚合服务注入 `APEX_OVERVIEW_SOURCES_{FILE,WORKFLOW,OFFICE,INTEGRATION}` 与 `APEX_OVERVIEW_PERMISSION_BASE_URL`；`CapabilityMetricClient` 保留在 system 供能力计量。
- 约束：单进程演示装配 `apex-boot-all` 不含聚合服务，`/api/v2/overview` 仅在网关 + 服务完整拓扑提供。

### 2.6 PostgreSQL 运行时配置化（五项遗留任务②）
- `APEX_DATABASE_TYPE`（`apex.database.type`，默认 `mysql`）贯通各服务 MyBatis-Plus 方言与 Druid `db-type`；Flyway 统一 `{vendor}`（system 使用 `db/migration/${apex.database.type}`）。
- 各服务数据源驱动/URL/用户名/密码支持 `SPRING_DATASOURCE_*` 覆盖（system/auth dynamic-datasource master 同步参数化，auth 支持 `SPRING_R2DBC_URL/USERNAME/PASSWORD`）；`validation-query` 改为通用 `SELECT 1`。
- MySQL 专有 SQL 修复：`QuizQuestionRepositoryImpl` 按方言选 `RANDOM()`/`RAND()`；`ContentModerationReviewMapper` 去 `INSERT IGNORE`（改标准 INSERT + 捕获 `DuplicateKeyException`）并改 `LIMIT ... OFFSET ...`；`ProcessInstanceMapper` 的 `DATE(...)` 改 `CAST(... AS DATE)`。
- 默认生产运行时仍为 MySQL；PostgreSQL 为显式可选运行时（需部署方提供 `APEX_DATABASE_TYPE=postgresql`、JDBC/R2DBC URL 与凭据）。

### 2.7 refresh token 迁 HttpOnly Cookie（五项遗留任务③）
- 后端：新增 `RefreshTokenCookieSupport`（auth 与 office）；登录、MFA 二步验证、刷新、OAuth2 token、办公平台回调下发 `Set-Cookie`，登出与刷新失败清理 Cookie；`LoginResponse.refreshToken`、`TokenPair.refreshToken` 加 `@JsonIgnore`（响应体不再返回）；刷新端点 Cookie 优先并保留请求体回退；OAuth2 协议响应体 `refresh_token` 保持原样。
- Cookie 属性：`HttpOnly`、`Secure`（默认 true，dev/basic 可用 `AUTH_REFRESH_COOKIE_SECURE=false` 关闭）、`SameSite=Strict`、`Path=/auth/v1`、`Max-Age=604800`，配置前缀 `apex.auth.refresh-cookie.*`。
- 前端：axios 开启 `withCredentials: true`；移除 localStorage 刷新令牌读写（`auth.ts`/`settings.ts`/`request.ts`/`user.ts`/OAuth2 与办公回调页）；401 单飞刷新直接凭 Cookie；相关单测同步。
- 测试：`AuthenticationHandlerIntegrationTest`、`AuthCenterBootTest`、`AuthCenterOpenApiIntegrationTest`、`OfficeHandlerTest`、`OfficeOpenApiContractTest` 更新 Cookie/契约断言。

### 2.8 NetworkPolicy 出站收紧（五项遗留任务④）
- Helm `values.yaml` 的 `networkPolicy` 新增 `dnsNamespace`、`infraNamespace`（默认 `apex-infra`）、`infraCidrs`、`infraPorts`；`templates/infra.yaml` 出站默认拒绝，仅放行：kube-dns 53/UDP+TCP → 同 namespace → `infraNamespace` 命名空间或 `infraCidrs` IP 段的 `infraPorts`。
- `templates/_validate.tpl`：`networkPolicy.enabled=true` 时要求 `infraNamespace` 或 `infraCidrs` 至少一项，否则渲染失败（fail-closed）。
- `k8s/network-policy.yaml` 同步出站规则；`templates/deployment.yaml` 同步相关环境变量渲染。

### 2.9 容器工具链固定与 CI prebuilt（五项遗留任务⑤）
- `Containerfile`（后端）：builder 基础镜像改为 `public.ecr.aws/docker/library/eclipse-temurin:21.0.13_9-jdk-jammy@sha256:a8b6e4da…`（JDK 21.0.13+9）；安装固定 `mvnd 2.0.0-rc-3` 并按 sha512（`0ce79f55…`）校验，断言 `java` 版本含 `21.0.13`、`mvnd --version` 含 `2.0.0-rc-3`；`dependency:go-offline` 与 `clean package` 改用 `mvnd`，source 模式不再使用基础镜像自带 Maven。
- 基础镜像 tag+digest 固定（前端与后端 `Containerfile`）纳入 `ContainerBuildContract`/`ContainerBuildContractTest`。
- `.github/workflows/ci-cd.yml`：新增 `package-artifacts` job（master push：`mvnd -T4 -B -DskipTests -P enterprise package` 并上传 8 个服务 jar），`build-image` 改为下载产物并以 `BUILD_MODE=prebuilt` 构建镜像。

### 2.10 文档与台账
- 新增：评审报告、整改计划、整改记录、ADR（本摘要同一批次）。
- 更新：`docs/05-operations/configuration.md`（Cookie/数据库运行时/概览环境变量/NetworkPolicy）、`docs/05-operations/deployment.md`（工具链与 prebuilt 说明）、`docs/tasks/project-tasks.md`（BE-118 状态与证据）、`docs/reference/ai-knowledge/07-change-memory.md`（#315–#318）、`README.md` 运行时口径。

## 3. 对外行为与契约变化（部署/联调需知）

| 变化 | 影响方 | 说明与动作 |
| --- | --- | --- |
| `/api/v2/overview` 归属变更 | 网关/部署/前端 | 改由 `apex-aggregation-service` 提供；需注入 `APEX_OVERVIEW_SOURCES_*` 与 `APEX_OVERVIEW_PERMISSION_BASE_URL`；权限仍为 `system:monitor:view` |
| 新增内部端点 `GET /internal/v1/permissions/check` | system / aggregation | 集群内直连、内部签名；`X-Internal-Tenant` 绑定租户；不经网关 |
| 刷新令牌改 HttpOnly Cookie | 前端/联调/客户端 | 登录/刷新响应体不再含 `refreshToken`；刷新需携带 Cookie（请求体回退仍兼容旧客户端）；HTTPS 部署默认 `Secure`，dev/basic 可关 |
| `APEX_DATABASE_TYPE` | 部署 | 默认 `mysql` 不变；切 PostgreSQL 需显式设置并配套 JDBC/R2DBC URL、凭据与 `db/migration/postgresql` |
| NetworkPolicy fail-closed | 集群部署 | `networkPolicy.enabled=true` 时必须配置 `infraNamespace` 或 `infraCidrs`；按真实基础设施命名空间/IP 拓扑填 values |
| CI 镜像构建方式 | CI/发布 | master 发布先 `package-artifacts` 再 `build-image`（`BUILD_MODE=prebuilt`）；镜像内工具链固定 JDK 21.0.13+9 + mvnd 2.0.0-rc-3 |

## 4. 验证证据（实际执行）

| 验证 | 命令/范围 | 结果 |
| --- | --- | --- |
| 后端全量门禁 | `source scripts/build/init-build-env.sh && mvnd -T4 -B clean verify` | **BUILD SUCCESS**（2026-12-24 20:04:03，45 模块，15:01；含单测、Failsafe IT/双库迁移、Spotless、PMD、JaCoCo） |
| 后端定向测试 | `apex-aggregation-service`、`apex-auth-service`、`apex-office-service`、`apex-tools-build`、`apex-gateway`、`apex-system` 等 `-am test` | 全部通过 |
| 格式 | `mvnd -T4 -B spotless:check` | 全量通过 |
| 前端 lint | `npm run lint` | 0 error（仅既有 warning） |
| 前端格式 | `npm run format:check` | 通过 |
| 前端单测 | `npx vitest run` | 90 文件 / 799 用例通过 |
| 前端构建 | `npm run build` | 通过 |
| Helm | `helm lint`、`helm template`（59 资源）、未配 `infraNamespace`/`infraCidrs` 的 fail-closed 场景 | 通过（默认与失败场景符合预期） |
| 治理脚本 | `verify-docs.sh --strict`、`audit-backend-rules.sh --strict`、`git diff --check` | 0 阻断 / 通过 |
| YAML 语法 | 改动的 `k8s/*.yaml`、Helm values、nacos 网关配置、`podman-compose.yml`、`ci-cd.yml` | 解析通过 |

## 5. 未验证项与上线前检查

1. **真实 Kubernetes 集群**：NetworkPolicy 需结合真实基础设施命名空间/IP 拓扑部署并验证连通性；Helm 渲染已通过但未做集群级部署。
2. **远端 CI 与真实镜像构建**：`package-artifacts` + `prebuilt` 流水线仅完成静态审阅，本机受 Docker Hub/GitHub 网络限制未实际触发；容器内 `mvnd`/`docker build` 未实跑。
3. **真实浏览器 + HTTPS**：`Secure` Cookie 的行为需在 HTTPS/反向代理部署下复验（含跨域/路径与刷新轮换）。
4. **PostgreSQL 生产级验证**：当前为配置与 SQL 兼容层就绪 + 双库迁移测试通过；若要提升为生产承诺，仍需真实 PostgreSQL 实例的启动级集成与运维验收。

## 6. 回滚方式

- 本轮改动**未提交**：如需整体回退，逐个 `git checkout -- <file>` 并删除新增未跟踪文件/目录即可（两仓均保留他人既有未提交改动，禁止 `reset --hard`）。
- 后续按主题拆分提交后，回滚以 `git revert <commit>` 为准；建议提交拆分：
  1. `docs(governance):` 评审/计划/记录/ADR/摘要与台账；
  2. `fix(deploy):` K8s/Helm/Compose 生产参数、网关管理端口、NetworkPolicy 与契约测试；
  3. `refactor(ddd):` 工作流/system 读模型领域端口与适配器、架构守卫；
  4. `refactor(aggregation):` 跨域概览迁入聚合服务 + 内部权限校验 + 网关路由；
  5. `feat(auth):` refresh token HttpOnly Cookie（前后端）与 `feat(db):` PostgreSQL 运行时配置化；
  6. `chore(build):` Containerfile 固定 JDK/mvnd、CI prebuilt 与契约测试。
