# 2026-12-24 中台 / DDD / 微服务架构评审报告与整改方案（待确认）

> **状态**：用户已确认，按本报告整改实施中。评审阶段为只读静态评审。
> **评审方式**：只读静态评审；未执行 Java 构建、前端单测/E2E、Kubernetes 部署或真实数据库验证。
> **确认后动作**：先将本报告与方案正式落盘到 `docs/` 并登记任务盘/索引，再按批次执行；未获另行指示不提交、不推送。

## 1. 评审对象与基线

| 对象 | 仓库 / 基线 | 结论 |
| --- | --- | --- |
| 后端 | `/Users/work/apex-scaffold`，`dev`，HEAD `9f21afb8`，版本 `1.3.1`，工作区干净 | **有条件通过，生产发布前须完成 P0/P1** |
| 前端 | `/Users/work/apex-admin-web`，`dev`，HEAD `c76ec89`，版本 `1.3.0`，工作区干净 | **有条件通过，须完成权限、流式令牌与发布门禁整改** |

评审依据：中台架构（能力复用、统一入口、租户/权限/配置/可观测性、控制面与数据面边界）、DDD（限界上下文、四层依赖方向、聚合/仓储端口、领域行为归属）、微服务架构（数据所有权、同步/异步契约、韧性、配置与部署一致性、发布与安全基线）。

### 1.1 总体判断

| 维度 | 评级 | 结论 |
| --- | --- | --- |
| 中台能力与复用 | B | 共享内核、网关、统一认证、租户、内部签名、Outbox、OpenAPI 能力等基础完整；跨域读模型存在双聚合层 |
| DDD 落地 | B- | 四层架构测试已建立；但只读查询服务绕过仓储端口，工作流领域偏贫血，例外规则过宽 |
| 微服务治理 | C+ | 网关熔断、内部 HMAC、服务独立库方向正确；K8s/Helm 运行参数断裂、Actuator 暴露、配额内部调用漏签名、发布门禁未跑完整 `verify` |
| 前端架构与安全 | B- | 统一请求封装、类型与测试基础好；权限加载失败时 fail-open、流式请求绕过令牌刷新、安全响应头不足 |
| 配置 / 脚本 / 文档 | C+ | 治理脚本体系完整；存在“评审已闭环但模板默认凭据仍在”、K8s 参数无自动校验、构建镜像与固定 JDK/mvnd 规则漂移 |

**核心风险**：当前 `k8s/deployment.yaml` 与 Helm chart 缺少多项生产必需环境变量，按现状部署会出现 Pod 启动失败、网关大量路由无法解析、跨服务聚合全部降级；这不是“后续优化”，属于生产阻断项。

## 2. 问题清单

> 严重度：**P0** 生产阻断/安全边界失效；**P1** 高概率功能或安全缺陷；**P2** 架构债与工程风险；**P3** 改进项。

### P0-1 Kubernetes 与 Helm 生产参数链不完整，部署即不可用

**证据**
- `k8s/deployment.yaml:69-74`：内嵌 Secret 只有 `DB_MASTER_USERNAME/PASSWORD`、`DB_SLAVE_USERNAME/PASSWORD`，没有 `DB_USERNAME/PASSWORD`、`DB_MASTER_URL/DB_SLAVE_URL`。
- `k8s/deployment.yaml:92-94`：K8s 默认关闭 Nacos 配置与发现；但生产路由默认是 `lb://apex-*-service`（`apex-services-bom/apex-gateway/src/main/resources/application-prod.yml:39,48,65,70,79,84,93,156,186,206`），K8s 只为 job/masking/integration/aggregation 注入了 `ROUTE_*_URI`（`k8s/deployment.yaml:176-183`），未覆盖 auth/workflow/office/file/system/knowledge。
- `apex-services-bom/apex-gateway/src/main/resources/application-prod.yml:118`：`ROUTE_KNOWLEDGE_URI` 默认 `http://127.0.0.1:8100`，K8s 未注入。
- `apex-services-bom/apex-gateway/src/main/resources/application.yml` 与 `k8s/deployment.yaml:171-174`：网关访问日志库指向 `mysql:3306`，其余服务使用 `mysql-service:3306`，主机名不一致。
- `apex-services-bom/apex-auth-service/src/main/resources/application-prod.yml:5-6`：生产 profile 必须解析 `${DB_USERNAME}`、`${DB_PASSWORD}`；K8s `apex-secrets` 未提供。
- `apex-components-parent/apex-system/src/main/resources/application-prod.yml:113-118`：system 生产动态数据源必须使用 `DB_MASTER_URL`、`DB_MASTER_USERNAME`、`DB_MASTER_PASSWORD`；K8s 只设置了 `SPRING_DATASOURCE_URL`（`k8s/deployment.yaml:380-386`），缺少 `DB_MASTER_URL`。
- `apex-services-bom/apex-workflow-service/src/main/resources/application.yml:70-73`：仍硬编码 `jdbc:mysql://localhost:3306/...`、`root`、`${DB_PASSWORD:root}`；K8s 未设置 `DB_PASSWORD`/`DB_USERNAME`，回退 `root/root`。
- `apex-services-bom/apex-file-service/src/main/resources/application.yml:34`、`apex-services-bom/apex-office-service/src/main/resources/application.yml:33`、`apex-services-bom/apex-workflow-service/src/main/resources/application.yml:33`：`APEX_SYSTEM_BASE_URL` 默认 `http://127.0.0.1:8082`，K8s 未注入。
- `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/config/OverviewProperties.java:37-41`：总览数据源默认全部 `127.0.0.1`；K8s system-service 未注入 `APEX_OVERVIEW_SOURCES_*`。
- `charts/apex-scaffold/values.yaml` 各服务 `env: {}`，`templates/deployment.yaml:58-65` 只渲染 `secretRef + svc.env`；chart 未声明必需 env，也没有渲染期完整性校验。

**影响**
- auth（缺 `DB_USERNAME/DB_PASSWORD`）与 system（缺 `DB_MASTER_URL`）启动失败；workflow/file/office 等使用错误默认凭据。
- 关闭 Nacos 时，网关 auth/workflow/office/file/system 路由无法解析；知识库路由指向 Pod 自身 localhost。
- 文件/办公/工作流租户校验、system 总览、能力用量存量指标全部静默降级。

**整改方向（具体见第 3 章批次 1）**
1. 统一 K8s/Helm 的环境变量契约：补齐所有数据库账号、密码、主从 URL；统一 `mysql-service` 主机名；为网关补齐全部 12 个 `ROUTE_*_URI`；为所有服务注入 `APEX_SYSTEM_BASE_URL`，为 system 注入总览四源地址，为 job 注入 `APEX_JOB_SYSTEM_URL`。
2. 在 `KubernetesReleaseContractTest` 与部署预检中，按 profile 校验必需环境变量和直连路由；占位密钥仍 fail-closed。
3. Helm chart 用 `values` 显式承载共享/服务级 env，或明确要求 external secret 包含固定键清单，并在 `_validate.tpl` 校验。

### P1-1 网关 Actuator 经公网 Ingress 暴露

**证据**
- `apex-services-bom/apex-gateway/src/main/resources/application.yml:421-425` 暴露 `health,info,prometheus,gateway`；网关未配置独立 `management.server.port`，Actuator 与业务共用 8080。
- `apex-services-bom/apex-gateway` 无 Spring Security 依赖，`JwtSignatureFilter` 是 `GlobalFilter`（仅路由链生效），不保护 Actuator WebFlux 端点。
- `k8s/deployment.yaml:1252-1270` Ingress `/` 直接转发到网关 Service 的 8080；`k8s/network-policy.yaml` 放行 ingress-controller → 网关 8080。
- `apex-shared-parent/apex-common/src/main/java/com/apex/scaffold/common/constant/SystemConstants.java:152-156` 的注释假设“管理端口默认绑定 127.0.0.1”，对网关不成立。

**影响**：外部可直接访问 `/actuator/prometheus`、`/actuator/gateway/routes`、`/actuator/info`；泄露内部服务名、路由拓扑与运行时指标，且可能被用于探测。

**整改方向**：网关启用独立管理端口（如 18080）且不纳入 Ingress；Actuator 暴露缩减为 `health,info,prometheus`（移除 `gateway`）；NetworkPolicy 仅允许监控抓取方访问管理端口；同步修改 `config/monitoring/prometheus/prometheus.yml`、`SystemConstants` 公共路径和相关文档。

### P1-2 文件服务存储配额内部调用未签名，配额校验被静默绕过

**证据**
- `apex-components-parent/apex-file/src/main/java/com/apex/scaffold/file/infrastructure/tenant/RemoteStorageQuotaAdapter.java:62,91-103`：直接 `WebClient.builder().build()` 调用 `/internal/v1/tenants/{tenantCode}/status`，没有 `InternalAuthExchangeFilter`，异常被 `onErrorResume` 捕获后返回空（软上限放行）。
- `apex-services-bom/apex-file-service/src/main/resources/application.yml:16-20` 开启内部签名；system 的 `InternalAuthWebFilter.java:64-105` 对未配置签名或签名不匹配直接 401/503。
- 系统内部端点要求签名且校验调用方白名单（`InternalAuthWebFilter.java:64-105`），该调用必然失败，最终表现为“配额服务不可用 → 无限制”。

**影响**：租户存储配额控制事实失效；同时掩盖内部服务集成故障，属于功能与治理双重缺陷。

**整改方向**：`RemoteStorageQuotaAdapter` 注入 `InternalAuthProperties` / `InternalServiceSigner`，通过 `InternalAuthExchangeFilter.apply(...)` 构建客户端，并显式设置内部租户头为目标 `tenantCode`；保留软上限策略但增加降级指标/告警；补充真实签名过滤器测试，禁止仅 mock 掉认证。

### P1-3 发布链路未执行完整质量门禁

**证据**
- `.github/workflows/release.yml:66-69` 发布前只执行 `mvnd test`；`scripts/release/release.sh:80-84` 三档打包使用 `-DskipTests`。
- 根门禁定义的 Failsafe IT、JaCoCo BUNDLE 阈值、PMD/p3c、Spotless 均绑定 `verify`；CI 集成测试任务跳过 JaCoCo（`.github/workflows/ci-cd.yml:265`），CI 单测任务明确“不判定覆盖率阈值”（`ci-cd.yml:98`）。
- 前端 `release-image.yml:36-97` 仅构建并推送镜像，未执行 lint、format、单测；`ci.yml:7-8` 的 `pull_request` 未包含 `dev` 分支。

**影响**：发布包可以绕过完整集成测试、覆盖率、PMD、格式检查；前端 tag 镜像可绕过全部测试。与 `AGENTS.md` “发布前必须 `mvnd -T4 -B clean verify`”及评审文档的“门禁全绿”不一致。

**整改方向**
1. 后端发布 workflow 在打包前执行 `bash scripts/ci/run-mvnd.sh -T4 -B clean verify`（固定 JDK/mvnd 环境），打包阶段再 `-DskipTests`。
2. 前端将 `ci.yml` 抽为可复用 workflow 或增加 `verify` job，`release-image.yml` 通过 `needs` 等待 lint、format、test、build 全部通过。
3. 前端 `pull_request` 补充 `dev`，使日常开发 PR 在合并前受检。

### P1-4 能力用量查询的租户边界与内部签名不一致

**证据**
- `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/service/CapabilityUsageService.java:74-80`：请求参数 `tenantId` 非空时直接覆盖 Reactor 上下文租户；为空时返回平台全量视角，服务层没有校验调用方是否平台管理员/是否有跨租户数据权限（仅 `CapabilityUsageHandler` 的 `capability:usage:read` 权限码）。
- `CapabilityUsageService.java:114-123`、`CapabilityMetricClient.java:107-119`：按目标租户查询内部统计端点。
- `InternalAuthExchangeFilter` 以当前 Reactor `TenantContext` 或显式头签名，system 的 `InternalAuthWebFilter.java:145-147` 要求签名租户与 `X-Tenant-Id`/`tenantId` 完全一致；`CapabilityMetricClient` 未设置目标租户显式头，平台管理员查询其他租户时签名租户 ≠ 目标租户，内部调用 403 后被 `onErrorResume` 静默降级为空。

**影响**：权限配置宽松时会跨租户读取用量；即使权限正确，平台管理员查看单租户存量指标也会静默为空，监控口径失真。

**整改方向**：服务层强制租户范围（非平台管理员只能查询当前租户；平台管理员跨租户需显式权限 + 审计）；`CapabilityMetricClient` 按目标 `tenantId` 设置内部签名租户头；补齐“跨租户拒绝/平台管理员成功/普通租户成功”测试。

### P2-1 DDD 只读查询例外过宽，工作流应用层直接依赖 Mapper/PO

**证据**
- `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/arch/BusinessDddLayeringArchTest.java:56-59`：以 `QueryService/StatisticsService/StatsService/LogService` 后缀整体放行应用层对 `infrastructure/interfaces` 的依赖。
- `apex-components-parent/apex-workflow/src/main/java/com/apex/scaffold/workflow/application/query/WorkflowQueryService.java:13-18` 直接 import `infrastructure.persistence.mapper.*` 与 `po.*`；同目录 `WorkflowStatisticsService.java:7-8`、`WorkflowInternalStatsService` 同类。
- 工作流业务库 `domain` 约 13 个 Java 文件、`application` 约 12 个；流程规则和状态判断大量留在应用服务/Mapper 查询中。

**影响**：读模型与持久化模型绑定，领域规则难独立测试；后缀例外会继续吸纳新的越层依赖，DDD 护栏形同虚设。

**整改方向**：将工作流查询服务改为依赖领域 `WorkflowQueryPort`，由 `infrastructure/query` 适配器实现 Mapper/PO 查询；架构测试的读模型例外从“后缀”收敛为“显式文件白名单”，新增越层直接失败；补领域行为单测。

### P2-2 跨域聚合职责重叠：system 与 aggregation-service 各自直接聚合多个域

**证据**
- `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/service/OverviewFacadeService.java:32,106,138-142` 直接调用 file/workflow/integration/office 内部端点并实现降级；`CapabilityMetricClient.java:107-119` 又独立直连 file/workflow/integration。
- `apex-services-bom/apex-aggregation-service/src/main/java/com/apex/scaffold/aggregationservice/application/UnifiedTodoAggregationService.java:56,116-120` 实现另一套 workflow/office 聚合、超时、舱壁与降级。

**影响**：两套聚合层各自维护超时、身份透传、配置和降级口径，易产生指标/状态不一致；system 同时承担控制面与数据面读聚合，边界模糊。

**整改方向**：在 `docs/specs/` 记录聚合边界 ADR：`apex-aggregation-service` 作为跨域业务读模型统一入口，system 仅保留控制面/平台计量聚合；短期抽取共享的带内部签名、超时、舱壁的聚合客户端与配置模型，长期将总览/存量指标迁入 aggregation-service；新增跨域聚合需评审归属。

### P2-3 README 宣称 MySQL/PostgreSQL 双运行时，实际生产配置固定 MySQL

**证据**
- `README.md:130` 称迁移含 MySQL/PostgreSQL 两套目录，“实际选择由服务数据源及 Flyway 配置决定”。
- auth/workflow/file/office/knowledge/system-service 的 `application.yml` 均硬编码 `locations: classpath:db/migration/mysql`（如 `apex-services-bom/apex-auth-service/src/main/resources/application.yml:89`、`apex-workflow-service/.../application.yml:78`、`apex-services-bom/apex-system-service/.../application.yml:402`）。
- auth 生产 profile 硬编码 MySQL JDBC URL、驱动与 R2DBC URL（`apex-auth-service/src/main/resources/application-prod.yml:3-6,17-18`）；system 生产 Druid `driver-class-name`/`db-type` 固定 MySQL（`apex-system/src/main/resources/application-prod.yml:122,127`），仅 Flyway 路径使用 `${apex.database.type:mysql}`（`:256`）。
- 双库测试验证的是迁移脚本/部分仓储，不是完整服务在 PostgreSQL 下的生产启动与运行时兼容。

**影响**：按文档切换 PostgreSQL 会在启动或迁移阶段失败；交付与售前承诺存在事实风险。

**整改方向（建议决策：暂按 MySQL 生产运行时收口）**：README、交付与配置文档明确“MySQL 为受支持生产运行时；PostgreSQL 迁移脚本为中远期兼容资产”；在 ADR 中登记真正支持 PostgreSQL 所需的驱动、方言、Flyway `{vendor}`、启动级双库测试清单。若业务要求立即支持 PostgreSQL，则单独立项，不在本次小修中伪装完成。

### P2-4 前端权限加载失败时 fail-open，动态路由忽略权限参数

**证据**
- `src/stores/permission.ts:22-28`：权限列表为空时 `hasPermission` 返回 `true`（注释明确 fail-open）。
- `src/stores/user.ts:114-118`：`getMyRoles()`、`getMyPermissions()` 失败均 `.catch(() => [])`，权限接口故障会得到空数组并触发 fail-open。
- `src/router/dynamic.ts:10-14,155-158`：路由生成不读取菜单 `status`，`permissions` 参数当前未参与过滤，隐藏菜单也注册路由；`dynamic.ts` 注释承认该口径。

**影响**：权限接口异常或权限未加载完成时，所有操作按钮反而可见；前端路由层不作为越权防线（最终仍依赖后端），但与“最小可见”和故障安全目标相反。

**整改方向**：用户 store 增加 `permissionsLoaded`/加载失败状态；未加载或失败时 `hasPermission` 返回 `false`（平台超管按显式标记放行）；动态路由按 `meta.permission` 与菜单可见性/状态生成；路由守卫校验权限；补权限接口失败单测与 E2E。

### P2-5 SSE/流式问答绕过统一 401 刷新，令牌过期后反复失败

**证据**
- `src/utils/notification-stream.ts:88-104`：原生 `fetch` 自带 `Authorization`；非 2xx 直接按断线退避，注释依赖“业务请求刷新令牌后重连自愈”。
- `src/views/knowledge/chat/index.vue:200-212`：知识库问答同样原生 `fetch`，401 只显示失败，不触发刷新/重试。
- `src/utils/request.ts:120-134` 的并发刷新逻辑只覆盖 Axios 请求。

**影响**：用户仅停留通知/问答页面、无其他业务请求时，access token 过期后 SSE 持续 401 重连、问答不可用，直到手工刷新或发起其他请求。

**整改方向**：在 `src/utils/request.ts` 暴露单例刷新入口（复用 `refreshPromise`），新增 `authorizedFetch`：遇 401 只刷新一次并带新 token 重放；SSE 建连/重连与知识库问答统一使用；刷新失败统一登出；补假时钟/并发单测。

### P2-6 部署模板组合生产 profile 时仍带默认凭据，“已闭环”记录与事实不符

**证据**
- `podman-compose.yml:52`：默认 `SPRING_PROFILES_ACTIVE=prod,enterprise`；同文件 `:64-65,71,76` 默认 `DB_USERNAME=root`、`DB_PASSWORD=apex-root`、`REDIS_PASSWORD=apex-redis-password`。
- `k8s/deployment.yaml:69-80` 模板 Secret 仍是 `root`、`changeme-*`、`change-this-*`。
- `docs/reviews/2026-12-23-full-repo-review.md:202-205` 将“P2-B4 默认凭据去硬编码”标记为 2026-12-24 已闭环。

**影响**：按默认命令启动“生产 profile”组合会使用公开可猜的口令；评审闭环证据失真，后续审计会误判风险已消除。

**整改方向**：`podman-compose.yml` 非 dev 环境改为 `${DB_USERNAME:?required}` / `${DB_PASSWORD:?required}` / `${REDIS_PASSWORD:?required}`，本地默认值迁入 `podman-compose.dev.yml` 或 `.env.example`；部署预检扫描 compose/K8s/Helm 渲染结果中的占位与默认口令；在 `docs/records/` 追加更正说明，而不是改写旧记录。

### P2-7 外部依赖客户端缺少统一超时/连接池约束

**证据**
- `apex-components-parent/apex-auth/src/main/java/com/apex/scaffold/auth/infrastructure/kms/VaultKmsService.java:49-55,63-73`：`WebClient` 未配置连接/响应超时，每次加解密调用无 `.timeout`。
- `apex-shared-parent/apex-common/src/main/java/com/apex/scaffold/common/security/JwksFetcher.java:58`：`WebClient.builder().build()`，拉取调用未显式超时（仅后台周期重试）。
- 其余跨服务客户端（如 gateway 的 TenantCapabilityClient/ClientTierClient/RevocationCacheService、system 的 OverviewFacadeService/CapabilityMetricClient）已设置调用超时，口径不统一。

**影响**：Vault 或 JWKS 端网络半开/卡死时，认证加解密请求或公钥刷新长期挂起，线程/连接资源被占用，且没有统一监控口径。

**整改方向**：统一从 `ManagedWebClientFactory` 或共享 `WebClient` 定制器设置连接超时、响应超时、最大内存与指标；Vault 调用增加有界超时、错误映射与熔断；JWKS 拉取增加超时并保留旧快照；补延迟故障测试。

### P2-8 容器构建工具链与固定 JDK/mvnd 规则漂移，基础镜像未固定

**证据**
- `Containerfile:28` 使用 `maven:3.9-eclipse-temurin-21`，`:138,141,169` 使用 `mvn` 而非项目规定的 `mvnd 2.0.0-rc-3` 与 JDK `21.0.13.0+9-tem`；`:169` 打包 `-DskipTests`。
- 后端基础镜像 `:28,178`、前端 `Containerfile:13,32`（`node:22-alpine`、`nginx:1.27-alpine`）均未固定 digest；前端构建镜像也非项目 Node 版本基线。

**影响**：镜像内构建环境与本地门禁不一致，可能出现“本地 verify 通过、镜像构建行为不同”；上游标签漂移会破坏可复现性。

**整改方向**：发布流水线使用已通过 `clean verify` 的 `prebuilt` 产物打镜像（避免在镜像内重复构建）；`source` 模式固定 JDK 21.0.13.0+9-tem 与 mvnd 2.0.0-rc-3；全部基础镜像固定 tag + digest，并纳入 `ContainerBuildContractTest`。

### P2-9 前端安全基线：本地存储令牌与响应头不足

**证据**
- `src/utils/auth.ts:22-31,47-56,73-106`：access/refresh token 与租户标识均存 `localStorage`。
- `/Users/work/apex-admin-web/container/nginx.conf:55-56` 仅设置 `X-Content-Type-Options`、`X-Frame-Options`；未见 CSP、Referrer-Policy、Permissions-Policy（HSTS/TLS 由外层 Ingress 承担）。
- 静态资源 location 覆盖了父级 `add_header`，新增头部需在子 location 同步（文件注释已说明）。

**影响**：一旦出现 XSS（包括低代码渲染或第三方依赖），长期 refresh token 可被读取；缺少 CSP 使浏览器侧纵深防御不足。

**整改方向**：先在 nginx 与 Ingress 增加 CSP（按实际资源来源白名单）、`Referrer-Policy`、`Permissions-Policy`，`index.html` 使用 `no-store`；评估将 refresh token 迁至 `HttpOnly; Secure; SameSite` Cookie（访问令牌保留内存/短 TTL），该迁移需单独接口契约变更评审。

### P3-1 NetworkPolicy 出站仅限端口不限目标

- **证据**：`k8s/network-policy.yaml` 出站对 3306/6379/8848/9848/9876/10911/7700/1883 仅按端口放行，注释已自认“等价于允许访问任意 IP 的这些端口”。
- **影响**：同命名空间任意 Pod 可探测/连接外部同端口服务，横向移动面偏大。
- **建议**：基础设施在集群内时用 `namespaceSelector`/`podSelector`，集群外时用 `ipBlock` 收紧；保留 DNS 与同命名空间必要流量；补策略回归清单。

### P3-2 网关访问日志过滤器手动 `subscribe()` 失去错误可观测性

- **证据**：`apex-services-bom/apex-gateway/src/main/java/com/apex/scaffold/gateway/filter/RequestLoggingFilter.java:177` 直接 `accessLogService.save(record).subscribe()`。
- **影响**：写库失败无人订阅 `onError`，可能产生 Reactor `ErrorCallbackNotImplemented` 或静默丢失；请求链末端缺少背压/队列约束。
- **建议**：改为有界 `Sinks.Many` + 独立后台消费，或 `flatMap`/`doOnSuccess` 显式错误处理与指标；确保仍不阻塞事件循环。

### P3-3 文档基线与治理校验存在漂移

- **证据**：`AGENTS.md` 第 0.3 节仍写 SVG 基线 271；当前 `docs/` 实测 SVG 272、MMD 92。此前评审把默认凭据整改标记为闭环，但 `podman-compose.yml` 仍保留默认值；K8s 预检只扫描占位值，未校验必需环境变量集合。
- **影响**：图表基线与闭环记录可信度下降；新环境可按“已修复”假设直接部署并踩坑。
- **建议**：更新基线并记录新增图来源；在 `docs/records/` 追加更正记录；把“必需环境变量集合校验”“默认凭据扫描”纳入预检与 `verify-docs.sh` 之外对应的部署检查脚本。

## 3. 修改方案（确认后执行）

### 批次 0：报告归档与任务登记

1. 新增 `docs/reviews/2026-12-24-architecture-review.md`（本报告正文）与 `docs/plans/2026-12-24-architecture-remediation-plan.md`（本方案）。
2. 在 `docs/README.md`、`docs/tasks/project-tasks.md` 登记评审与整改任务（按 P0/P1/P2/P3 建条目，状态 `待确认`）。
3. 本轮不改业务代码；完成批次后按 `docs/reference/ai-knowledge/07-change-memory.md` 追加条目。

### 批次 1：P0 / P1（建议优先执行）

| 编号 | 修改文件 / 位置 | 具体修改 | 验收 |
| --- | --- | --- | --- |
| P0-1 | `k8s/deployment.yaml`、`charts/apex-scaffold/{values.yaml,values-prod.yaml,values-dev.yaml,templates/deployment.yaml,templates/_validate.tpl}`、`apex-tools-parent/apex-tools-build/bin/apex.sh`、`scripts/governance/check-helm-chart.sh`、`KubernetesReleaseContractTest` | 补齐 Secret 的 DB 凭据/主从 URL；各服务统一注入 DB/系统基址/总览四源；网关关闭 Nacos 时注入全部 12 个 `ROUTE_*_URI`，统一 `mysql-service`；Helm values 显式承载 env 并校验必需键；预检校验必需环境变量与直连路由 | `helm template` 与 `kubectl apply --dry-run=client` 通过；契约测试断言必需 env；新环境 Pod 能启动，网关各路由不再指向 localhost |
| P1-1 | `apex-services-bom/apex-gateway/src/main/resources/application*.yml`、`k8s/deployment.yaml`、`k8s/network-policy.yaml`、`config/monitoring/prometheus/prometheus.yml`、`SystemConstants.java` | 网关管理端口独立（建议 18080）、不挂 Ingress；暴露缩减为 `health,info,prometheus`；监控仅从内部访问管理端口；更新公共路径注释/白名单与抓取目标 | 外部访问 `/actuator/gateway/routes`、`/actuator/prometheus` 返回拒绝/404；监控抓取正常 |
| P1-2 | `apex-components-parent/apex-file/.../RemoteStorageQuotaAdapter.java` 及其测试、file-service 配置 | 使用 `InternalAuthExchangeFilter` 并显式设置目标租户头；增加带真实内部认证过滤器的测试；软上限降级增加指标/日志 | 带签名请求通过系统内部认证；配额超限时上传被拒；签名缺失时不再静默通过 |
| P1-3 | `.github/workflows/release.yml`、`.github/workflows/ci-cd.yml`、`/Users/work/apex-admin-web/.github/workflows/{ci.yml,release-image.yml}` | 后端发布前 `clean verify`；前端 release-image 前置 lint/format/test/build，PR 触发补 `dev` | 发布 workflow 依赖完整门禁；故障注入（单测/覆盖率/格式）会阻断打包与镜像推送 |
| P1-4 | `CapabilityUsageHandler.java`、`CapabilityUsageService.java`、`CapabilityMetricClient.java` 及测试 | 非平台管理员强制当前租户；平台管理员跨租户需显式权限并审计；内部指标调用按目标租户签名 | 跨租户普通用户被拒；平台管理员单租户指标非空；同租户查询正常 |

> 批次 1 不得引入接口字段破坏性变化；若需改 DTO/路径，先按治理要求在 `docs/specs/` 出契约方案。

### 批次 2：P2 架构债与工程基线

1. **DDD 读模型收口**：新增 `WorkflowQueryPort` 与 infrastructure 查询适配器，`WorkflowQueryService`/`WorkflowStatisticsService`/`WorkflowInternalStatsService` 去掉 Mapper/PO import；`BusinessDddLayeringArchTest` 将后缀例外收敛为显式文件白名单，迁移完成一个删除一个。
2. **聚合边界**：先落 ADR 明确 system 控制面聚合 vs aggregation-service 业务读模型；抽取共享内部认证/超时/舱壁聚合客户端，统一总览与能力指标配置；迁移本身单独立项，不在本批做大规模路由迁移。
3. **数据库口径**：按“生产运行时 MySQL、PostgreSQL 迁移资源兼容资产”修正 README、交付配置文档与 OpenAPI/运维说明；新增 ADR 列明若支持 PostgreSQL 所需的运行时改造与双库启动验收。
4. **前端权限/路由**：`src/stores/user.ts` 增加加载状态；`permission.ts` 改为未加载/失败 fail-closed；`dynamic.ts` 与路由守卫消费 `permissions`/菜单状态；补 Vitest 与 Playwright 权限场景。
5. **前端流式认证**：`src/utils/request.ts` 导出单例刷新函数与 `authorizedFetch`；`notification-stream.ts`、`views/knowledge/chat/index.vue` 改为 401 刷新一次后重放；刷新失败统一登出；补并发 401 测试。
6. **默认凭据**：`podman-compose.yml` 移除 prod 默认口令，改为必填变量；本地默认值迁至开发用 compose/env；部署预检扫描 compose/Helm/K8s 渲染结果。
7. **外部客户端超时**：`VaultKmsService`、`JwksFetcher` 及共享 `ManagedWebClientFactory` 增加连接/响应超时、错误映射、指标；补延迟故障测试。
8. **镜像可复现**：release 流水线改用 `prebuilt` 产物；source 构建固定 JDK/mvnd；前后端基础镜像固定 digest；更新 `ContainerBuildContractTest`。
9. **前端安全头**：在 nginx/Ingress 增加 CSP、Referrer-Policy、Permissions-Policy 与入口 HTML `no-store`；将 refresh token迁移为 HttpOnly Cookie 另立接口契约任务，不与本批混提。

### 批次 3：P3 与治理收尾

1. 收紧 `k8s/network-policy.yaml` 基础设施出站规则并补策略清单。
2. 将 `RequestLoggingFilter` 的手动 `subscribe()` 改为有界异步落库管道。
3. 重新实测图表数量并更新 `AGENTS.md` 基线、在 `docs/records/` 追加默认凭据闭环更正说明；更新 `docs/README.md` 与任务盘。

## 4. 假设与待确认决策

1. **部署目标**：K8s 与 podman-compose 都需要在关闭 Nacos 时可直接运行（与 `k8s/deployment.yaml` 的默认值一致）；服务 DNS 采用 `apex-*-service:端口`。
2. **数据库支持**：默认按 MySQL 唯一生产运行时收口文档；PostgreSQL 迁移目录继续保留并做配对/语法测试，不宣称生产可用。若要求真正支持 PostgreSQL，请指示，该部分将单独立项并显著增加工作量。
3. **存储配额**：保留“租户中心不可达时软上限放行”的产品语义；本次修复认证链路与降级可观测性，不擅自改为硬拒绝。
4. **接口兼容**：批次 1–2 不修改对外业务 API 字段与路径；需修改时先写 `docs/specs/` 契约方案并分批评审。
5. **提交边界**：文档治理、部署/构建脚本、后端功能、前端功能按类别分次提交；不在未授权时 `git push`。

## 5. 验证与回滚

### 5.1 每批完成后执行

```bash
# 后端（固定 JDK/mvnd）
source scripts/build/init-build-env.sh
bash scripts/governance/verify-docs.sh --strict
bash scripts/governance/audit-backend-rules.sh --strict
mvnd -T4 -B -pl :apex-gateway,:apex-system,:apex-system-service,:apex-file,:apex-tools-build -am test
# 完整门禁在批次收口时执行
mvnd -T4 -B clean verify

# 部署清单离线校验
helm template apex charts/apex-scaffold -f charts/apex-scaffold/values-prod.yaml >/tmp/apex-rendered.yaml
kubectl apply --dry-run=client -f k8s/deployment.yaml
bash scripts/governance/check-helm-chart.sh

# 前端
cd /Users/work/apex-admin-web
npm ci
npm run lint
npm run format:check
npm run test:report
npm run build
```

新增/修改的 K8s 环境变量与路由需在 `KubernetesReleaseContractTest` 中冻结；新增前端权限/SSE 行为需有 Vitest 用例。若本地无 K8s 集群，`kubectl apply --dry-run=client`、`helm template` 与契约测试只能证明清单/模板层面，真实集群启动需另行记录为未验证项。

### 5.2 回滚

- 每批独立提交，回滚用 `git revert <commit>`；不覆盖工作区他人改动。
- 部署参数批次回滚时，必须同时回滚 Helm values 与静态 manifest，避免两套入口再次漂移。
- 文档更正仅在 `docs/records/` 追加记录，不回写历史评审结论。
