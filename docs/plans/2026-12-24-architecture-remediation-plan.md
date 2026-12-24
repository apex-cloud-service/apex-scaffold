# 2026-12-24 架构评审整改实施计划

> 本计划是 [2026-12-24 架构评审报告](../reviews/2026-12-24-architecture-review.md) 的执行清单，问题证据与详细方案以评审报告为准；同一结论不重复维护。

## 执行批次

1. **批次 0**：评审报告归档、计划登记、任务盘与文档索引更新。
2. **批次 1（P0/P1）**：K8s/Helm 生产参数与校验、网关 Actuator 独立管理端口、存储配额内部签名、发布门禁、能力用量租户边界与内部签名。
3. **批次 2（P2）**：DDD 读模型收口、聚合边界 ADR、数据库口径、前端权限/流式认证/安全头、默认凭据、外部客户端超时、构建可复现性。
4. **批次 3（P3）**：NetworkPolicy、网关访问日志订阅、文档基线更正。

## 当前进展

- 批次 0：报告、计划、整改记录已归档。
- 批次 1：已实施并完成受影响模块验证，状态「待复核」（详见任务盘 `BE-118`、`FE-040`）；完整 `clean verify` 通过；真实集群部署待验证。
- 批次 2：
  - 前端权限 fail-closed、流式 401 刷新、安全头、默认凭据、外部客户端超时与数据库口径文档已实施。
  - **DDD 读模型收口已完成**：工作流查询/统计服务改依赖领域端口 `WorkflowQueryPort`/`WorkflowStatisticsPort`（`domain/query`），MyBatis-Plus 查询适配器位于 `infrastructure/query`；`UnifiedBusinessLogService` 改依赖 `domain/log/UnifiedBusinessLogQueryPort`，适配器位于 `infrastructure/persistence/repository`；`BusinessDddLayeringArchTest` 删除只读查询白名单，新增越层直接失败；补齐端口/适配器单测。
  - **构建可复现性（完整）已完成**：后端与前端 Containerfile 的 `FROM` 全部固定 `tag@sha256` 并纳入 `ContainerBuildContractTest`；后端 source 模式 builder 改为 `eclipse-temurin:21.0.13_9-jdk-jammy` tag+digest + 固定 `mvnd 2.0.0-rc-3`（归档 sha512 校验、版本断言）；CI `build-image` 改为依赖 `package-artifacts` 下载 enterprise 档 jar 并以 `BUILD_MODE=prebuilt` 构建。
  - **聚合层长期迁移已完成**：`OverviewFacadeService`/`OverviewProperties`/`OverviewResponse`/`PlatformOverview*`/`InternalOverview*` 从 `apex-system` 迁入 `apex-aggregation-service`；权限经 system 新增内部端点 `GET /internal/v1/permissions/check`（内部签名 + 可信租户）校验 `system:monitor:view`；网关路由、K8s/Helm/Compose/`apex.sh` 环境变量与测试同步；`CapabilityMetricClient` 保留在 system。
  - **PostgreSQL 运行时配置化已完成**：`APEX_DATABASE_TYPE` 贯通 MyBatis 方言/Druid/Flyway `{vendor}`；各服务数据源与认证 R2DBC 支持 `SPRING_*` 覆盖；修复 `RAND()/RANDOM()`、`INSERT IGNORE`、`LIMIT offset`、`DATE()` 等 MySQL 专有 SQL；默认生产仍为 MySQL。
  - **refresh token HttpOnly Cookie 已完成**：后端 auth/oauth2/office 下发并轮换 Cookie（响应体 `@JsonIgnore`），前端 axios `withCredentials` 且移除 localStorage 刷新令牌。
- 批次 3：网关访问日志错误消费与文档说明已实施；**NetworkPolicy 出站收紧已完成模板化**：Helm 与 `k8s/network-policy.yaml` 出站默认拒绝，仅放行 kube-dns、同 namespace 与 `infraNamespace`/`infraCidrs` 的基础设施端口；Helm 启用时必须配置 `infraNamespace` 或 `infraCidrs` 否则渲染失败；Helm chart 用临时 helm 3.16.4 完成 `helm lint`、`helm template`（59 资源）与 fail-closed 场景验证，真实集群部署仍未验证。

## 验证要求

- 后端：`bash scripts/governance/verify-docs.sh --strict`、`bash scripts/governance/audit-backend-rules.sh --strict`，以及受影响模块 `mvnd test`；最终以 `mvnd -T4 -B clean verify` 为准。
- 前端：`npm run lint`、`npm run format:check`、`npm run test:report`、`npm run build`。
- 部署：`helm lint`、`helm template`（已用临时 helm 3.16.4 通过）、`kubectl apply --dry-run=client` 与 `KubernetesReleaseContractTest`；真实集群启动需另行验证。
