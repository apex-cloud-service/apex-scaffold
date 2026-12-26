# 文档/脚本/配置目录规划合规整改与链接可用性保障计划（2026-12-03）

## Summary

按 AI 项目管理规范（AGENTS.md 第 0 章 + `docs/specs/project-governance.md`）对全部文档、脚本、配置文件的保存目录做"合规整改"（用户裁决：既有目录不搬迁、图表不动）。实测结论：当前布局已高度合规（5 个门禁脚本全绿、近期新增文档归位无违规、scripts/config 索引与实际一致）；真实缺口为**孤儿文档未入导航**（`report-doc-orphans.sh` 报告 ≥25 项，其中 13 项确认缺登记）。本计划不移动任何文件，只做：①孤儿文档逐项登记/豁免举证；②目录规划总览核对固化；③门禁全量复跑留证；④治理登记与分批提交。

## Current State Analysis（2026-12-03 实测）

### 合规现状（不改，留证即可）

| 项 | 实测 |
| --- | --- |
| docs 布局 | 25 个一级目录（9 编号 + 8 专题 + 6 标准 + reference + _archive 等），`check-doc-layout.sh` 0 项 |
| 根级文件 | 全为门面/许可/指针（`aggregation-optimization-plan.md`、`architecture-review-report.md` 为合规 MIGRATED 指针），无散落正文 |
| 链接可用性 | `check-doc-links.sh`（DocLinksChecker，已核对实现）：908 md + 17 HTML / **4161 链接 / 0 断裂**；覆盖任意本地目标（含 .svg/.png）、目录链接→该目录 README.md、大小写精确、.gitignore 排除、md 标题与 HTML 锚点 |
| 指针合规 | `check-doc-refs.sh` 0 项（无私有目录路径残留、无断链） |
| 新增文档归位 | 2026-11-16 后新增 130 个 docs 文件分布：diagrams 48 / records 27 / specs 16 / 08-project-management 9 / plans 7 / reviews 6 / archived 5 / 06-testing 4 / 其余各 1——全部落入六标准目录或既有分类，符合 §3.2"属既有分类的放回既有分类"，无违规归位 |
| scripts 布局 | `scripts/README.md` v2.1（2026-10-29）与实际 22 个分类目录一致（含 `archive/{frontend,office,svg,microservices}` 子分类、11 个根级兼容转发壳登记）——不改 |
| config 布局 | `config/{nacos,monitoring,sentinel}/README.md` 存在且被 `docs/05-operations/configuration*.md` 正确链接；`config/license`、`config/seata` 为纯配置无文档链接；config 顶层无 README 且无任何目录级链接指向顶层——不创建（避免过度工程） |

### 确认缺口：孤儿文档（未入导航，判定口径=未被任何目录 README 以相对链接指向）

`bash scripts/governance/report-doc-orphans.sh`（只读盘点，BE-002 引入）实测确认 13 项真缺登记（其余为豁免类，见下）：

| 索引文件 | 缺登记项 | 处置 |
| --- | --- | --- |
| `docs/records/README.md` | `2026-11-16-github-remote-onboarding.md`、`2026-11-16-governance-alignment-remediation.md`、`2026-11-16-tech-debt-be001-be017.md`、`2026-12-02-be079-platform-operations-execution.md`（grep 计数均 0） | 补 4 行索引 |
| `docs/specs/README.md` | `2026-11-28-be067-070-followup-remediation.md`（ai-agents 角色卡已登记于 L31-36，不缺） | 补 1 行索引 |
| `docs/reference/ai-knowledge/README.md` | 文件索引表缺 `08-agent-tooling.md`、`PROVENANCE.md`（01–06 已登记） | 补 2 行 |
| `docs/plans/archived-ai-sessions/README.md` | 4 个归档件在表格中以**行内代码**呈现（非 `](...)` 链接），孤儿判定不计 | 表格改为相对链接（文字不变，仅补链接语法） |
| `docs/08-project-management/reports/legacy/README.md` | `reviews/` 目录已登记（L35）但 `reviews/QUICK_REFERENCE.md`、`reviews/security-fixes-summary.md` 两个具体文件未列 | 补 2 个文件链接 |
| `docs/diagrams/_icon_sources/**` | 第三方图标素材库（Kubernetes-Architecture-Icons-main 等），外部素材不应强行入导航 | **豁免**：不动文件；在 `docs/diagrams/README.md` 补一行豁免说明 |

> 执行时须先重定向保存全量孤岛清单（`> /tmp/orphans-be084.md`），以上为 tail 截取的已确认项；**清单中其余未列出项按同一处置原则逐项落实**（真缺登记→补索引；素材/历史归档→README 或记录中豁免举证）。

### 规范约束（本计划的边界）

- §3.2：既有 17 个目录**不搬迁、不改名、不改内容**（用户已裁决遵守）。
- §3.5：图表刚性保护，禁止批量移动（用户已裁决不动图表）。
- §3.6：历史归档（`docs/archive/legacy`、`docs/archive/ai-sessions`、`docs/08-project-management/reports/legacy` 2026-09 前报告、CHANGELOG）不改正文。
- §3.3：唯一正文——本轮只登记/修链接语法，不移动、不复制正文，无需走五步迁移流程。

## Proposed Changes

### 阶段 1：登记任务与计划归位

1. `docs/tasks/project-tasks.md` 登记 BE-084（P2，基线 `0e68454e`，工作区干净）。
2. 本计划正文迁入 `docs/plans/2026-12-03-docs-directory-compliance-plan.md` 并登记 `docs/plans/README.md`；原计划起草位置（AI 私有目录）留 MIGRATED.md 指针（沿用 BE-083 已验证流程）。

### 阶段 2：孤儿文档逐项处置（核心工作，只登记不移动）

1. `docs/records/README.md`：补 4 行（按既有表格式：日期 | 文件链接 | 摘要）。
2. `docs/specs/README.md`：补 1 行（2026-11-28 联合规格，摘要引自任务卡 BE-067~070）。
3. `docs/reference/ai-knowledge/README.md`：文件索引表补 `08-agent-tooling.md`（智能体工具链说明）与 `PROVENANCE.md`（知识库来源证明）两行。
4. `docs/plans/archived-ai-sessions/README.md`：文件清单表 4 项由行内代码改为带标题的相对链接（正文文字不变）。
5. `docs/08-project-management/reports/legacy/README.md`：`reviews/` 条目下补 2 个具体文件链接。
6. `docs/diagrams/README.md`：补一行说明"`_icon_sources/` 为第三方图标素材库，不作导航索引（§3.5 资产保护豁免）"。
7. 全量孤岛清单中其余项：逐项按上述原则处置；确属豁免的（素材库/历史归档）在记录文档中逐项举证。

### 阶段 3：目录规划总览核对（固化规范目录地图）

1. `docs/README.md` 目录表（"### 目录说明"区，L155–175 一带）与实际 25 个一级目录逐项核对；缺登记者补行（reference/ 等需确认）。核对结论（含 scripts 22 分类、config 分类核查结论）写入记录文档。
2. 不创建 `config/README.md`（无目录级链接指向 config 顶层，避免过度工程）；`scripts/README.md` 已对齐不改。

### 阶段 4：门禁复跑与治理收口

```bash
bash scripts/governance/report-doc-orphans.sh   # 期望：孤岛仅剩 _icon_sources 素材项
bash scripts/governance/verify-docs.sh --strict # 期望 0 项
bash scripts/governance/check-doc-refs.sh       # 期望 0 项
bash scripts/governance/check-doc-layout.sh     # 期望 0 项
bash scripts/ci/check-doc-links.sh              # 期望 0 断裂（新增链接同时被校验）
git diff --check
```

1. `docs/records/2026-12-03-be084-directory-compliance.md` 新记录（核查结论 + 孤儿处置清单 + 豁免举证），登记 `docs/records/README.md`。
2. `docs/reference/ai-knowledge/07-change-memory.md` 追加台账 #195。
3. 任务卡 BE-084 转已完成。
4. 分批提交（一类一提交，含 `memory:` 标记）：
   - `docs(index):` 孤儿文档索引登记与归档件链接化（records/specs/ai-knowledge/archived-ai-sessions/reports/diagrams README）。
   - `docs(governance):` BE-084 记录、台账、任务卡、计划迁入登记。

## Assumptions & Decisions

| 决策 | 选择 | 理由 |
| --- | --- | --- |
| 目录重排范围 | 合规整改：既有目录零搬迁（用户裁决） | §3.2 明文 + 当前布局已通过 layout 门禁；物理搬迁 1487 文件风险不可接受 |
| 图表资产 | 不动（用户裁决） | §3.5 刚性保护；引用面最大（README/报告/测试文档） |
| 孤儿处置方式 | 只在对应 README 登记链接，不移动文件 | §3.3 唯一正文；孤岛工具口径即"应被目录 README 指向" |
| 素材库/历史归档 | 豁免并在记录中举证 | §3.6 不改正文；`_icon_sources` 为外部素材 |
| DocLinksChecker 工具代码 | 不修改 | 实现核对覆盖任意目标/目录/锚点/大小写/gitignore，本轮 4161 链接 0 断裂已实证 |
| config/ 顶层 README | 不创建 | 无任何目录级链接指向 config 顶层；nacos/monitoring/sentinel 子目录 README 齐备 |
| 超出计划的发现 | 执行中发现新缺口按同原则处置并在记录留痕；不扩范围 | 防止范围蔓延 |

## Verification Steps

1. `bash scripts/governance/report-doc-orphans.sh` 孤岛清单仅剩 `docs/diagrams/_icon_sources/**` 素材项（豁免有据）。
2. 阶段 4 全部 6 项门禁通过（0 项 / 0 断裂）。
3. 抽检新增链接可达：`records/README.md`、`specs/README.md`、`ai-knowledge/README.md`、`reports/README.md` 中新登记链接逐一被 `check-doc-links.sh` 校验通过。
4. `docs/README.md` 目录表与实际 25 个一级目录一致（逐项核对记录在案）。
5. 台账 #195 与提交 `memory:` 标记对应，`check-memory-sync.sh` 在提交时通过（commit-msg 钩子输出 OK）。
