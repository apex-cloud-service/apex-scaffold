# ADR：跨域聚合边界与数据库运行时口径

- 状态：已实施（2026-12-24 BE-118 整改及续作）
- 关联：[架构评审报告](../reviews/2026-12-24-architecture-review.md)、[整改计划](../plans/2026-12-24-architecture-remediation-plan.md)、[整改记录](../records/2026-12-24-architecture-remediation.md)

## 背景

评审发现两处口径重叠：`apex-system` 的 `OverviewFacadeService`、`CapabilityMetricClient` 与 `apex-aggregation-service` 的 `UnifiedTodoAggregationService` 都直接跨 file/workflow/office/integration 做 HTTP 聚合；同时 README 宣称 MySQL/PostgreSQL 双套迁移，但各服务生产数据源与 Flyway 配置固定 MySQL。

## 决策

### 1. 跨域聚合归属（已实施）

1. `apex-aggregation-service` 是面向业务用户的跨域只读聚合统一入口（统一待办、跨域概览）。
2. 原 `apex-system` 的总览聚合已迁入 `apex-aggregation-service`：
   - 由聚合服务承接 `OverviewFacadeService`、`OverviewProperties`、`OverviewResponse`、`PlatformOverviewRouter/Handler`（`GET /api/v2/overview`）与 `InternalOverviewRouter/Handler`（`GET /internal/v1/overview`）；
   - 网关 `/api/v2/overview` 由 `system-domain` 改路由至 `aggregation-domain`（`apex-gateway`、`application-prod.yml` 与 `config/nacos/apex-gateway.yaml` 同步）；
   - 部署清单（`k8s/deployment.yaml`、Helm `values.yaml`、`podman-compose.yml`、`apex.sh`）为聚合服务注入 `APEX_OVERVIEW_SOURCES_{FILE,WORKFLOW,OFFICE,INTEGRATION}` 与 `APEX_OVERVIEW_PERMISSION_BASE_URL`。
3. 平台权限保持 system 单一口径：聚合服务不再依赖 system RBAC Bean，改为经内部签名调用 `GET /internal/v1/permissions/check?userId&permissionCode`（`InternalPermissionRouter/Handler` 基于 `PermissionService` 的「角色权限 ∩ 租户套餐」结果，租户由 `X-Internal-Tenant` 签名绑定）。聚合服务对 `system:monitor:view` 的校验失败、未认证或下游不可达一律 fail-closed（403/401）。
4. `CapabilityMetricClient` 与能力用量计量留在 `apex-system`（平台控制面视角），继续复用 `apex.overview.sources` 与 `APEX_OVERVIEW_SOURCES_*`；不得在 system 扩大新的跨域聚合。新增跨域聚合默认进入 `apex-aggregation-service`。
5. 两处共享同一内部认证签名、超时、舱壁与降级口径（`InternalAuthProperties.callers` 已为 `apex-aggregation-service` 放行四个 stats 端点与权限校验端点）。
6. 单进程演示装配（`apex-boot-all`）不依赖聚合服务，`/api/v2/overview` 仅在网关 + 服务的完整拓扑中提供。

### 2. 数据库运行时

1. 默认生产运行时仍为 **MySQL**。
2. 已补齐 PostgreSQL 运行时配置切换能力：
   - `APEX_DATABASE_TYPE`（`apex.database.type`，默认 `mysql`，可选 `postgresql`）统一驱动 MyBatis-Plus 方言、Druid `db-type`；
   - 各业务库/服务 Flyway 路径统一使用 `{vendor}`（system 走 `db/migration/${apex.database.type}` 同口径），按 JDBC URL 自动选择 `mysql` 或 `postgresql` 迁移目录；
   - 各服务数据源驱动/URL/用户名/密码支持 `SPRING_DATASOURCE_*`（system/auth 的 dynamic-datasource master 同步参数化，认证服务支持 `SPRING_R2DBC_URL/USERNAME/PASSWORD`）；
   - 修正运行期 MySQL 专有 SQL：`QuizQuestionRepositoryImpl` 按方言选 `RANDOM()`/`RAND()`；`ContentModerationReviewMapper` 去掉 `INSERT IGNORE`（改标准 INSERT + 捕获 `DuplicateKeyException`）并改 `LIMIT ... OFFSET ...`；`ProcessInstanceMapper` 的 `DATE(...)` 改 `CAST(... AS DATE)`。
3. PostgreSQL 仍为**可选运行时**：部署方需显式提供 `APEX_DATABASE_TYPE=postgresql`、PostgreSQL JDBC/R2DBC URL 与凭据，并按目标域执行 `db/migration/postgresql`；MySQL 生产承诺不变。双库迁移测试（system/integration/office/knowledge/gateway/workflow 等）继续作为配对资产守卫。
4. 若未来把 PostgreSQL 提升为生产承诺，仍需在真实 PostgreSQL 实例完成全量启动级集成测试与运维文档验收。

### 3. 刷新令牌 HttpOnly Cookie（已实施）

1. 登录、MFA 二步验证、令牌刷新、登出与办公平台回调的刷新令牌统一通过 HttpOnly Cookie `apex_refresh_token` 下发与携带；响应体不再序列化 `refreshToken`（`@JsonIgnore`）；刷新端点保留请求体回退读取以兼容旧客户端。
2. Cookie 属性：`HttpOnly`、`Secure`（默认 true，dev/basic 可关）、`SameSite=Strict`、`Path=/auth/v1`、`Max-Age=604800`，由 `apex.auth.refresh-cookie.*` 配置；OAuth2 协议响应体中的 `refresh_token` 保持不变（协议契约），同时下发 Cookie。
3. 前端 axios 开启 `withCredentials: true`，移除 localStorage 刷新令牌读写，401 单飞刷新直接依赖 Cookie。

### 4. NetworkPolicy 出站收紧（已实施）

1. Helm 与 `k8s/network-policy.yaml` 出站默认拒绝，仅放行：DNS（`kube-system` 的 `k8s-app: kube-dns` 53/UDP+TCP）、同 namespace 互调、基础设施命名空间（`networkPolicy.infraNamespace`，默认 `apex-infra`）或显式 IP 段（`networkPolicy.infraCidrs`）的 `infraPorts` 端口。
2. Helm 渲染 fail-closed：`networkPolicy.enabled=true` 时必须至少配置 `infraNamespace` 或 `infraCidrs` 之一，否则渲染失败。
3. 真实集群仍需按实际基础设施命名空间与 IP 拓扑调整 values 后再部署。

### 5. 容器构建工具链与 prebuilt 流水线（已实施）

1. `Containerfile` builder 阶段基础镜像固定为 `public.ecr.aws/docker/library/eclipse-temurin:21.0.13_9-jdk-jammy@sha256:…`（JDK 21.0.13+9），构建工具固定 `mvnd 2.0.0-rc-3`（GitHub 归档 + sha512 校验，并校验 `java`/`mvnd` 版本），source 模式不再使用基础镜像自带 Maven。
2. `.github/workflows/ci-cd.yml` 新增 `package-artifacts`（master push：`mvnd -T4 -B -DskipTests -P enterprise package` 并上传 8 个服务 jar），`build-image` 改为下载产物并以 `BUILD_MODE=prebuilt` 构建镜像。

## 影响

- 已改变对外行为：`/api/v2/overview` 改由聚合服务提供（需按上文注入环境变量）；`refreshToken` 不再出现在登录/刷新 JSON 响应体，刷新依赖 Cookie。
- 界面响应/权限语义保持：概览仍受 `system:monitor:view` 控制、租户只取可信上下文；OAuth2 协议响应体与网关路由前缀不变。
