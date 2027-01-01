# 📚 Apex Scaffold 文档中心

- [2027-01-01 全仓代码注释规范审计与修复记录（BE-125）](./records/2027-01-01-code-comment-audit.md) — 全仓代码注释审计、只读扫描脚本与回归测试、主代码/测试/Shell 修复与验证证据；SQL 迁移只读未改。
- [2026-12-30 双仓中台化零风险重构执行记录（BE-124 / FE-045）](./records/2026-12-30-two-repo-middle-platform-refactor.md) — W0–W4/W6 改动清单、验证证据、R5 复验与 R0 集成（全仓 clean verify 45/45 通过）。
- [2026-12-30 跨域内部契约矩阵（BE-124 W1）](./specs/2026-12-30-cross-domain-contract-matrix.md) — 25 条 `/internal/v1/**` 路径与共享 DTO 字段基线，测试机器守护。
- [2026-12-30 双仓中台化零风险重构方案（BE-124 / FE-045）](./specs/2026-12-30-two-repo-middle-platform-refactor.md) — 逻辑中台化、零运行契约破坏、W0–W6 分波实施与独立回滚；[执行计划](./plans/2026-12-30-two-repo-middle-platform-refactor-plan.md)。
- [2026-12-26 双仓「AI 项目目录规范 v2」统一重构（BE-122 / FE-043）](./records/2026-12-26-ai-project-layout-reorg.md) — docs 一级目录收敛为 18 个、图表按类型分子目录并重命名（SVG 271/MMD 92 计数不变）、scripts 归并为 13 组、全仓与跨仓链接改写、门禁与治理条款同步；含映射清单与验证证据。
- [2026-12-26 低代码平台评审整改记录（C 边界 + C5/C6 + D + E）](./records/2026-12-26-lowcode-remediation-batch-cde.md) — BE-121：页面批量删除/字段拖拽/数据源服务端代理、结构化表达式与 i18n/响应式、可视化流程设计器、数据模型元数据（V101）与 `apex-generator --from-lowcode` 代码生成闭环、应用模板资产库、低代码指标与安全/性能基线、真实 E2E 扩展。
- [2026-12-25 低代码平台评审整改记录（批次 C-MVP 与真实 E2E）](./records/2026-12-25-lowcode-remediation-batch-c.md) — BE-120：动作/事件编排、数据源注册与字典/远程选项、物料注册中心、节点表单与运行期只读权限（V99/V100 双库）、设计器增强、页面关联表单字段与真实全链路集成测试；含验证证据、未验证项与回滚方式。
- [2026-12-25 低代码平台评审整改记录（批次 A + B）](./records/2026-12-25-lowcode-remediation-batch-ab.md) — 业主确认后实施批次 A（逻辑删除/数据源白名单/语义校验/引用与权限校验/设计器物料/工作流 formCode）与批次 B（发布快照与回滚/权限自动登记/ETag 缓存/导出导入克隆模板）；收口补齐 B3 页面菜单整合（V97）、导入导出管理页（V98）、工作流 FormRuntime 表单办理与发起、A2 运行配置，含迁移 V95–V98、契约与验证证据、未验证项与回滚方式。
- [2026-12-25 低代码平台标准符合性评审报告](./reviews/2026-12-25-lowcode-platform-review.md) — 按低代码平台能力模型对前后端两仓静态评审：17 项不符合项（P1 6 / P2 7 / P3 4）+ 12 项能力欠缺，含证据、评级与路线建议。
- [2026-12-25 低代码平台评审整改方案](./plans/2026-12-25-lowcode-platform-remediation-plan.md) — 批次 A–E 详细整改方案（缺陷与安全、生命周期治理、运行期/流程/扩展、数据建模与生成闭环、持续质量），批次 A+B、C-MVP 与 C 边界/C5/C6/D/E 均已实施。
- [2026-12-24 中台 / DDD / 微服务架构评审报告](./reviews/2026-12-24-architecture-review.md) — 对前后端、文档、脚本、配置的全量静态评审：1 项 P0、4 项 P1、9 项 P2、3 项 P3，含证据、整改方向与验证要求。
- [2026-12-24 架构评审整改实施计划](./plans/2026-12-24-architecture-remediation-plan.md) — 用户确认后的分批执行清单与当前进展。
- [2026-12-24 架构评审整改记录](./records/2026-12-24-architecture-remediation.md) — BE-118 / FE-040 已实施改动、验证结果、未验证项与回滚方式。
- [2026-12-24 架构评审重构变更摘要](./records/2026-12-24-refactor-change-summary.md) — 本次重构（BE-118 / FE-040 + 五项遗留任务）的变更清单、契约变化、验证证据、未验证项与回滚方式。
- [ADR：跨域聚合边界与数据库运行时口径](./specs/2026-12-24-aggregation-boundary-and-runtime-db.md) — 明确 aggregation-service/system 聚合归属，以及生产 MySQL 与 PostgreSQL 迁移兼容资产口径。

- [2026-12-19 BE-115 多租户、DDD 与交付整改记录](./records/2026-12-19-be115-platform-remediation.md) — 多租户默认值与构造器注入、低代码分页租户下推、字段级 @Value 红线与 DDD 七业务库守卫、lowcode dataSource 白名单、交付文档与全量验证报告。
- [2026-12-19 多租户、DDD、低代码与交付规范评估及整改评审](./reviews/2026-12-19-platform-tenant-ddd-lowcode-delivery-review.md) — 四维现状评估、整改落地证据与未验证项；独立 R5 首轮 REQUEST_CHANGES（2 项必须修）→ 整改 → 新的独立实例复验 APPROVE_WITH_NITS（必须修 0，建议修已处置）。
- [2026-12-19 全量验证报告](./06-testing/2026-12-19-full-verify-report.md) — 当前基线 `mvnd -T1 -B clean verify` 45/45 BUILD SUCCESS、6989 用例 0 失败 / 34 跳过（含 `-T2/-T4` 下 daemon 崩溃与计时 flake 的处置记录）。
- [2026-12-18 低代码平台运行期元数据与表单/页面设计器后端交付](./records/2026-12-18-lowcode-platform-delivery.md) — BE-114：system 四层低代码 Schema 元数据（17 端点）、V93/V94 与 workflow V7 配对迁移、workflow 可空 `form_code` 关联；含规格、R5 首轮复核与整改、复验 `APPROVE_WITH_NITS` 与验证证据（BE-114 已关闭）。
- [2026-12-18 低代码平台运行期元数据规格](./specs/2026-12-18-lowcode-platform-runtime-metadata.md) — BE-114 事前方案：背景/目标/影响面/兼容性/回滚/验收。
- [2026-12-18 低代码平台运行期元数据 R5 复核记录](./reviews/2026-12-18-lowcode-platform-r5-review.md) — 执行体自检材料 + 独立 R5 首轮 **REQUEST_CHANGES**（3 项必须修 + 5 项建议修，均已整改）→ 新的独立上下文复验 **APPROVE_WITH_NITS**（必须修 0 项，NIT 已处理/记录）。
- [2026-12-18 低代码平台能力补齐与 DDD 中台收口实施计划](./plans/2026-12-18-lowcode-platform-gap-closure.md) — BE-114 / FE-038：现状评估、后端运行期元数据 + 前端设计器与渲染器方案、执行顺序与验证清单。
- [2026-12-16 全栈编排（Podman Compose）实跑验证与启动缺陷修复](./records/2026-12-16-fullstack-compose-verification.md) — 17 容器全栈（16 个带 healthcheck 容器 healthy + alloy Up）健康与端到端 HTTP 取证；修复 13 项启动/配置缺陷（含授权配置接入）（system apex 缩进、integration 数据源、job 探针、网关 TimeLimiter、JWKS 重试、aggregation jwks、backfill 脚本、License 默认路径）。
- [BE-078 日期时间改造记录](records/2026-12-01-be078-datetime-migration.md) — 变更、验证与发布边界。
- [ADR-002 方案乙：五域协议层迁入业务库（2026-12-15）](./records/2026-12-15-adr002-interface-placement-migration.md) — auth/workflow/file/office/knowledge 共 178 个 interfaces 迁入业务库，切点/常量/测试修复与全量验证。
- [W2：apex-generator 模板重写（2026-12-16）](./records/2026-12-16-w2-generator-rewrite.md) — 正式 Router/双库迁移文件直出、前端 schema 模板、默认 dry-run；含 §3.5 interfaces-enabled 死开关真实化与 §3.6 独立进程实测。
- [2026-12-16 独立 R5 复核：中台/DDD 模板化重构](./reviews/2026-12-16-middle-platform-r5-review.md) — 独立上下文只读复核首轮 REQUEST_CHANGES → 整改 → 复验 APPROVE_WITH_NITS（无必须修项）。

欢迎来到 Apex Scaffold 文档中心！这里汇集了系统架构、开发指南、API 接口、运维部署等全方位的技术文档。

---

## 本次联调

- [BE-078 日期时间接口与 MySQL 列迁移](./specs/2026-12-01-be078-datetime-migration.md) — 数据库时区和 HTTP 兼容方案。

- [2026-11-17 后端联调修复方案](./specs/2026-11-17-integration-contract-repair.md) — BE-036，权限快照兼容、菜单范围、审批租户上下文及回归边界。
- [2026-11-18 前后端全量联调方案](./specs/2026-11-18-fullstack-integration.md) — FE-029 / BE-043，Podman Compose 联调环境、全量 API 对照与缺陷闭环。
- [2026-11-19 Podman-only 联调入口记录](./records/2026-11-19-podman-only-integration.md) — BE-043，Compose 配置与本轮前端镜像/模拟反代验证边界。
- [2026-11-23 任务责任接管记录](./records/2026-11-23-task-ownership-handoff.md) — BE-043/BE-049 责任与租约接管；旧任务保持开放。
- [2026-11-23 中台韧性、DDD 与发布能力优化规格](./specs/2026-11-23-platform-resilience-ddd-release.md) — BE-063 分波次目标与兼容性边界。
- [2026-11-23 中台韧性优化计划](./plans/2026-11-23-platform-resilience-ddd-release.md) — BE-063 Wave A/B/C/D1 已获独立 R5；D1 本地模拟发布门禁完成，真实集群演练待后续。
- [2026-11-23 BE-063 Wave A 静态基线](./reviews/2026-11-23-be063-wave-a-baseline.md) — 模块边界与韧性设施盘点、发布阻断项和运行验证缺口。
- [2026-11-23 BE-063 Wave A 交接](./records/2026-11-23-be063-wave-a-handoff.md) — 执行范围、门禁证据和回滚边界。
- [2026-11-23 BE-063 Wave B1 缓存 TTL 交接](./records/2026-11-23-be063-wave-b1-cache-ttl.md) — L1 TTL 生命周期改进、模块测试和待复核状态。
- [2026-11-23 BE-063 Wave B2 网关韧性规格](./specs/2026-11-23-be063-gateway-prod-resilience.md) — 仅补齐生产 profile 既有 auth/workflow 熔断接线，不改路由和阈值。
- [2026-11-23 BE-063 Wave B2 网关熔断交接](./records/2026-11-23-be063-wave-b2-gateway-circuit-breaker.md) — 生产 profile 静态接线修正与三档配置回归。
- [2026-11-23 BE-063 Wave B 定向测试索引](./06-testing/README.md) — B1 缓存与 B2 网关模块验证结果及边界。
- [2026-11-23 BE-063 Wave C1 网关断路器测试交接](./records/2026-11-23-be063-wave-c1-gateway-circuit-breaker-test.md) — 每条目标 auth/workflow 路由只允许一个断路器 filter，定向测试与独立复核通过。
- [2026-11-23 BE-063 Kubernetes 灰度隔离规格](./specs/2026-11-23-be063-kubernetes-release-isolation.md) — D1 规格已通过 R5；实现增加旧拓扑 fail-closed、EndpointSlice/Pod 身份校验与 0% 预览入口，真实集群迁移仍待演练。
- [2026-11-23 BE-063 Wave D1 Kubernetes 灰度隔离交接](./records/2026-11-23-be063-wave-d1-kubernetes-release-isolation.md) — 稳定/金丝雀端点隔离、部署 CLI 门禁和集群验证边界。
- [2026-11-24 BE-063 网关蓝绿切换规格](./specs/2026-11-24-be063-gateway-blue-green.md) — D2 规格已通过独立复核；实现和真实集群切流/回切演练未完成，不代表已部署。
- [2026-11-23 BE-063 Wave E 全仓门禁与报告](./records/2026-11-23-be063-wave-e-full-verify.md) — 历史阻断、11-24 隔离分段验收结果及新 XML 测试汇总。
- [2026-11-23 BE-064 构建门禁修复规格](./specs/2026-11-23-be064-build-gate-repair.md) — 保持质量门禁启用并修复 PMD/Java 21 字节码及超时测试稳定性。
- [2026-11-23 BE-064 构建门禁修复记录](./records/2026-11-23-be064-build-gate-repair.md) — BE-063 Wave E 阻断项的独立修复任务记录。
- [2026-11-23 BE-065 PMD 修复规格与记录](./specs/2026-11-23-be065-pmd-rule-repair.md) — 逐模块修复 PMD 规则违规，保持现有门禁强度。
- [2026-11-29 后端真微服务化与云原生容器化规格](./specs/2026-11-29-backend-microservice-cloud-native.md) — BE-073，**待业主确认**（取代同日早先域内收敛版）；OAuth2 双实现/双表裁决、孤儿 DDL 收敛、多运行时（podman/docker/compose/K8s）、K8s 安全基线与 Helm 参数化、云原生过渡。
- [2026-11-29 后端真微服务化分阶段计划](./plans/2026-11-29-backend-microservice-cloud-native.md) — S0 裁决（只读）→ S1 数据所有权 → S2 多运行时 → S3 端口/配置 → S4 K8s 基线 → S5 参数化 → S6 云原生过渡；含 6 项前置确认与逐阶段回滚。
- [2026-12-02 微服务中台成熟度评审与分阶段优化方案](./specs/2026-12-02-microservice-platform-maturity-review.md) — BE-079 **已获业主 2026-12-02 授权执行**；P0 SLO 告警接线 / P1 契约门禁前置（路径 B）/ P2 版本映射与构建级演练 / P3 生命周期流程，执行记录见 `docs/records/2026-12-02-be079-platform-operations-execution.md`。
- [2026-12-05 项目交付合规评审](./reviews/2026-12-05-delivery-compliance-review.md) — BE-087，基线 `4469936e` 上交付文档、脚本、配置的 43 项不符合与缺失及门禁实跑证据。
- [2026-12-05 项目交付合规整改计划](./plans/2026-12-05-delivery-compliance-plan.md) — BE-087 分批整改步骤、验证命令与回滚方式。
- [2026-12-05 项目交付合规评审与整改记录](./records/2026-12-05-be087-delivery-compliance.md) — BE-087 整改内容、独立复核发现与清零、门禁与全量验证证据、未验证项。
- [2026-12-08 BE-088 网关访问日志库数据所有权收口方案](./specs/2026-12-08-be088-gateway-access-log-ownership.md) — 业主采纳方案 A；保留 system V60/V87 不删、网关新增自有迁移链 V1，两侧幂等并存；含 §4.1 落地裁决与门禁白名单登记理由。
- [2026-12-08 BE-095 超时扫描租户枚举索引评估](./specs/2026-12-08-be095-timeout-scan-index-evaluation.md) — 真实双库 + 20 万行双轮分布 EXPLAIN 取证；`iot_command` 加 `(tenant_id, status)`，`wf_task` 判定不加。
- [2026-12-08 BE-096 OpenAPI 类型映射泛型推断加固](./records/2026-12-08-be096-openapi-map-inference.md) — 镜像构建偶发编译失败的根因与 95 处显式类型参数修复。
- [2026-12-09 待复核任务第三方复核取证](./reviews/2026-12-09-pending-review-third-party-verification.md) — 17 张待复核卡分层处置；BE-041 实测 8 条 doclint 回归（已修）、BE-060 门禁容忍阈值收紧（负向测试验证）。
- [2026-12-09 剩余 9 张待复核卡静态产物核对](./reviews/2026-12-09-remaining-9-static-artifact-check.md) — 产物全存在、测试全绿，但运行期验收未复验，故不虚关。
- [2026-12-09 非环境原因未完成项排查](./reviews/2026-12-09-non-environment-outstanding-items.md) — 5 项已修（含两个门禁扩展 212→270 与 60→85），255 文件标题重复登记 BE-097。
- [2026-12-11 BE-074 basic 构件装配规格](./specs/2026-12-11-be074-basic-sentinel-archive.md) — 修正基本档打包缺类，保持 standard/enterprise 和异常响应。
- [2026-12-12 BE-102/BE-103 办公预约与认证修复记录](./records/2026-12-12-be102-be103-office-identity-booking.md) — 修复预约和同类接口，分清真实 Mapper 与外部联调边界。
- [2026-12-12 BE-104 办公遗留租户表规格](./specs/2026-12-12-be104-office-legacy-numeric-tenant-tables.md) / [执行记录](./records/2026-12-12-be104-office-legacy-tenant-code.md) — 四张遗留数字租户表改按 `tenant_code` 精确隔离，V12 配对迁移，历史行不自动回填。
- [2026-12-12 BE-105 审批操作人身份规格](./specs/2026-12-12-be105-office-approval-operator-identity.md) / [执行记录](./records/2026-12-12-be105-office-approval-operator-identity.md) — 五个自助入口绑定登录用户，声明他人拒绝，已办统一 401。
- [2026-12-12 BE-059 撤销流复合游标规格](./specs/2026-12-12-be059-revocation-feed-cursor.md) / [四卡解冻记录](./records/2026-12-12-be052-054-057-059-unfreeze.md) — BE-052/054/057/059 解冻续作；撤销流改为 `(revoked_at, id)` 续批。
- [2026-12-12 BE-052/BE-054 解冻规格](./specs/2026-12-12-be052-be054-unfreeze.md) — 未读列表改数据库侧过滤分页（新增仓储端口）、重复 RSA 验签消除。
- [2026-12-12 BE-108~BE-111 复核遗留项修复记录](./records/2026-12-12-be108-111-review-followups.md) — 平台消息写入链（`app_id`/`version`）、审批与日历的业务归属校验、死代码清理。
- [2026-12-13 十卡关闭前独立复核与整改](./records/2026-12-13-close-review-ten-cards.md) — 补齐 R5 缺口；修复幂等键跨流程越权重放；`REQUEST_CHANGES` 已整改。
- [2026-12-12 办公认证与会议室预约修复计划](./plans/2026-12-12-be102-be103-office-booking-identity.md) — BE-102/BE-103 取可信主体、完成真实预约入库，不改接口与迁移。
- [2026-12-11 五卡工作区修复计划](./plans/2026-12-11-five-card-workspace-repair.md)；[BE-099 日历租户规格](./specs/2026-12-11-be099-calendar-tenant-range.md)。
- [2026-12-11 BE-098 未完成项验收复核](./records/2026-12-11-be098-acceptance-review.md) — 区分本地可验、历史证据与外部前置；含 BE-040 持久化补测和 12-11 门禁统计勘误。
- [2026-12-10 BE-064/074/076 复跑取证](./records/2026-12-10-be064-be074-be076-rerun-evidence.md) — 12-10 执行者定向取证：basic 启动与 Seata/Keycloak/metrics-server 的组件级观测，不代表独立终审或生产放行。
- [2026-12-10 BE-064/074/076 复跑计划](./plans/2026-12-10-be064-be074-be076-rerun-plan.md) — 三卡阻塞性质判定与复跑步骤（从 `.zcode/plans` 迁入，原位置留短指针）。
- [2026-12-09 改写已部署迁移文件的事故与处置](./records/2026-12-09-incident-modified-applied-migration.md) — BE-095 V4 被改写致 Flyway checksum 漂移，已回退；治理规范新增「已发布迁移视为只读」。

## 📖 文档导航

### [00. 快速开始](./00-getting-started/README.md)

快速入门指南和示例代码，帮助您在 5 分钟内启动项目。

- [快速开始指南](./00-getting-started/quickstart.md) - 5 分钟快速启动
- [示例指南](./00-getting-started/example-guide.md) - 示例代码说明
- [示例总结](./00-getting-started/examples-summary.md) - 示例模块汇总
- [入门架构指南](./00-getting-started/onboarding-guide.md) - 架构快速上手

### [01. 使用指南](./01-guides/README.md)

功能使用指南、最佳实践和问题排查。

- [最佳实践](./01-guides/best-practices.md) - 开发最佳实践
- [开发手册](./01-guides/developer-handbook.md) - 完整开发指南
- [故障排查](./01-guides/troubleshooting.md) - 常见问题解决
- [工作流指南](./01-guides/workflow-guide.md) - 工作流引擎使用
- [数据权限](./01-guides/data-scope-usage.md) - 数据权限过滤
- [SSO 集成](./01-guides/sso-implementation-guide.md) - 单点登录
- [消息中间件](./01-guides/messaging/README.md) - RocketMQ 使用与优化
- [安全加固](./01-guides/security-features-configuration.md) - 安全特性配置与修复指南
- [文档搜索](./01-guides/doc-search-guide.md) - 全文搜索

### [02. 架构设计](./02-architecture/README.md)

系统架构、技术选型和设计决策。

- [架构总览](./02-architecture/architecture-overview.md) - 系统架构概览
- [架构演进](./02-architecture/architecture-evolution.md) - 架构演进历程
- [逻辑架构](./02-architecture/architecture-index.md) - DDD 四层架构
- [物理架构](02-architecture/legacy/02-physical-architecture-detail.md) - 部署架构
- [技术架构](./02-architecture/architecture-overview.md) - 技术栈全景
- [数据库设计](02-architecture/legacy/database-design.md) - 数据模型设计
- [能力目录](./02-architecture/capability-catalog.md) - 八项中台能力、治理字段、计量维度与开放 scope
- [多级缓存](./05-operations/advanced-features.md) - 缓存架构

### [03. API 文档](./03-api/README.md)

API 接口文档、规范和版本管理。

- [路由映射](./03-api/api-routes.md) - 前后端路由对应
- [API 路由清单](./03-api/API_ROUTES.md) - 全部路由登记（主应用 + 认证中心）
- [API 版本管理](./03-api/api-version-management.md) - 版本控制策略
- [SpringDoc 注解](./03-api/springdoc-annotation-templates.md) - API 文档注解
- [数据管理 API](./03-api/README.md) - 数据管理接口

**在线文档**: 启动项目后访问
- Swagger UI（system-service、auth-service 均装配 springdoc）: http://localhost:8082/swagger-ui.html
- Knife4j UI（system-service）: http://localhost:8082/doc.html

### [04. 开发文档](./04-development/README.md)

代码生成、开发规范和工具使用。

- [代码生成](./04-development/codegen.md) - DDD 代码生成器
- [统一开发规范](./04-development/development-standards.md) - 后端开发规范、注释与 JavaDoc、Lombok、构建规范
- [JMH 基准测试](./04-development/jmh-benchmark-guide.md) - 性能测试
- [SVG 维护](./04-development/svg-maintenance-guide.md) - 图表维护
- [Mermaid 查看器](./04-development/mermaid-viewer-guide.md) - 本地图表查看工具
- [文档搜索工具](./04-development/doc-search.html) - 本地文档全文搜索页
- 前端开发文档：已迁移至独立前端仓库 `apex-admin-web` 的 `frontend-docs/` 目录

### [05. 运维部署](./05-operations/README.md)

生产部署、配置管理和监控告警。

- [部署指南](./05-operations/deployment.md) - Podman/K8s 部署
- [配置管理](./05-operations/configuration.md) - 配置项说明
- [安全防护](./05-operations/security-protections.md) - 安全体系
- [高级特性](./05-operations/advanced-features.md) - 高级功能
- [性能监控指南](./05-operations/performance-monitoring-guide.md) - 监控指标与实践
- [Reactor Netty 指标验证](./05-operations/reactor-netty-metrics-guide.md) - 响应式指标开启与验证

### [06. 测试文档](./06-testing/README.md)

测试策略、测试报告和质量保证。

- [集成测试指南](./06-testing/integration-test-guide.md) - 集成测试
- [API 测试报告](./06-testing/api-test-report.md) - 接口测试
- [API 测试计划](./06-testing/api-test-plan.md) - 测试计划
- [中台整改测试报告](./06-testing/middle-platform/20261110-completion/report.md) - G1–G8 代码/契约关闭与真实验证边界

### [07. 商业化文档](./07-commercial/README.md)

商业版本、授权管理和销售资料。

- [授权管理](./07-commercial/license-management.md) - 授权系统
- [商业版本](./07-commercial/COMMERCIAL_VERSIONS.md) - 版本对比
- [销售资料](./07-commercial/sales/) - 销售支持文档

### [08. 项目管理](./08-project-management/README.md)

项目管理、实施计划和需求管理。

- [P0 系统管理](./08-project-management/p0-system-management.md) - 核心系统
- [交付文档集](./08-project-management/delivery/README.md) - 交付范围、交付物、需求追踪、质量、风险、变更、验收与交接
- [脚手架审查](./08-project-management/scaffold-review-guide.md) - 代码审查（2026-08 历史快照，现状以代码为准）
- [功能需求](./08-project-management/function-enhancement-requirements.md) - 需求管理
- [实施计划](./08-project-management/plans/) - 各类实施计划
- [微服务化迁移方案](./08-project-management/plans/microservice-migration-plan.md) - 单体到五服务架构迁移
- [文档与脚本目录结构规范](./08-project-management/DOCS_STRUCTURE_STANDARD.md) - docs/ 与 scripts/ 组织规范（2026-09 历史快照，已被 AGENTS.md §0.2 取代）
- [设计模式 / Starter / SPI 优化方案](./08-project-management/plans/design-pattern-starter-spi-optimization-plan.md) - 评审结论与待实施调整方案
- [中台架构评审报告](./08-project-management/reports/middle-platform-architecture-review.md) - 八维度评审与整改关闭说明
- [中台架构整改方案](./08-project-management/plans/middle-platform-remediation-plan.md) - G1–G8 整改方案与实施结果
- [工作区治理](./08-project-management/workspace-governance/README.md) - 工作区管理规范与本地治理交付物

---

## 🗂 目录总览（全部一级目录，2026-11-16 增补）

本表是 `docs/` 的**唯一目录索引**：新增文档前先查本表确定去向，新增目录必须同步登记本表与 `scripts/governance/check-doc-layout.sh` 白名单。

| 目录 | 内容 | 性质 | 收新内容 | 入口 |
| --- | --- | --- | --- | --- |
| `00-getting-started/` | 快速开始、示例 | 编号体系（历史主线，继续有效） | 是（入门类） | [README](./00-getting-started/README.md) |
| `01-guides/` | 使用指南、最佳实践、排障 | 编号体系 | 是（指南类） | [README](./01-guides/README.md) |
| `02-architecture/` | 架构总览、演进、能力目录 | 编号体系（**架构类的权威落点**） | 是 | [README](./02-architecture/README.md) |
| `03-api/` | 接口文档（按业务域） | 编号体系（**接口类的权威落点**） | 是 | [README](./03-api/README.md) |
| `04-development/` | 开发规范、构建、编码约定 | 编号体系 | 是 | [README](./04-development/README.md) |
| `05-operations/` | 部署、运维、分支保护等操作手册 | 编号体系 | 是 | [README](./05-operations/README.md) |
| `06-testing/` | 测试策略、用例、测试报告 | 编号体系（**测试报告权威落点**） | 是 | [README](./06-testing/README.md) |
| `07-commercial/` | 商业化、许可、授权 | 编号体系 | 是 | [README](./07-commercial/README.md) |
| `08-project-management/` | 周期报告、里程碑、项目台账 | 编号体系（**周期报告权威落点**） | 是 | [README](./08-project-management/README.md) |
| `tasks/` | 任务大盘（唯一的任务登记处） | 规范六目录 | 是（强制） | [README](./tasks/README.md) |
| `specs/` | 规范正文、角色卡 | 规范六目录 | 是 | [README](./specs/README.md) |
| `plans/` | 方案/计划（含已确认整改方案） | 规范六目录 | 是 | [README](./plans/README.md) |
| `records/` | 执行记录、验收证据、复盘 | 规范六目录 | 是 | [README](./records/README.md) |
| `reviews/` | 评审、审计、评估报告 | 规范六目录 | 是 | [README](./reviews/README.md) |
| `notes/` | 调研备忘、临时纪要（可升格为正式文档） | 规范六目录 | 是 | [README](./notes/README.md) |
| `reference/` | 受控参考：AI 记忆与知识库 | 受控参考 | 仅 `ai-knowledge/` | [ai-knowledge](./reference/ai-knowledge/README.md) |
| `diagrams/` | 图表资产：按类型分子目录（`architecture/`、`deployment/`、`flow/`、`sequence/`、`er/`、`uml/`、`state/`、`module/`、`attachments/`），`.mmd` 源 + 同名 `.svg` 成对 | 资产目录 | 是（必须成对） | [README](./diagrams/README.md) |
| `archive/` | 归档总仓：`legacy/`（原 `_archive/`）、`ai-sessions/`（原 `archived/ai-sessions/`） | 归档（只读） | 否（新内容进对应现行目录） | [README](./archive/README.md) |

> 2026-12-26 目录规范 v2：原专题历史目录 `architecture/`、`api/`、`cache/`、`reports/`、`fix-reports/`、`migration/`、`archived/`、`_archive/` 已分别归并至 `02-architecture/legacy/`、`03-api/legacy/`、`02-architecture/cache/`、`08-project-management/reports/legacy/`、`records/fix-reports/`、`records/migration/`、`archive/ai-sessions/`、`archive/legacy/`；旧路径引用已改写。

**三条归置规则**

1. **新产出只进上位「收新内容 = 是」的目录**；历史/归档目录只读、不追加（避免同一主题两份口径）。
2. **同一主题只允许一个权威落点**：架构 → `02-architecture/`；接口 → `03-api/`；测试报告 → `06-testing/`；周期报告 → `08-project-management/periodic-reports/`；评审 → `reviews/`；归档 → `archive/`。
3. **归档只保留历史语义**（规范 §3.6）：`archive/` 内文档正文口径不重写，但其路径与链接随目录结构同步维护、必须可达。

## 🎨 架构图表

完整的架构图表位于 [diagrams](./diagrams/README.md) 目录，按类型分子目录组织（`.mmd` 源与同名 `.svg` 成对）：

- **architecture/** — 系统/逻辑/物理/技术架构、依赖、分层、多租户
- **deployment/** — 部署拓扑、运行拓扑、容器/Compose
- **flow/** — 业务流程、数据流、交互流（登录认证、权限校验、工作流审批、文件上传）
- **sequence/** — 时序图
- **er/** — ER 图与表结构
- **uml/** — UML 类图与领域模型
- **state/** — 状态机
- **module/** — 模块/包结构
- **attachments/** — 文档附属图（`plans/`、`specs/`、`reviews/`）
- `_templates/`、`_icon_sources/` — 模板与图标源（不参与重命名）

详见 [diagrams/README.md](./diagrams/README.md)

---

## 🚀 快速链接

### 新手入门

1. [快速开始](./00-getting-started/quickstart.md) - 5 分钟启动项目
2. [架构总览](./02-architecture/architecture-overview.md) - 了解系统架构
3. [示例代码](./00-getting-started/example-guide.md) - 学习示例代码
4. [最佳实践](./01-guides/best-practices.md) - 开发规范

### 开发者

1. [开发手册](./01-guides/developer-handbook.md) - 完整开发指南
2. [代码生成器](./04-development/codegen.md) - 快速生成代码
3. [API 文档](./03-api/README.md) - 接口文档
4. [测试指南](./06-testing/integration-test-guide.md) - 测试实践

### 运维人员

1. [部署指南](./05-operations/deployment.md) - 生产部署
2. [配置管理](./05-operations/configuration.md) - 配置说明
3. [故障排查](./01-guides/troubleshooting.md) - 问题诊断
4. [监控告警](./diagrams/README.md) - 监控体系

---

## 📝 文档规范

本文档库遵循以下规范：

- **Markdown 格式**: 所有文档使用 Markdown 编写
- **图表标准**: 使用 SVG 格式，支持云原生图标
- **链接规范**: 使用相对路径，便于文档迁移
- **版本控制**: 文档随代码一起版本管理
- **持续更新**: 代码变更时同步更新文档

---

## 🔍 搜索文档

使用以下方式快速查找文档：

1. **GitHub 搜索**: 在仓库中搜索关键词
2. **IDE 搜索**: 使用 IDE 的文件搜索功能
3. **文档导航**: 使用本页面的导航链接
4. **目录索引**: 查看各子目录的 README.md

---

## 🤝 贡献文档

欢迎贡献文档改进！

1. Fork 本仓库
2. 创建文档分支
3. 编写或修改文档
4. 提交 Pull Request

文档贡献指南请参考项目根目录的 CONTRIBUTING.md

---

## 📮 反馈与支持

- **问题反馈**: [GitHub Issues](https://github.com/apex-cloud-service/apex-scaffold/issues)
- **功能建议**: [GitHub Discussions](https://github.com/apex-cloud-service/apex-scaffold/discussions)
- **安全问题**: 见 [SECURITY.md](../SECURITY.md)（GitHub 私有漏洞报告，勿公开 Issue 披露）

---

**文档版本**: 2.0.0 · **最后更新**: 2026-11-22（BE-049 全模块增量评审：代码兼容性优化、测试报告生成链修复与文档口径同步） · **维护团队**: Apex Team

---

<div align="center">

**📖 开始您的 Apex Scaffold 之旅！**

[快速开始](./00-getting-started/quickstart.md) • [架构设计](./02-architecture/README.md) • [API 文档](./03-api/README.md) • [运维部署](./05-operations/README.md)

</div>

---

## 🏛 项目治理与任务管理（2026-11-16 增补）· 2026-11-18 多智能体协作增补

> 本区块为治理规范新增入口。2026-12-26 起执行「AI 项目目录规范 v2」：`docs/` 一级目录固定为 编号体系 `00–08` + 规范六目录 + `reference/` + `diagrams/`（按类型分子目录）+ `archive/`（归档总仓）；新增一级目录须同步登记本表与 `scripts/governance/check-doc-layout.sh` 白名单。

### 规范与规则

- [项目治理规范（AGENTS.md 第 0 章）](../AGENTS.md) — 文档收口、任务体系、多智能体隔离、R0 租约与并行准入、后端编码红线、图表保护
- [任务大盘](tasks/project-tasks.md) — 全量任务、优先级、状态与验收标准（唯一可信源）
- [全仓设计模式 / SPI / 注释复审计划（2026-11-22，BE-044）](plans/2026-11-22-code-quality-pattern-spi-comment-plan.md) — 注释失真修正、存储与连接器 SPI 加固、MQ 默认事务处理器让位、知识库向量响应校验
- [设计模式 / SPI / 注释复审与整改记录（2026-11-22，BE-044）](records/2026-11-22-code-quality-pattern-spi.md) — 范围、逐波改动清单、验证证据、影响面与回滚方式

### 新增标准目录

| 目录 | 用途 | 入口 |
| --- | --- | --- |
| `docs/tasks/` | 任务大盘与迭代任务 | [tasks/README](./tasks/README.md) |
| `docs/specs/` | 需求与技术方案（评审后实施） | [specs/README](./specs/README.md) |
| `docs/plans/` | 实施与迁移计划 | [plans/README](./plans/README.md) |
| `docs/records` | 变更、改造、缺陷留痕 | [records/README](./records/README.md) |
| `docs/reviews/` | 方案评审、代码评审 | [reviews/README](./reviews/README.md) |
| `docs/notes/` | 调研、对接备忘、风险纪要 | [notes/README](./notes/README.md) |

### 图表资产（271 SVG / 92 MMD，2026-12-03 基线；2026-12-26 按类型分子目录并重命名，计数不变）

- [图表主库](diagrams/) — 按类型分子目录：`architecture/`、`deployment/`、`flow/`、`sequence/`、`er/`、`uml/`、`state/`、`module/`、`attachments/`；根目录禁止直接平铺 `*.svg`/`*.mmd`
- [架构设计文档](./02-architecture/README.md) — DDD 四层架构、部署架构、架构演进（历史专题见 `02-architecture/legacy/`）
- 更新规则见 [AGENTS.md 第 0.3 节](../AGENTS.md)：新图进对应类型子目录、kebab-case 语义命名、`.mmd` 与 `.svg` 成对；禁止删除既有图表。

### 规范正文（完整、可独立阅读）

- [项目任务管理规范](specs/project-governance.md) — v1.2 任务租约、并行准入、worktree 隔离、标准交接、独立复核、集成关闭、文档收口与后端红线
- [AI 角色卡 R0–R5](specs/ai-agents/README.md) — 主控编排 / 需求拆解 / 后端实现 / 契约守门 / 测试回归 / 独立评审
- [多智能体并行协作治理记录](records/2026-11-18-multi-agent-governance.md) — BE-042 的范围、关键规则、R5 首轮驳回、返工复审与最终关闭证据
- [BE-042 独立 R5 评审报告](reviews/2026-11-18-be-042-r5-review.md) — 首轮 `REJECT` 后增量复审 `APPROVE_WITH_NITS`，MF-01–MF-05 已清零
- [BE-049 全模块增量评审清单](reviews/2026-11-22-full-module-code-review.md) — 45 个 reactor 项目覆盖方式、有证据的优化与 C1–C10 待评估项
- [BE-049 执行与验证记录](records/2026-11-22-code-review-pattern-spi-lambda.md) — 兼容性优化、报告生成链修复、七次门禁过程与影响面
- [BE-049 全量验证报告](06-testing/2026-11-22-be049-full-verify-report.md) — 45/45 SUCCESS、控制台 6740 测试 0 失败、33 项环境跳过说明
- [文档/脚本/配置与代码实现对齐记录（2026-12-03，BE-083）](records/2026-12-03-be083-docs-config-alignment.md) — 图表基线三方统一（271/92）、services-bom 计数 11/14 对齐、verify-docs.sh 门槛更新与测试报告重生成
- [2026-12-03 全量验证报告](06-testing/2026-12-03-full-verify-report.md) — 45/45 SUCCESS、6723 用例 0 失败 0 错误 34 跳过（BE-083 收尾复验）
- [目录规划合规整改记录（2026-12-03，BE-084）](records/2026-12-03-be084-directory-compliance.md) — 零文件移动：孤岛 498→479 豁免闭环、目录总览/scripts/config 核查留证、门禁全绿（链接 4198 条 0 断裂）
- [后端千行大类拆分记录（2026-12-24，BE-116）](records/2026-12-24-be116-split-large-classes.md) — 8 个千行类降至 606–990 行，按文件 7 个提交可单独 revert，OpenAPI 语义 diff 为空

### 迁入的历史资料（自 AI 私有目录迁出，内容零删改）

- [AI 会话设计文档归档](plans/archived-ai-sessions/README.md) — 原 `.trae/documents`：文档对齐计划、网关韧性方案、微服务迁移执行计划、Phase 5/6 抽取设计
- [ZCode 会话计划归档](archive/ai-sessions/zcode-plans/README.md) — 原会话计划的 17 份历史归档（逐字节一致，私有目录仅保留短指针）

### 治理自检

```bash
source scripts/build/init-build-env.sh        # 固定 JDK 21.0.13.0+9-tem + mvnd 2.0.0-rc-3
bash scripts/governance/verify-docs.sh        # 目录、索引、任务大盘、私有目录边界、图表计数
bash scripts/governance/audit-backend-rules.sh     # 后端红线扫描（默认警告模式）
```

脚本用法与判据见 [scripts/governance/README.md](../scripts/governance/README.md)；配合 `.githooks/pre-commit`（`git config core.hooksPath .githooks`）在提交前自动提示。
- [2026-12-01 office 文档字符串租户隔离实施计划](./plans/2026-12-01-office-document-tenant-isolation.md) — BE-077 实施计划与验证边界。
- [system V92 生产发布操作手册](./05-operations/system-v92-production-runbook.md) — V92 上线的前置核对、执行与回滚边界。
- [2026-12-02 合入后复核（自审材料）](./reviews/2026-12-02-be073-be063-be078-post-merge-review.md) — 待独立 R5 复核。
