# 实施与迁移计划（docs/plans）

- [2027-01-01 全仓代码注释规范审计与修复计划](./2027-01-01-code-comment-audit-plan.md) — BE-125：审计范围、判定口径、分批修复与验证门禁。
- [2026-12-30 双仓中台化零风险重构执行计划](./2026-12-30-two-repo-middle-platform-refactor-plan.md) — BE-124 / FE-045：W0–W6 分波步骤、验证命令与独立回滚。
- [2026-12-26 双仓「AI 项目目录规范 v2」统一重构计划](./2026-12-26-ai-project-layout-reorg-plan.md) — BE-122 / FE-043：docs/scripts/图表分类重命名、链接改写、门禁同步方案。

存放可执行的拆解计划：重构步骤、分批迁移、版本迭代排期。

与 `specs/` 分工：`specs` 回答「做不做、做成什么样」；`plans` 回答「分几步、每步怎么验、怎么回滚」。

子目录：

| 目录 | 内容 |
| --- | --- |
| `archived-ai-sessions/` | 原 `.trae/documents` 迁入的 4 份历史设计/迁移文档（只读归档） |

计划模板：每步必须写「改动范围 / 验证命令（`mvnd -pl … -am`）/ 回滚动作」。

> 既有计划文档仍保留在 `docs/08-project-management/plans/`，不搬迁；新计划写入本目录。

- [2026-12-12 会议室预约和办公认证修复计划](./2026-12-12-be102-be103-office-booking-identity.md) — BE-102/BE-103 可信身份、预约真实入库与工作区验收。
- [2026-12-11 五卡工作区修复计划](./2026-12-11-five-card-workspace-repair.md) — 日历修复、历史归属及隔离运行补验。

## 存量计划（2026-11-16 由根目录迁入）

| 主题 | 状态 | 文件 |
| --- | --- | --- |
| 概览聚合门面与统一待办聚合优化方案 | 已实施 | [aggregation-optimization-plan.md](./aggregation-optimization-plan.md) |

## 在办计划

| 日期 | 主题 | 状态 | 文件 |
| --- | --- | --- | --- |
| 2026-12-29 | 前后端全功能联调计划（隔离 Podman 全栈、真实登录/API/浏览器、逐页巡检与覆盖矩阵） | 已执行（24 通过 / 5 外部 BLOCKED；记录见 [2026-12-29-fullstack-e2e.md](../records/2026-12-29-fullstack-e2e.md)） | [2026-12-29-fullstack-e2e-plan.md](./2026-12-29-fullstack-e2e-plan.md) |
| 2026-12-25 | 低代码平台评审整改方案（批次 A–E：缺陷与安全、生命周期治理、运行期/流程/扩展、数据建模与生成闭环、持续质量） | 批次 A+B 已实施并收口（含 B3 菜单整合、B5 导入导出页、工作流 FormRuntime；见 `docs/records/2026-12-25-lowcode-remediation-batch-ab.md`）；C 其余项与 D/E 待业主确认 | [2026-12-25-lowcode-platform-remediation-plan.md](./2026-12-25-lowcode-platform-remediation-plan.md) |
| 2026-11-16 | 治理规范对齐整改（RV-01~RV-14，批次 1–6） | 已执行（见 `docs/records/2026-11-16-governance-alignment-remediation.md`） | [2026-11-16-governance-alignment-plan.md](./2026-11-16-governance-alignment-plan.md) |
| 2026-11-16 | `dev` 分支一致性整改（B1–B6，关闭 D-01~D-10） | **待业主确认**（未执行） | [2026-11-16-dev-alignment-remediation-plan.md](./2026-11-16-dev-alignment-remediation-plan.md) |
| 2026-11-16 | 目录规范化（文档/脚本/配置/智能体目录/测试报告） | 已执行 | [2026-11-16-directory-normalization-plan.md](./2026-11-16-directory-normalization-plan.md) |
| 2026-11-22 | 全仓设计模式 / SPI / 注释复审与整改（BE-044） | 已完成（任务盘 BE-044 已关闭，R5 APPROVE；记录见 `docs/records/2026-11-22-code-quality-pattern-spi.md`） | [2026-11-22-code-quality-pattern-spi-comment-plan.md](./2026-11-22-code-quality-pattern-spi-comment-plan.md) |
| 2026-11-22 | 全模块 Handler SpringDoc/Swagger 注解补齐（BE-060） | 已执行（见文末「执行结果」） | [2026-11-22-handler-annotation-completion-plan.md](./2026-11-22-handler-annotation-completion-plan.md) |
| 2026-11-23 | 全仓中台韧性、DDD 与发布能力分波次优化（BE-063） | Wave A/B1/B2/C1/D1 已获独立 R5 `APPROVE_WITH_NITS`；Wave E 全仓 verify 被 PMD/JDK 兼容与超时测试阻断；容量/延迟基线和集群演练待后续 | [2026-11-23-platform-resilience-ddd-release.md](./2026-11-23-platform-resilience-ddd-release.md) |
| 2026-11-29 | 后端真微服务化与云原生容器化分阶段计划（BE-073） | **待业主确认**（未执行） | [2026-11-29-backend-microservice-cloud-native.md](./2026-11-29-backend-microservice-cloud-native.md) |
| 2026-12-03 | 文档/脚本/配置与代码实现对齐并重生成测试报告（BE-083） | 已完成 | [2026-12-03-docs-config-code-alignment-plan.md](./2026-12-03-docs-config-code-alignment-plan.md) |
| 2026-12-03 | 目录规划合规整改与链接可用性保障（BE-084） | 已完成（任务盘 BE-084 已关闭，门禁全绿；记录见 `docs/records/2026-12-03-be084-directory-compliance.md`） | [2026-12-03-docs-directory-compliance-plan.md](./2026-12-03-docs-directory-compliance-plan.md) |
| 2026-12-05 | 项目交付合规评审与整改（BE-087） | 已完成（任务盘 BE-087 已关闭，独立 R5 APPROVE_WITH_NITS；记录见 `docs/records/2026-12-05-be087-delivery-compliance.md`） | [2026-12-05-delivery-compliance-plan.md](./2026-12-05-delivery-compliance-plan.md) |
| 2026-12-10 | BE-064/074/076 复跑取证（从 `.zcode/plans` 迁入） | 已完成 | [2026-12-10-be064-be074-be076-rerun-plan.md](./2026-12-10-be064-be074-be076-rerun-plan.md) |
| 2026-12-19 | 多租户、DDD、低代码与交付规范评估及整改（BE-115 / FE-039） | 已完成（R5 复验 APPROVE_WITH_NITS，必须修 0；工作区整改未提交） | [2026-12-19-platform-tenant-ddd-lowcode-delivery-remediation-plan.md](./2026-12-19-platform-tenant-ddd-lowcode-delivery-remediation-plan.md) |
| 2026-12-23 | 前后端全量评审整改优化方案（B1–B5 / F1–F4） | **待业主确认**（未执行） | [2026-12-23-full-repo-review-optimization-plan.md](./2026-12-23-full-repo-review-optimization-plan.md) |
| 2026-12-18 | 低代码平台能力补齐与 DDD 中台收口（BE-114 / FE-038） | 双端已执行并关闭（BE-114 后端记录见 `docs/records/2026-12-18-lowcode-platform-delivery.md`；FE-038 前端见 `apex-admin-web/docs/records/2026-12-18-lowcode-designer-delivery.md`） | [2026-12-18-lowcode-platform-gap-closure.md](./2026-12-18-lowcode-platform-gap-closure.md) |
- [2026-12-01 office 文档字符串租户隔离实施计划](2026-12-01-office-document-tenant-isolation.md) — BE-077：tenant_code 配对迁移、读写租户边界与升级回退口径。


## 同层文档索引（2026-12-26 补登）

- [2026-12-24-architecture-remediation-plan.md](./2026-12-24-architecture-remediation-plan.md)
