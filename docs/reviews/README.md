# 评审记录（docs/reviews）

存放方案评审、代码评审、上线检查的结论与清单结果。

建议格式：
1. 评审对象与版本（commit / 分支 / 模块）
2. 检查清单（勾选项 + 不通过原因）
3. 结论（通过 / 有条件通过 / 驳回）与责任人
4. 后续动作与任务 ID

既有评审材料保留在 `docs/08-project-management/reports/` 与 `docs/02-architecture/`，不搬迁。

## 当前评审

| 日期 | 对象 | 结论 | 状态 | 文件 |
| --- | --- | --- | --- | --- |
| 2026-12-30 | 双仓中台化零风险重构（BE-124 / FE-045，基线 `85b67c49` / `c4970f5`） | 独立 R5 第 1 轮 **REQUEST_CHANGES**（无运行契约破坏，必须修 4 项：记录与生产代码矛盾、低代码边界守护缺口、契约基线 `refreshToken` 分类冲突与脚本漏检、内部契约矩阵方法列缺失）→ 全部整改 → 新的独立实例复验 **APPROVE_WITH_NITS**（必须修 0 项；记录计数与两项低成本 nits 已处置） | 复核通过，R0 已分批集成到 `dev`（后端 4c4948de/33b2ecb9/6f82914e，前端 e9b545e/74e4fbb/480d1f9/09b7db5/612c524；未推送） | [2026-12-30-two-repo-middle-platform-refactor-r5-review.md](./2026-12-30-two-repo-middle-platform-refactor-r5-review.md) |
| 2026-12-25 | 低代码平台标准符合性评审（后端 `apex-scaffold` @ `a87233e0` + 前端 `apex-admin-web` @ `79075ad`） | **有条件通过**：17 项不符合项（P1 6 / P2 7 / P3 4）+ 12 项能力欠缺；P1 含逻辑删除唯一键冲突、数据源越权风险、自定义动作运行期无效、工作流表单闭环断裂、发布无快照/回滚、发布缺引用/权限/路由校验；配套批次 A–E 整改方案 | **待业主确认**（未执行；仅静态只读评审） | [2026-12-25-lowcode-platform-review.md](./2026-12-25-lowcode-platform-review.md) |
| 2026-12-18 | 低代码平台运行期元数据（BE-114：system 四层表单/页面 Schema + 17 端点 + V93/V94 + workflow `form_code` V7） | 独立 R5 首轮 **REQUEST_CHANGES**：必须修 3 项（by-code 未限定仅已发布、更新缺乐观锁且 0 行静默、MySQL V94 授权缺显式主键）+ 建议修 5 项（parseOptionalStatus、RouterOperation method、SchemaJsonValidator 显式 null、list total、statusMap.value 核对）；执行体已全部整改并补单测；新的独立上下文复验 **APPROVE_WITH_NITS**（必须修 0 项；NIT-1/2 已随关闭文档更新、NIT-3 记录后续迭代） | **复验 APPROVE_WITH_NITS**，R0 已关闭 BE-114 | [2026-12-18-lowcode-platform-r5-review.md](./2026-12-18-lowcode-platform-r5-review.md) |
| 2026-12-16 | 中台/DDD 模板化重构（W1 五域 interfaces 迁移 + W2 生成器重写 + interfaces-enabled 真实化，基线 `1e64c34f` 未提交工作区） | 独立子代理只读复核 **REQUEST_CHANGES**——必须修 6 项（生成模板缺 `/page` SpringDoc、活跃文档 22 处旧路径断链、台账表格竖线未转义、交接包引不存在的评审文件、日报提前宣称结论、任务卡待 R0 补登）；执行体已逐项整改，待复验 | **复验 APPROVE_WITH_NITS**（2026-12-16，无必须修项） | [2026-12-16-middle-platform-r5-review.md](./2026-12-16-middle-platform-r5-review.md) |
| 2026-12-09 | 非环境原因未完成项排查 | 排查出 **5 项非环境原因**未完成项并全部处置：`BootAllApplication` javadoc 与代码语义相反、`KnowledgeServiceApplication` javadoc 端口 8099→8100、BE-060 的 DTO 扫描遗漏 4 模块 58 个 DTO（212→270）、第 4 项检查对 6 个 auth Router 全跳过（60→85）、`LocalIdempotentCache` 三段 javadoc 标题重复。另发现 255 文件 416 处 Javadoc `<h2>` 标题重复，因改动面过大登记 **BE-097** 而非顺手改；两个门禁扩展均做负向验证 | 处置完毕 | [2026-12-09-non-environment-outstanding-items.md](./2026-12-09-non-environment-outstanding-items.md) |
| 2026-12-09 | 剩余 9 张待复核卡的静态产物核对 | 9 张卡的代码/配置/迁移**全部真实存在**，全反应堆 6732 用例 0 失败；但原卡的运行期验收（真实平台凭据/中间件容器栈/K8s 集群）**未复验**，故**全部保持待复核不虚关**，并列出 5 条可执行的下一步 | 产物已确认，运行期待环境 | [2026-12-09-remaining-9-static-artifact-check.md](./2026-12-09-remaining-9-static-artifact-check.md) |
| 2026-12-09 | 17 张待复核卡（14 张历史卡第三方复核 + 3 张本会话卡另派独立子代理） | 历史卡：BE-041 `REQUEST_CHANGES`（实测 8 条 doclint 回归，已修复复验）、BE-060/073/077/079/080 `APPROVE_WITH_NITS`、BE-036/037/038/039/040/064/074/076 验收物需外部环境**无法判定**；顺带修复 BE-041 的 4 处注释/import 缺陷与 BE-060 的 DTO 门禁容忍阈值（`<5` → `=0`，负向测试验证） | 复核完成；8 条回归已修，8 张卡保持待复核 | [2026-12-09-pending-review-third-party-verification.md](./2026-12-09-pending-review-third-party-verification.md) |
| 2026-12-07 | BE-092 受保护接口 403 排查（基线 `28e10fbc`，复核提交 `37016d3b`） | **REQUEST_CHANGES**：原「租户上下文跨调度器传播」根因叙事被 A/B 对照证伪（修复前后 `findByJti` 均能读到租户；回退后前端联调仍 `Connector list: passed` / `EXIT=0`），真实闭环点为前端三处联调前置。执行者已回退冗余改动、按 M3 分流 403/401 日志、按 N1–N4 加固诊断，待绑定新提交复验 | **第 2 轮复验 APPROVE_WITH_NITS**（绑定 `6be51134`）：M1–M3 全清零、N1–N6 可接受；S1–S3 建议修已同批处置 | [2026-12-07-be092-r5-review.md](./2026-12-07-be092-r5-review.md) |
| 2026-12-05 | BE-087 项目交付合规评审（文档/脚本/配置对齐项目管理与交付标准，基线 `4469936e`） | 有条件通过：43 项不符合与缺失（P1 19 项），分批整改后由独立 R5 复核；网关访问日志库数据所有权缺陷转 BE-088，`verify-middle-platform.sh` 缺陷转 BE-089 | 整改完成；第 3 位独立复核者 2026-12-06 判定 **APPROVE_WITH_NITS、无必须修项**，独立复跑 7 项门禁全绿；其 N1/N2/N3/N4 已采纳修正。前两位复核者的过程结论（含 MF-1～MF-3）与全部处置见取证台账 | [2026-12-05-delivery-compliance-review.md](./2026-12-05-delivery-compliance-review.md)；[复核取证台账](./2026-12-05-be087-r5-findings.md) |
| 2026-11-18 | BE-042 多智能体并行协作与交接治理（首轮复核 `90c13b74`；返工提交 `fdc09ec6`） | 首轮 REJECT；增量复审 APPROVE_WITH_NITS，MF-01–MF-05 清零 | 已集成并关闭 | [2026-11-18-be-042-r5-review.md](./2026-11-18-be-042-r5-review.md) |
| 2026-11-22 | BE-045~BE-048 全仓对齐与图表补齐（基线 `8d8dc31c`，独立子代理实例复核） | APPROVE_WITH_NITS，MF-01–MF-03（文档记账级）已由 R0 追加清零 | 已复核，待集成提交后关闭 | [2026-11-22-alignment-campaign-r5-review.md](./2026-11-22-alignment-campaign-r5-review.md) |
| 2026-11-22 | BE-049 全模块增量代码评审与兼容性优化（基线 `b81acf18`） | 三轮复核后 APPROVE_WITH_NITS，MF/N 项清零 | 已复核，待集成提交 | [2026-11-22-full-module-code-review.md](./2026-11-22-full-module-code-review.md) |
| 2026-11-23 | BE-063 Wave A 静态基线（`90a2f783`） | R5 APPROVE_WITH_NITS | 仅静态基线通过，不放行部署 | [2026-11-23-be063-wave-a-baseline.md](./2026-11-23-be063-wave-a-baseline.md) |
| 2026-11-23 | BE-063 Wave C1 网关断路器唯一性测试 | R5 APPROVE_WITH_NITS，无必改项 | 定向模块测试通过；建议 future-proof auth 候选路由数量 | [交接记录](../records/2026-11-23-be063-wave-c1-gateway-circuit-breaker-test.md) |
| 2026-11-23 | BE-063 Wave D1 Kubernetes 网关灰度隔离规格 | 待独立 R5 复核 | 仅规格与迁移门禁，尚未改 manifests/脚本/集群 | [规格](../specs/2026-11-23-be063-kubernetes-release-isolation.md) |
| 2026-12-23 | 前后端全量评审（后端 `apex-scaffold` @ `b5927de1` + 前端 `apex-admin-web` @ `78a995e`） | **有条件通过**：无 P0；P1 3 项（后端生产 `.block()` 34 处未登记例外、AI 知识快照租户缺省值与代码冲突、CI 文档链接检查 23 条归档断链实际失败）；P2 工程债与 P3 卫生项若干；配套整改方案待业主确认 | 只读静态评审 + 门禁实跑全绿；整改未执行 | [2026-12-23-full-repo-review.md](./2026-12-23-full-repo-review.md) |
| 2026-12-19 | 多租户、DDD、低代码与交付规范评估及整改（BE-115 / FE-039） | 已完成：独立 R5 首轮 REQUEST_CHANGES（2 项必须修）→ 整改 → 新的独立实例复验 APPROVE_WITH_NITS（必须修 0，建议修已处置） | 多租户默认值/低代码租户分页/红线与 DDD 七库守卫（子域感知）/dataSource 白名单已落地；计划与证据见评审正文 | [2026-12-19-platform-tenant-ddd-lowcode-delivery-review.md](./2026-12-19-platform-tenant-ddd-lowcode-delivery-review.md) |

## 存量评审（2026-11-16 由根目录迁入）

| 对象 | 文件 |
| --- | --- |
| 后端模块架构评审（分层/依赖/响应式链路） | [architecture-review-report.md](./architecture-review-report.md) |

## 已归档评审

| 日期 | 对象 | 结论 | 文件 |
| --- | --- | --- | --- |
| 2026-11-16 | 前后端两仓治理规范对齐（基线 前端 `1455fbc` / 后端 `14f6bc2a`） | 有条件通过（P1 5 项待整改） | [2026-11-16-governance-alignment-review.md](./2026-11-16-governance-alignment-review.md) |
| 2026-11-16 | 两仓 `dev` 分支治理一致性（基线 后端 `d4311202` / 前端 `d957e6f`） | 有条件通过（P0 1 / P1 6 / P2 2 / P3 1） | [2026-11-16-dev-branch-governance-audit.md](./2026-11-16-dev-branch-governance-audit.md) |
| 2026-11-16 | 异常处理机制（`@RestControllerAdvice` vs `ErrorWebExceptionHandler`） | 维持现状，不迁移（契约零变化） | [2026-11-16-exception-handler-evaluation.md](./2026-11-16-exception-handler-evaluation.md) |

## 评审要点清单

| 日期 | 文档 | 说明 |
| --- | --- | --- |
| 2026-11-17 | [2026-11-17-integration-review-checklist.md](./2026-11-17-integration-review-checklist.md) | BE-036~BE-040 / FE-026 联调修复的复核要点清单（复核结论待复核人填写） |
- [2026-12-02 BE-073/BE-063/BE-078 合入后复核](2026-12-02-be073-be063-be078-post-merge-review.md) — 执行者自审材料（非 R5 结论），含 11 项核查与 3 项建议独立复核点。


## 同层文档索引（2026-12-26 补登）

- [2026-12-24-architecture-review.md](./2026-12-24-architecture-review.md)
