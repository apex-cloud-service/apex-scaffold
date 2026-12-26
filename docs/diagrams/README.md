# Apex Scaffold 图表索引（按类型分子目录）

> 2026-12-26 目录规范 v2：原平铺编号图表已按类型迁移至子目录并重命名为语义 kebab-case 文件名；`.mmd` 源与同名 `.svg` 成对保留。
> 全库图表基线：**271 SVG / 92 MMD**（含 `_templates/` 4 张与 `_icon_sources/` 83 张图标源，与 2026-12-03 基线一致）。
> 历史图（迁移前的编号文件名）见迁移映射清单 `docs/records/2026-12-26-ai-project-layout-map.tsv`。

## 目录结构

| 目录 | 内容 |
| --- | --- |
| `architecture/` | 系统/逻辑/物理/技术架构、依赖、分层、多租户、缓存、限流熔断 |
| `deployment/` | 部署拓扑、运行拓扑、容器/Compose |
| `flow/` | 业务流程、数据流、交互流 |
| `sequence/` | 时序图（另见 [sequence/README.md](./sequence/README.md) 历史时序图集索引） |
| `er/` | ER 图与表结构 |
| `uml/` | UML 类图与领域模型 |
| `state/` | 状态机 |
| `module/` | 模块/包结构 |
| `attachments/` | 文档附属图（`plans/`、`specs/`、`reviews/`） |
| `_templates/` | 图表模板（保留原文件名） |
| `_icon_sources/` | 第三方图标源素材（保留，不参与索引与重命名） |

## 命名与新增规则

1. 文件名：小写 kebab-case 语义名，不带数字前缀；同类型目录内唯一。
2. 新增图必须同时提供 `.mmd` 源与同名 `.svg` 导出件，放入对应类型子目录；禁止平铺在 `docs/diagrams/` 根目录。
3. 禁止删除既有图表；修订用 `-v2` 后缀新增版本并在 `docs/records/` 记录差异。
4. 图表按类型索引如下（每个类型内按文件名排序）。

---

## 图表清单

### `architecture/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| adaptive-rate-limiter | — | [architecture/adaptive-rate-limiter.svg](architecture/adaptive-rate-limiter.svg) |
| aggregation-todo-architecture | [architecture/aggregation-todo-architecture.mmd](architecture/aggregation-todo-architecture.mmd) | [architecture/aggregation-todo-architecture.svg](architecture/aggregation-todo-architecture.svg) |
| api-gateway-architecture | [architecture/api-gateway-architecture.mmd](architecture/api-gateway-architecture.mmd) | [architecture/api-gateway-architecture.svg](architecture/api-gateway-architecture.svg) |
| api-testing-feedback-loop | — | [architecture/api-testing-feedback-loop.svg](architecture/api-testing-feedback-loop.svg) |
| api-version-evolution | — | [architecture/api-version-evolution.svg](architecture/api-version-evolution.svg) |
| audit-log-architecture | [architecture/audit-log-architecture.mmd](architecture/audit-log-architecture.mmd) | [architecture/audit-log-architecture.svg](architecture/audit-log-architecture.svg) |
| auth-center-architecture | — | [architecture/auth-center-architecture.svg](architecture/auth-center-architecture.svg) |
| auto-retry-architecture | [architecture/auto-retry-architecture.mmd](architecture/auto-retry-architecture.mmd) | [architecture/auto-retry-architecture.svg](architecture/auto-retry-architecture.svg) |
| axios-request-interceptor | — | [architecture/axios-request-interceptor.svg](architecture/axios-request-interceptor.svg) |
| boot-all-assembly-architecture | [architecture/boot-all-assembly-architecture.mmd](architecture/boot-all-assembly-architecture.mmd) | [architecture/boot-all-assembly-architecture.svg](architecture/boot-all-assembly-architecture.svg) |
| cache-consistency | [architecture/cache-consistency.mmd](architecture/cache-consistency.mmd) | [architecture/cache-consistency.svg](architecture/cache-consistency.svg) |
| cache-consistency-strategy | — | [architecture/cache-consistency-strategy.svg](architecture/cache-consistency-strategy.svg) |
| cache-snapshot-fallback | — | [architecture/cache-snapshot-fallback.svg](architecture/cache-snapshot-fallback.svg) |
| cicd-pipeline | — | [architecture/cicd-pipeline.svg](architecture/cicd-pipeline.svg) |
| codegen-pipeline | — | [architecture/codegen-pipeline.svg](architecture/codegen-pipeline.svg) |
| codegen-template-system | — | [architecture/codegen-template-system.svg](architecture/codegen-template-system.svg) |
| configuration-hierarchy | — | [architecture/configuration-hierarchy.svg](architecture/configuration-hierarchy.svg) |
| data-permission-aspect | — | [architecture/data-permission-aspect.svg](architecture/data-permission-aspect.svg) |
| data-permission-filter | — | [architecture/data-permission-filter.svg](architecture/data-permission-filter.svg) |
| datasource-switch-architecture | [architecture/datasource-switch-architecture.mmd](architecture/datasource-switch-architecture.mmd) | [architecture/datasource-switch-architecture.svg](architecture/datasource-switch-architecture.svg) |
| datasource-switch-architecture-2 | — | [architecture/datasource-switch-architecture-2.svg](architecture/datasource-switch-architecture-2.svg) |
| ddd-layered-dependency | [architecture/ddd-layered-dependency.mmd](architecture/ddd-layered-dependency.mmd) | [architecture/ddd-layered-dependency.svg](architecture/ddd-layered-dependency.svg) |
| disaster-recovery-high-availability | — | [architecture/disaster-recovery-high-availability.svg](architecture/disaster-recovery-high-availability.svg) |
| distributed-bulkhead-isolation | — | [architecture/distributed-bulkhead-isolation.svg](architecture/distributed-bulkhead-isolation.svg) |
| domain-event-outbox-pattern | — | [architecture/domain-event-outbox-pattern.svg](architecture/domain-event-outbox-pattern.svg) |
| dynamic-route-resolution | — | [architecture/dynamic-route-resolution.svg](architecture/dynamic-route-resolution.svg) |
| event-driven-architecture | [architecture/event-driven-architecture.mmd](architecture/event-driven-architecture.mmd) | [architecture/event-driven-architecture.svg](architecture/event-driven-architecture.svg) |
| frontend-api-integration | — | [architecture/frontend-api-integration.svg](architecture/frontend-api-integration.svg) |
| frontend-vue3-architecture | — | [architecture/frontend-vue3-architecture.svg](architecture/frontend-vue3-architecture.svg) |
| fulltext-search-pipeline | — | [architecture/fulltext-search-pipeline.svg](architecture/fulltext-search-pipeline.svg) |
| i18n-internationalization | — | [architecture/i18n-internationalization.svg](architecture/i18n-internationalization.svg) |
| idempotent-api-mechanism | — | [architecture/idempotent-api-mechanism.svg](architecture/idempotent-api-mechanism.svg) |
| integration-functional-architecture | [architecture/integration-functional-architecture.mmd](architecture/integration-functional-architecture.mmd) | [architecture/integration-functional-architecture.svg](architecture/integration-functional-architecture.svg) |
| keycloak-integration-architecture | — | [architecture/keycloak-integration-architecture.svg](architecture/keycloak-integration-architecture.svg) |
| knowledge-functional-architecture | [architecture/knowledge-functional-architecture.mmd](architecture/knowledge-functional-architecture.mmd) | [architecture/knowledge-functional-architecture.svg](architecture/knowledge-functional-architecture.svg) |
| leaky-bucket-algorithm | — | [architecture/leaky-bucket-algorithm.svg](architecture/leaky-bucket-algorithm.svg) |
| license-generation-distribution | — | [architecture/license-generation-distribution.svg](architecture/license-generation-distribution.svg) |
| local-rate-limiter-architecture | — | [architecture/local-rate-limiter-architecture.svg](architecture/local-rate-limiter-architecture.svg) |
| logical-architecture | — | [architecture/logical-architecture.svg](architecture/logical-architecture.svg) |
| login-biometric-mfa | [architecture/login-biometric-mfa.mmd](architecture/login-biometric-mfa.mmd) | [architecture/login-biometric-mfa.svg](architecture/login-biometric-mfa.svg) |
| login-biometric-mfa-v2 | [architecture/login-biometric-mfa-v2.mmd](architecture/login-biometric-mfa-v2.mmd) | [architecture/login-biometric-mfa-v2.svg](architecture/login-biometric-mfa-v2.svg) |
| loki-log-aggregation | — | [architecture/loki-log-aggregation.svg](architecture/loki-log-aggregation.svg) |
| masking-service-architecture | [architecture/masking-service-architecture.mmd](architecture/masking-service-architecture.mmd) | [architecture/masking-service-architecture.svg](architecture/masking-service-architecture.svg) |
| maven-parent-inheritance | [architecture/maven-parent-inheritance.mmd](architecture/maven-parent-inheritance.mmd) | [architecture/maven-parent-inheritance.svg](architecture/maven-parent-inheritance.svg) |
| meilisearch-fulltext-search | — | [architecture/meilisearch-fulltext-search.svg](architecture/meilisearch-fulltext-search.svg) |
| message-mq-publish-consume | [architecture/message-mq-publish-consume.mmd](architecture/message-mq-publish-consume.mmd) | [architecture/message-mq-publish-consume.svg](architecture/message-mq-publish-consume.svg) |
| message-queue-reliability | — | [architecture/message-queue-reliability.svg](architecture/message-queue-reliability.svg) |
| message-queue-reliability-architecture | [architecture/message-queue-reliability-architecture.mmd](architecture/message-queue-reliability-architecture.mmd) | [architecture/message-queue-reliability-architecture.svg](architecture/message-queue-reliability-architecture.svg) |
| monitoring-configuration | — | [architecture/monitoring-configuration.svg](architecture/monitoring-configuration.svg) |
| multi-level-cache-architecture | [architecture/multi-level-cache-architecture.mmd](architecture/multi-level-cache-architecture.mmd) | [architecture/multi-level-cache-architecture.svg](architecture/multi-level-cache-architecture.svg) |
| multi-level-cache-architecture-2 | — | [architecture/multi-level-cache-architecture-2.svg](architecture/multi-level-cache-architecture-2.svg) |
| multi-tenant-isolation-architecture | [architecture/multi-tenant-isolation-architecture.mmd](architecture/multi-tenant-isolation-architecture.mmd) | [architecture/multi-tenant-isolation-architecture.svg](architecture/multi-tenant-isolation-architecture.svg) |
| nacos-service-discovery | — | [architecture/nacos-service-discovery.svg](architecture/nacos-service-discovery.svg) |
| oauth2-authorization-server-architecture | — | [architecture/oauth2-authorization-server-architecture.svg](architecture/oauth2-authorization-server-architecture.svg) |
| oauth2-grant-types-comparison | — | [architecture/oauth2-grant-types-comparison.svg](architecture/oauth2-grant-types-comparison.svg) |
| office-platform-architecture | — | [architecture/office-platform-architecture.svg](architecture/office-platform-architecture.svg) |
| openapi-documentation | — | [architecture/openapi-documentation.svg](architecture/openapi-documentation.svg) |
| operation-log-aspect | — | [architecture/operation-log-aspect.svg](architecture/operation-log-aspect.svg) |
| overall-system-architecture | [architecture/overall-system-architecture.mmd](architecture/overall-system-architecture.mmd) | [architecture/overall-system-architecture.svg](architecture/overall-system-architecture.svg) |
| physical-architecture | — | [architecture/physical-architecture.svg](architecture/physical-architecture.svg) |
| prometheus-grafana-monitoring | — | [architecture/prometheus-grafana-monitoring.svg](architecture/prometheus-grafana-monitoring.svg) |
| quality-gate-pipeline | — | [architecture/quality-gate-pipeline.svg](architecture/quality-gate-pipeline.svg) |
| rate-limit-circuit-breaker | — | [architecture/rate-limit-circuit-breaker.svg](architecture/rate-limit-circuit-breaker.svg) |
| rate-limit-sentinel | [architecture/rate-limit-sentinel.mmd](architecture/rate-limit-sentinel.mmd) | [architecture/rate-limit-sentinel.svg](architecture/rate-limit-sentinel.svg) |
| read-degradation-snapshot | — | [architecture/read-degradation-snapshot.svg](architecture/read-degradation-snapshot.svg) |
| redis-watchdog-lock | — | [architecture/redis-watchdog-lock.svg](architecture/redis-watchdog-lock.svg) |
| rocketmq-message-queue | — | [architecture/rocketmq-message-queue.svg](architecture/rocketmq-message-queue.svg) |
| seata-starter-modes | [architecture/seata-starter-modes.mmd](architecture/seata-starter-modes.mmd) | [architecture/seata-starter-modes.svg](architecture/seata-starter-modes.svg) |
| security-filter-chain | — | [architecture/security-filter-chain.svg](architecture/security-filter-chain.svg) |
| security-protection-layers | — | [architecture/security-protection-layers.svg](architecture/security-protection-layers.svg) |
| security-protection-layers-v2 | [architecture/security-protection-layers-v2.mmd](architecture/security-protection-layers-v2.mmd) | [architecture/security-protection-layers-v2.svg](architecture/security-protection-layers-v2.svg) |
| security-protection-system | — | [architecture/security-protection-system.svg](architecture/security-protection-system.svg) |
| sliding-window-algorithm | — | [architecture/sliding-window-algorithm.svg](architecture/sliding-window-algorithm.svg) |
| spi-plugin-architecture | — | [architecture/spi-plugin-architecture.svg](architecture/spi-plugin-architecture.svg) |
| spring-cloud-gateway | — | [architecture/spring-cloud-gateway.svg](architecture/spring-cloud-gateway.svg) |
| sso-architecture | — | [architecture/sso-architecture.svg](architecture/sso-architecture.svg) |
| storage-starter-backends | [architecture/storage-starter-backends.mmd](architecture/storage-starter-backends.mmd) | [architecture/storage-starter-backends.svg](architecture/storage-starter-backends.svg) |
| technical-architecture | — | [architecture/technical-architecture.svg](architecture/technical-architecture.svg) |
| technology-stack-overview | — | [architecture/technology-stack-overview.svg](architecture/technology-stack-overview.svg) |
| tenant-isolation-architecture | — | [architecture/tenant-isolation-architecture.svg](architecture/tenant-isolation-architecture.svg) |
| token-bucket-algorithm | — | [architecture/token-bucket-algorithm.svg](architecture/token-bucket-algorithm.svg) |
| token-lifecycle-management | — | [architecture/token-lifecycle-management.svg](architecture/token-lifecycle-management.svg) |
| token-refresh-mechanism | — | [architecture/token-refresh-mechanism.svg](architecture/token-refresh-mechanism.svg) |
| troubleshooting-decision-tree | — | [architecture/troubleshooting-decision-tree.svg](architecture/troubleshooting-decision-tree.svg) |
| unified-auth-architecture | — | [architecture/unified-auth-architecture.svg](architecture/unified-auth-architecture.svg) |
| webflux-blocking-io-isolation | — | [architecture/webflux-blocking-io-isolation.svg](architecture/webflux-blocking-io-isolation.svg) |
| webflux-reactive-architecture | [architecture/webflux-reactive-architecture.mmd](architecture/webflux-reactive-architecture.mmd) | [architecture/webflux-reactive-architecture.svg](architecture/webflux-reactive-architecture.svg) |
| webflux-reactive-call-chain | [architecture/webflux-reactive-call-chain.mmd](architecture/webflux-reactive-call-chain.mmd) | [architecture/webflux-reactive-call-chain.svg](architecture/webflux-reactive-call-chain.svg) |
| webflux-reactive-programming | — | [architecture/webflux-reactive-programming.svg](architecture/webflux-reactive-programming.svg) |
| workflow-engine-lifecycle | — | [architecture/workflow-engine-lifecycle.svg](architecture/workflow-engine-lifecycle.svg) |
| workflow-submit-approve | [architecture/workflow-submit-approve.mmd](architecture/workflow-submit-approve.mmd) | [architecture/workflow-submit-approve.svg](architecture/workflow-submit-approve.svg) |
| zipkin-distributed-tracing | — | [architecture/zipkin-distributed-tracing.svg](architecture/zipkin-distributed-tracing.svg) |

### `deployment/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| current-runtime-topology | [deployment/current-runtime-topology.mmd](deployment/current-runtime-topology.mmd) | [deployment/current-runtime-topology.svg](deployment/current-runtime-topology.svg) |
| deployment-topology | [deployment/deployment-topology.mmd](deployment/deployment-topology.mmd) | [deployment/deployment-topology.svg](deployment/deployment-topology.svg) |
| docker-compose-local-dev | — | [deployment/docker-compose-local-dev.svg](deployment/docker-compose-local-dev.svg) |
| docker-compose-local-dev-v2 | [deployment/docker-compose-local-dev-v2.mmd](deployment/docker-compose-local-dev-v2.mmd) | [deployment/docker-compose-local-dev-v2.svg](deployment/docker-compose-local-dev-v2.svg) |
| kubernetes-production-deployment | — | [deployment/kubernetes-production-deployment.svg](deployment/kubernetes-production-deployment.svg) |

### `flow/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| api-contract | — | [flow/api-contract.svg](flow/api-contract.svg) |
| api-error-response | — | [flow/api-error-response.svg](flow/api-error-response.svg) |
| connector-invoke-webhook | [flow/connector-invoke-webhook.mmd](flow/connector-invoke-webhook.mmd) | [flow/connector-invoke-webhook.svg](flow/connector-invoke-webhook.svg) |
| data-flow-consistency | — | [flow/data-flow-consistency.svg](flow/data-flow-consistency.svg) |
| data-scope-filter | — | [flow/data-scope-filter.svg](flow/data-scope-filter.svg) |
| ddd-development | — | [flow/ddd-development.svg](flow/ddd-development.svg) |
| deployment | — | [flow/deployment.svg](flow/deployment.svg) |
| deployment-checklist | — | [flow/deployment-checklist.svg](flow/deployment-checklist.svg) |
| file-upload | — | [flow/file-upload.svg](flow/file-upload.svg) |
| i18n-message | — | [flow/i18n-message.svg](flow/i18n-message.svg) |
| knowledge-ingestion | [flow/knowledge-ingestion.mmd](flow/knowledge-ingestion.mmd) | [flow/knowledge-ingestion.svg](flow/knowledge-ingestion.svg) |
| license-validation | — | [flow/license-validation.svg](flow/license-validation.svg) |
| login-authentication | — | [flow/login-authentication.svg](flow/login-authentication.svg) |
| message-outbox | [flow/message-outbox.mmd](flow/message-outbox.mmd) | [flow/message-outbox.svg](flow/message-outbox.svg) |
| message-queue-business | — | [flow/message-queue-business.svg](flow/message-queue-business.svg) |
| office-message | [flow/office-message.mmd](flow/office-message.mmd) | [flow/office-message.svg](flow/office-message.svg) |
| openapi-documentation | — | [flow/openapi-documentation.svg](flow/openapi-documentation.svg) |
| permission-check | — | [flow/permission-check.svg](flow/permission-check.svg) |
| sentinel-circuit-breaker | [flow/sentinel-circuit-breaker.mmd](flow/sentinel-circuit-breaker.mmd) | [flow/sentinel-circuit-breaker.svg](flow/sentinel-circuit-breaker.svg) |
| sso-keycloak | [flow/sso-keycloak.mmd](flow/sso-keycloak.mmd) | [flow/sso-keycloak.svg](flow/sso-keycloak.svg) |
| sso-keycloak-v2 | [flow/sso-keycloak-v2.mmd](flow/sso-keycloak-v2.mmd) | [flow/sso-keycloak-v2.svg](flow/sso-keycloak-v2.svg) |
| sso-login | [flow/sso-login.mmd](flow/sso-login.mmd) | [flow/sso-login.svg](flow/sso-login.svg) |
| tenant-data-isolation | — | [flow/tenant-data-isolation.svg](flow/tenant-data-isolation.svg) |
| tenant-isolation | [flow/tenant-isolation.mmd](flow/tenant-isolation.mmd) | [flow/tenant-isolation.svg](flow/tenant-isolation.svg) |
| workflow-approval | [flow/workflow-approval.mmd](flow/workflow-approval.mmd) | [flow/workflow-approval.svg](flow/workflow-approval.svg) |
| workflow-approval-2 | — | [flow/workflow-approval-2.svg](flow/workflow-approval-2.svg) |

### `sequence/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| api-gateway-request-flow | [sequence/api-gateway-request-flow.mmd](sequence/api-gateway-request-flow.mmd) | [sequence/api-gateway-request-flow.svg](sequence/api-gateway-request-flow.svg) |
| audit-log | — | [sequence/audit-log.svg](sequence/audit-log.svg) |
| audit-log-async-batch | [sequence/audit-log-async-batch.mmd](sequence/audit-log-async-batch.mmd) | [sequence/audit-log-async-batch.svg](sequence/audit-log-async-batch.svg) |
| audit-log-async-batch-2 | — | [sequence/audit-log-async-batch-2.svg](sequence/audit-log-async-batch-2.svg) |
| auto-retry-mechanism | [sequence/auto-retry-mechanism.mmd](sequence/auto-retry-mechanism.mmd) | [sequence/auto-retry-mechanism.svg](sequence/auto-retry-mechanism.svg) |
| auto-retry-mechanism-2 | — | [sequence/auto-retry-mechanism-2.svg](sequence/auto-retry-mechanism-2.svg) |
| data-scope-filter | [sequence/data-scope-filter.mmd](sequence/data-scope-filter.mmd) | [sequence/data-scope-filter.svg](sequence/data-scope-filter.svg) |
| file-upload | [sequence/file-upload.mmd](sequence/file-upload.mmd) | [sequence/file-upload.svg](sequence/file-upload.svg) |
| iot-device-telemetry-command | [sequence/iot-device-telemetry-command.mmd](sequence/iot-device-telemetry-command.mmd) | [sequence/iot-device-telemetry-command.svg](sequence/iot-device-telemetry-command.svg) |
| keycloak-oidc | — | [sequence/keycloak-oidc.svg](sequence/keycloak-oidc.svg) |
| knowledge-rag-chat | [sequence/knowledge-rag-chat.mmd](sequence/knowledge-rag-chat.mmd) | [sequence/knowledge-rag-chat.svg](sequence/knowledge-rag-chat.svg) |
| multi-tenant-data-isolation | [sequence/multi-tenant-data-isolation.mmd](sequence/multi-tenant-data-isolation.mmd) | [sequence/multi-tenant-data-isolation.svg](sequence/multi-tenant-data-isolation.svg) |
| oauth2-authorization-code-sequence-part1 | — | [sequence/oauth2-authorization-code-sequence-part1.svg](sequence/oauth2-authorization-code-sequence-part1.svg) |
| oauth2-token-exchange | — | [sequence/oauth2-token-exchange.svg](sequence/oauth2-token-exchange.svg) |
| office-approval-cancel | [sequence/office-approval-cancel.mmd](sequence/office-approval-cancel.mmd) | [sequence/office-approval-cancel.svg](sequence/office-approval-cancel.svg) |
| overview-bulkhead | [sequence/overview-bulkhead.mmd](sequence/overview-bulkhead.mmd) | [sequence/overview-bulkhead.svg](sequence/overview-bulkhead.svg) |
| permission-check | [sequence/permission-check.mmd](sequence/permission-check.mmd) | [sequence/permission-check.svg](sequence/permission-check.svg) |
| rate-limit-hotspot | [sequence/rate-limit-hotspot.mmd](sequence/rate-limit-hotspot.mmd) | [sequence/rate-limit-hotspot.svg](sequence/rate-limit-hotspot.svg) |
| sso-login | — | [sequence/sso-login.svg](sequence/sso-login.svg) |
| unified-todo | [sequence/unified-todo.mmd](sequence/unified-todo.mmd) | [sequence/unified-todo.svg](sequence/unified-todo.svg) |
| user-login | [sequence/user-login.mmd](sequence/user-login.mmd) | [sequence/user-login.svg](sequence/user-login.svg) |
| workflow-approval | [sequence/workflow-approval.mmd](sequence/workflow-approval.mmd) | [sequence/workflow-approval.svg](sequence/workflow-approval.svg) |

### `er/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| auth-center-tables | [er/auth-center-tables.mmd](er/auth-center-tables.mmd) | [er/auth-center-tables.svg](er/auth-center-tables.svg) |
| core-tables | [er/core-tables.mmd](er/core-tables.mmd) | [er/core-tables.svg](er/core-tables.svg) |
| database-er-diagram | — | [er/database-er-diagram.svg](er/database-er-diagram.svg) |
| file-tables | [er/file-tables.mmd](er/file-tables.mmd) | [er/file-tables.svg](er/file-tables.svg) |
| integration-tables | [er/integration-tables.mmd](er/integration-tables.mmd) | [er/integration-tables.svg](er/integration-tables.svg) |
| knowledge-tables | [er/knowledge-tables.mmd](er/knowledge-tables.mmd) | [er/knowledge-tables.svg](er/knowledge-tables.svg) |
| office-tables | [er/office-tables.mmd](er/office-tables.mmd) | [er/office-tables.svg](er/office-tables.svg) |
| workflow-tables | [er/workflow-tables.mmd](er/workflow-tables.mmd) | [er/workflow-tables.svg](er/workflow-tables.svg) |

### `uml/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| auth-center-domain | [uml/auth-center-domain.mmd](uml/auth-center-domain.mmd) | [uml/auth-center-domain.svg](uml/auth-center-domain.svg) |
| common-infrastructure | [uml/common-infrastructure.mmd](uml/common-infrastructure.mmd) | [uml/common-infrastructure.svg](uml/common-infrastructure.svg) |
| core-aggregate | [uml/core-aggregate.mmd](uml/core-aggregate.mmd) | [uml/core-aggregate.svg](uml/core-aggregate.svg) |
| file-domain | [uml/file-domain.mmd](uml/file-domain.mmd) | [uml/file-domain.svg](uml/file-domain.svg) |
| office-domain | [uml/office-domain.mmd](uml/office-domain.mmd) | [uml/office-domain.svg](uml/office-domain.svg) |
| system-domain | [uml/system-domain.mmd](uml/system-domain.mmd) | [uml/system-domain.svg](uml/system-domain.svg) |
| workflow-domain | [uml/workflow-domain.mmd](uml/workflow-domain.mmd) | [uml/workflow-domain.svg](uml/workflow-domain.svg) |

### `state/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| approval-cancel | [state/approval-cancel.mmd](state/approval-cancel.mmd) | [state/approval-cancel.svg](state/approval-cancel.svg) |
| circuit-breaker | — | [state/circuit-breaker.svg](state/circuit-breaker.svg) |
| graceful-shutdown | [state/graceful-shutdown.mmd](state/graceful-shutdown.mmd) | [state/graceful-shutdown.svg](state/graceful-shutdown.svg) |
| resilience4j | [state/resilience4j.mmd](state/resilience4j.mmd) | [state/resilience4j.svg](state/resilience4j.svg) |
| workflow-engine | [state/workflow-engine.mmd](state/workflow-engine.mmd) | [state/workflow-engine.svg](state/workflow-engine.svg) |

### `module/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| application-structure | [module/application-structure.mmd](module/application-structure.mmd) | [module/application-structure.svg](module/application-structure.svg) |
| auth-center-structure | [module/auth-center-structure.mmd](module/auth-center-structure.mmd) | [module/auth-center-structure.svg](module/auth-center-structure.svg) |
| common-structure | [module/common-structure.mmd](module/common-structure.mmd) | [module/common-structure.svg](module/common-structure.svg) |
| dependency-graph | [module/dependency-graph.mmd](module/dependency-graph.mmd) | [module/dependency-graph.svg](module/dependency-graph.svg) |
| domain-structure | [module/domain-structure.mmd](module/domain-structure.mmd) | [module/domain-structure.svg](module/domain-structure.svg) |
| example-structure | [module/example-structure.mmd](module/example-structure.mmd) | [module/example-structure.svg](module/example-structure.svg) |
| file-structure | [module/file-structure.mmd](module/file-structure.mmd) | [module/file-structure.svg](module/file-structure.svg) |
| generator-structure | [module/generator-structure.mmd](module/generator-structure.mmd) | [module/generator-structure.svg](module/generator-structure.svg) |
| infrastructure-structure | [module/infrastructure-structure.mmd](module/infrastructure-structure.mmd) | [module/infrastructure-structure.svg](module/infrastructure-structure.svg) |
| interfaces-structure | [module/interfaces-structure.mmd](module/interfaces-structure.mmd) | [module/interfaces-structure.svg](module/interfaces-structure.svg) |
| job-starter-service | [module/job-starter-service.mmd](module/job-starter-service.mmd) | [module/job-starter-service.svg](module/job-starter-service.svg) |
| license-structure | [module/license-structure.mmd](module/license-structure.mmd) | [module/license-structure.svg](module/license-structure.svg) |
| maven-module-groups | [module/maven-module-groups.mmd](module/maven-module-groups.mmd) | [module/maven-module-groups.svg](module/maven-module-groups.svg) |
| system-structure | [module/system-structure.mmd](module/system-structure.mmd) | [module/system-structure.svg](module/system-structure.svg) |
| workflow-structure | [module/workflow-structure.mmd](module/workflow-structure.mmd) | [module/workflow-structure.svg](module/workflow-structure.svg) |

### `attachments/`

| 图表 | 源 (.mmd) | 导出 (.svg) |
| --- | --- | --- |
| 2026-11-29-backend-microservice-cloud-native-01 | [attachments/plans/2026-11-29-backend-microservice-cloud-native-01.mmd](attachments/plans/2026-11-29-backend-microservice-cloud-native-01.mmd) | [attachments/plans/2026-11-29-backend-microservice-cloud-native-01.svg](attachments/plans/2026-11-29-backend-microservice-cloud-native-01.svg) |
| 2026-11-29-backend-microservice-cloud-native-01 | [attachments/specs/2026-11-29-backend-microservice-cloud-native-01.mmd](attachments/specs/2026-11-29-backend-microservice-cloud-native-01.mmd) | [attachments/specs/2026-11-29-backend-microservice-cloud-native-01.svg](attachments/specs/2026-11-29-backend-microservice-cloud-native-01.svg) |
| 2026-11-29-backend-microservice-cloud-native-02 | [attachments/specs/2026-11-29-backend-microservice-cloud-native-02.mmd](attachments/specs/2026-11-29-backend-microservice-cloud-native-02.mmd) | [attachments/specs/2026-11-29-backend-microservice-cloud-native-02.svg](attachments/specs/2026-11-29-backend-microservice-cloud-native-02.svg) |
| 2026-11-29-backend-microservice-cloud-native-03 | [attachments/specs/2026-11-29-backend-microservice-cloud-native-03.mmd](attachments/specs/2026-11-29-backend-microservice-cloud-native-03.mmd) | [attachments/specs/2026-11-29-backend-microservice-cloud-native-03.svg](attachments/specs/2026-11-29-backend-microservice-cloud-native-03.svg) |

## 模板与图标源

- 模板：`_templates/`（4 张 SVG）
- 图标源：`_icon_sources/`（83 张 SVG，Kubernetes-Architecture-Icons 等第三方素材，仅作图取材）
