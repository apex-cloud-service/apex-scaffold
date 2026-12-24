# 2026-12-24 架构评审整改记录（BE-118 / FE-040）

> 关联评审：[2026-12-24 架构评审报告](../reviews/2026-12-24-architecture-review.md)；实施计划：[整改实施计划](../plans/2026-12-24-architecture-remediation-plan.md)。

## 1. 已实施改动

### 1.1 部署与配置（P0-1 / P1-1 / P2-6 / P2-8）

- `k8s/deployment.yaml`：补充 `DB_USERNAME/DB_PASSWORD`、`DB_MASTER_URL/DB_SLAVE_URL`、`APEX_SYSTEM_BASE_URL`；网关统一使用 `mysql-service` 并由 Secret 注入数据库账号；网关关闭 Nacos 时补齐全部 `ROUTE_*_URI`（含 knowledge 与 office WS/message）；system 注入 `APEX_OVERVIEW_SOURCES_*`；网关独立管理端口 18080（containerPort、Service、探针、健康检查）。
- `charts/apex-scaffold/values.yaml`、`charts/apex-scaffold/templates/deployment.yaml`：补充全局 `systemBaseUrl`、网关全部直连路由与管理端口、system 总览四源地址。
- `apex-tools-parent/apex-tools-build/bin/apex.sh`、`KubernetesReleaseContractTest`：部署预检与契约测试校验生产必需环境变量与网关 18080 管理端口。
- `podman-compose.yml`：`DB_USERNAME`、`DB_PASSWORD`、`MYSQL_ROOT_PASSWORD`、`REDIS_PASSWORD` 改为必填变量；网关管理端口仅绑定本机回环供 Prometheus 抓取。
- `container/nginx.conf`（前端）：增加 CSP、Referrer-Policy、Permissions-Policy 与入口 HTML `no-store`。

### 1.2 安全与运行时（P1-2 / P1-4 / P2-7 / P2-9 / P3-2）

- `RemoteStorageQuotaAdapter`：存储配额内部调用接入 `InternalAuthExchangeFilter`，并显式设置目标租户内部头，修复未签名导致配额校验静默放行。
- `CapabilityUsageHandler`：普通租户只能查询本租户，平台全量/跨租户查询需 `ROLE_ADMIN`/`ROLE_SUPER_ADMIN`，否则 403；`CapabilityMetricClient` 按目标租户设置内部签名租户头。
- `VaultKmsService`、`JwksFetcher`：增加连接超时（Vault 另设 5s 响应超时）。
- `RemoteStorageQuotaAdapter`、`README.md`：存储配额与数据库运行时口径说明；README 明确生产运行时 MySQL、PostgreSQL 迁移脚本为配对兼容资产。
- 前端 `permission.ts`/`user.ts`/路由守卫：权限接口失败或未加载时 fail-closed；路由 `meta.perms` 统一校验。`request.ts` 提供单例 `refreshAccessTokenOnce` 与 `authorizedFetch`，通知 SSE 与知识库问答遇 401 刷新一次后重放。
- `RequestLoggingFilter`：访问日志异步落库补充错误消费者，避免未订阅错误。

### 1.3 门禁与架构守卫（P1-3 / P2-1）

- `.github/workflows/release.yml`：发布前由 `test` 改为 `clean verify`；前端 `ci.yml` 的 PR 触发补 `dev`，`release-image.yml` 新增 `verify` 前置 job（lint/format/test/build）。
- `BusinessDddLayeringArchTest`：只读查询例外由后缀匹配收敛为 4 个显式类白名单，防止新代码自动获得豁免。

### 1.4 DDD 读模型收口（P2-1 续作）

- 工作流业务库新增领域只读模型与端口：`domain/query/PageSlice`、`WorkflowInstanceView`、`WorkflowTaskView`、`WorkflowDefinitionView`、`WorkflowQueryPort`、`WorkflowStatisticsPort`；`infrastructure/query/WorkflowQueryAdapter`、`WorkflowStatisticsAdapter` 以 MyBatis-Plus Mapper 实现并进行视图/指标转换（含空值归零、日期与计数值类型兼容）。
- `WorkflowQueryService`、`WorkflowStatisticsService`、`WorkflowInternalStatsService` 改为依赖领域端口，应用层不再 import Mapper/PO；对外方法与 DTO 契约不变，租户 fail-closed 与 JDBC 调度边界保持不变。
- `system` 新增 `domain/log/UnifiedBusinessLogRecord`、`UnifiedBusinessLogQueryPort` 与 `infrastructure/persistence/repository/UnifiedBusinessLogQueryPortImpl`；`UnifiedBusinessLogService` 仅负责汇总、排序、分页与 DTO 转换，不再直接依赖 3 个日志 Mapper。
- `BusinessDddLayeringArchTest` 删除只读查询例外白名单，Application 直接依赖 `interfaces`/`infrastructure` 即失败；新增 `WorkflowQueryAdapterTest`、`WorkflowStatisticsAdapterTest`、`UnifiedBusinessLogQueryPortImplTest`，并同步调整原服务单测与 `BlockingIoIsolationTest`。

### 1.5 构建可复现性（P2-8 部分）

- `Containerfile`（后端）`FROM` 固定为 `maven:3.9-eclipse-temurin-21@sha256:99e61abc…` 与 `eclipse-temurin:21-jre-alpine@sha256:5d7689f4…`；前端 `Containerfile` 固定 `node:22-alpine@sha256:83d923b3…` 与 `nginx:1.27-alpine@sha256:65645c7b…`。
- `ContainerBuildContract.assertPinnedBaseImages` 与 `ContainerBuildContractTest.containerfileBaseImagesArePinnedByDigest`/`unpinnedBaseImagesFail` 纳入构建契约，防止新基础镜像未固定 tag + digest。
- **未完成项**：source 模式容器内仍使用基础镜像自带 Maven 3.9（非项目固定 JDK `21.0.13.0+9-tem` + `mvnd 2.0.0-rc-3`）；流水线镜像构建尚未切换为 `BUILD_MODE=prebuilt`。保留为后续构建治理任务，发布前优先使用已通过 `clean verify` 的本地/CI 产物以 `prebuilt` 模式打镜像。

## 2. 验证结果

| 范围 | 命令 | 结果 |
| --- | --- | --- |
| 后端编译 | `mvnd -T4 -B -pl :apex-common,:apex-file,:apex-auth,:apex-system,:apex-gateway -am -DskipTests compile` | BUILD SUCCESS |
| 后端定向测试 | `mvnd ... -pl :apex-tools-build,:apex-common,:apex-file,:apex-auth,:apex-system,:apex-gateway -am test -Dtest=KubernetesReleaseContractTest,CapabilityUsageServiceTest,BusinessDddLayeringArchTest,BlockGuardArchTest` | BUILD SUCCESS（契约 3、system 15） |
| 安全/Gateway 定向测试 | `mvnd ... -pl :apex-common,:apex-gateway,:apex-auth -am test -Dtest=JwksFetcherTest,VaultKmsServiceTest,RequestLoggingFilterTest,SecurityPropertiesTest` | BUILD SUCCESS（Jwks 5、gateway 7、Vault 13） |
| 部署工具测试 | `mvnd -T4 -B -pl :apex-tools-deployment test -Dtest=ConfigPreflightTest` | 7/7 通过（已适配必填 DB 凭据与 `MYSQL_ROOT_PASSWORD` 回退 `DB_PASSWORD`；`actualComposeFallbackEnvFileAndHostPrecedence` 环境文件补 DB 凭据） |
| 全量后端门禁 | `mvnd -T4 -B clean verify` | **BUILD SUCCESS**（19:09，含全部单测、Failsafe IT、JaCoCo、PMD、Spotless） |
| 读模型收口受影响模块 | `mvnd -T4 -B -pl :apex-tools-build,:apex-workflow,:apex-workflow-service,:apex-system,:apex-system-service -am test` | BUILD SUCCESS（`apex-system` 3:13、`apex-workflow-service` 35s、`apex-tools-build` 14s，全部 0 失败） |
| 容器契约测试 | `ContainerBuildContractTest`、`BuildManifestSyncTest` | 通过（含基础镜像 digest 固定新用例） |
| Helm 静态渲染 | 临时 helm 3.16.4：`helm lint charts/apex-scaffold`、`helm template apex charts/apex-scaffold` | 0 chart 失败；渲染 59 个资源，网关含 18080 管理端口与全部 `ROUTE_*_URI`/`APEX_SYSTEM_BASE_URL`，system 含 4 个 `APEX_OVERVIEW_SOURCES_*` |
| 全量后端门禁（读模型收口后） | `mvnd -T4 -B clean verify` | **BUILD SUCCESS**（2026-12-24 18:15:14，全反应堆 45 模块，含单测/Failsafe IT/Spotless/PMD/JaCoCo） |
| Spotless | `mvnd -T4 -B -pl :apex-common,:apex-file,:apex-auth,:apex-system,:apex-gateway,:apex-tools-build spotless:check` | BUILD SUCCESS |
| 文档治理 | `bash scripts/governance/verify-docs.sh` | 0 项问题（整改记录、ADR 登记后复跑通过） |
| 后端红线 | `bash scripts/governance/audit-backend-rules.sh --strict` | 0 阻断 |
| 前端静态检查 | `npm run lint`、`npm run format:check` | 0 error / 0 format issue（既有 warning 保留） |
| 前端单测 | `npm run test:report` | 799 用例通过（2 个失败测试已修复后全量复跑通过） |
| 前端构建 | `npm run build` | 成功 |
| Compose 语法 | `DB_USERNAME=... DB_PASSWORD=... MYSQL_ROOT_PASSWORD=... REDIS_PASSWORD=... docker compose -f podman-compose.yml config` | 通过（未设凭据时按预期 fail-closed） |
| K8s YAML | Python `yaml.safe_load_all(k8s/deployment.yaml)` | 38 个文档语法有效 |

## 2.1 续作：五项遗留任务完成（2026-12-24）

| 项 | 实施内容 | 验证 |
| --- | --- | --- |
| 聚合层长期迁移 | `apex-aggregation-service` 承接跨域概览（`OverviewFacadeService`/`OverviewProperties`/`OverviewResponse`/`PlatformOverviewHandler`/`InternalOverviewHandler`/两个 Router+测试）；system 新增 `InternalPermissionRouter/Handler`（`GET /internal/v1/permissions/check`）并放行 `apex-aggregation-service` 内部调用；聚合服务经 `OverviewPermissionChecker` 校验 `system:monitor:view`（fail-closed，403/401）；网关路由 `/api/v2/overview` 迁至 `aggregation-domain`（`application.yml`/`application-prod.yml`/nacos 配置）；K8s/Helm/Compose/`apex.sh` 增补 `APEX_OVERVIEW_*` 环境变量；`CapabilityMetricClient` 保留 system | `apex-aggregation-service` 5 用例 + 路由/门面测试全绿；`apex-system` 1920 用例全绿；`apex-gateway` 测试通过；`KubernetesReleaseContractTest` 通过；Helm 渲染出 aggregation 的 5 个 `APEX_OVERVIEW_*` 环境变量 |
| PostgreSQL 运行时 | `apex.database.type`/`APEX_DATABASE_TYPE` 贯通 7 服务与 system；各服务数据源驱动/URL/凭据支持 `SPRING_DATASOURCE_*`（auth 支持 `SPRING_R2DBC_*`）；全部服务 Flyway 改 `{vendor}`（system 保持 `db/migration/${apex.database.type}`）；修复 `QuizQuestionRepositoryImpl` 方言随机函数、`ContentModerationReviewMapper` 去 `INSERT IGNORE`/`LIMIT offset`、`ProcessInstanceMapper` `CAST AS DATE` | 受影响模块 `test-compile` 与定向单测通过；全量 `clean verify` 中双库迁移测试随 Failsafe 执行并通过（见下行总门禁） |
| refresh token HttpOnly Cookie | 后端：新增 `RefreshTokenCookieSupport`（auth/office），登录/MFA/刷新/登出/oauth2/office 回调 Set-Cookie，`LoginResponse.refreshToken` 与 `TokenPair.refreshToken` `@JsonIgnore`；刷新优先 Cookie 回退请求体，异常/登出清理 Cookie；前端：移除 localStorage 刷新令牌、axios `withCredentials: true`、401 单飞刷新无参调用；测试同步 | `apex-auth-service` 150 用例、`apex-office-service` 464 用例全绿（含 Cookie 头断言）；前端 `npm run lint`、`format:check`、全量 `vitest run`（90 文件/799 用例）、`npm run build` 通过 |
| NetworkPolicy 出站收紧 | Helm `networkPolicy` 新增 `dnsNamespace`/`infraNamespace`/`infraCidrs`/`infraPorts`，egress 改为 kube-dns 限定 → 同 namespace → infra namespaceSelector/ipBlock 端口；`_validate.tpl` fail-closed；`k8s/network-policy.yaml` 同步 | `helm lint` 通过；默认渲染 59 资源，egress 规则符合预期；`infraNamespace=""` 且 `infraCidrs=[]` 时渲染失败并给出中文原因 |
| 容器工具链与 prebuilt 流水线 | `Containerfile` builder 改 `eclipse-temurin:21.0.13_9-jdk-jammy@sha256:a8b6e4da…`，安装 `mvnd 2.0.0-rc-3`（sha512 `0ce79f55…` 校验，`java`/`mvnd` 版本断言），source 模式改用 `mvnd`；`.github/workflows/ci-cd.yml` 新增 `package-artifacts` 上传 8 服务 jar，`build-image` 下载产物并 `BUILD_MODE=prebuilt` 构建 | `ContainerBuildContractTest`/`BuildManifestSyncTest` 等 `apex-tools-build` 测试通过；归档 sha512 与目录结构实测；工作流 YAML 静态审阅（未实际触发远端 CI） |
| 全量回归门禁 | `source scripts/build/init-build-env.sh && mvnd -T4 -B clean verify` | **BUILD SUCCESS**（2026-12-24 20:04:03，总耗时 15:01，全反应堆 45 模块，含单测、Failsafe IT（含双库迁移测试）、Spotless、PMD、JaCoCo）；`spotless:check` 全量通过 |

## 3. 未验证项与后续任务

1. **完整后端 `mvnd -T4 -B clean verify` 已通过**：2026-12-24 17:03 全反应堆 `BUILD SUCCESS`（19:09）；读模型收口与基础镜像 digest 固定后于 18:15:14 再次全反应堆 `BUILD SUCCESS`（45 模块）。期间同步修正 `ProductionReadinessConfigurationTest` 对 `/actuator/prometheus` 公开路径的旧断言、`ConfigPreflightTest` 对 compose 必填 DB 凭据的新契约，以及 `WorkflowDualDatabaseIntegrationTest` 统计服务构造方式。
2. **Helm 静态渲染已通过、真实集群部署仍未验证**：用临时 helm 3.16.4 完成 `helm lint` 与 `helm template`（59 资源，关键 env/端口核对通过）；本机仍无可用集群，`kubectl apply --dry-run=client` 因无 API Server 未通过。部署前需在目标集群验证 Secret 注入、路由解析与 18080 管理端口抓取。
3. **DDD 读模型迁移已完成**：工作流查询/统计与 system 统一业务日志已改为领域端口 + 基础设施适配器，`BusinessDddLayeringArchTest` 白名单已清空；新增适配器单测通过。
4. **聚合边界 ADR 已落地并完成代码迁移**：见 `docs/specs/2026-12-24-aggregation-boundary-and-runtime-db.md`；跨域概览已迁入聚合服务（详见 §2.1），真实集群需按部署清单注入 `APEX_OVERVIEW_*` 并复验 `/api/v2/overview` 权限链路。
5. **前端 refresh token 迁 HttpOnly Cookie 已完成**（详见 §2.1）：需在真实浏览器 + HTTPS 部署环境复验 `Secure` Cookie 与跨域/反代路径。
6. **NetworkPolicy 出站收紧已完成模板化**（详见 §2.1）：真实集群仍需按基础设施命名空间/IP 拓扑调整 values 后验证网络连通性。
7. **容器 source 模式工具链已固定**：builder 使用固定 JDK `21.0.13+9` + `mvnd 2.0.0-rc-3`（sha512 校验），CI 发布切 `prebuilt`；远端 CI 与真实镜像构建未在本机触发验证（受 Docker Hub/GitHub 网络限制）。

## 4. 回滚方式

- 按文件/主题 `git revert` 对应提交；无提交前可用 `git restore` 逐文件回退。
- 部署参数改动需同时回退 `k8s/deployment.yaml` 与 Helm values，避免两套入口再次漂移；`podman-compose` 必填变量回退前需确认本地 `.env` 已提供凭据。
