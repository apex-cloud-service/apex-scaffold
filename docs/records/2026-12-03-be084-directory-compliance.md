# 2026-12-03 目录规划合规整改与链接可用性保障（BE-084）

## 1. 背景与范围裁决

用户要求按 AI 项目管理规范重新规划文档/脚本/配置文件的保存目录并保证内部链接可用。经澄清裁决（AskUserQuestion 两题）：**合规整改**——既有 17 个目录零搬迁（§3.2），图表不动（§3.5）；本任务零文件移动，只做索引登记、链接化与核查留证。计划：[2026-12-03-docs-directory-compliance-plan.md](../plans/2026-12-03-docs-directory-compliance-plan.md)。

## 2. 合规现状核查（不改，留证）

| 项 | 结论 |
| --- | --- |
| docs 布局 | 25 个一级目录全部有 README 且被总览覆盖（check-doc-layout 0 项） |
| 链接工具覆盖 | DocLinksChecker 实现核对：任意本地目标（含 .svg/.png）、目录链接→该目录 README.md、大小写精确、.gitignore 排除、md 标题/HTML 锚点——覆盖面完整，无需改工具代码 |
| 新增文档归位 | 2026-11-16 后新增 130 个 docs 文件全部落入六标准目录或既有分类，无违规归位 |
| docs/README.md 目录总览表 | L153-177 共 25 行与实际 25 个一级目录**逐项一致**，无需补全 |
| scripts 索引 | scripts/README.md v2.1（2026-10-29）与实际 22 个分类目录一致（含 archive 子分类与 11 个根级兼容壳登记）——不改 |
| config 索引 | `config/{nacos,monitoring,sentinel}/README.md` 存在且被 docs 正确链接；license/seata 为纯配置无文档链接；config 顶层无 README 且无目录级链接指向——不创建（避免过度工程） |

## 3. 孤儿文档盘点与处置（核心工作）

口径（BE-002 工具）：docs/ 下已入库 .md，既非 README、也未被任何目录 README 以相对链接指向 → 孤岛。全量基线：**855 md（45 README）/ 被索引 543 / 孤岛 498**；处置后 **479**（登记 19 项全部清除）。

### 3.1 已登记（19 项，本轮修复）

| 索引文件 | 登记内容 |
| --- | --- |
| `docs/records/README.md` | +4 行：github-remote-onboarding、governance-alignment-remediation、tech-debt-be001-be017（均 2026-11-16）、be079-platform-operations-execution（2026-12-02） |
| `docs/specs/README.md` | +1 行（2026-11-28 BE-067~070 联合规格）+ AI 角色卡表 6 项行内代码改相对链接（r0–r5） |
| `docs/reference/ai-knowledge/README.md` | 文件索引 +2 行：08-agent-tooling.md、PROVENANCE.md |
| `docs/plans/archived-ai-sessions/README.md` | 文件清单 4 项行内代码改相对链接 |
| `docs/08-project-management/reports/legacy/README.md` | reviews/ 下补 2 个文件链接（security-fixes-summary、QUICK_REFERENCE） |
| `docs/diagrams/README.md` | 分类表补 `_icon_sources/` 豁免说明行 |

### 3.2 豁免桶（479 项，逐桶举证，文件零移动）

| 桶 | 数量 | 豁免依据 |
| --- | ---: | --- |
| `docs/archive/legacy` + `docs/archive/ai-sessions` | 222 + 17 = 239 | §3.6 历史归档不改正文；孤岛工具只盘活文档导航，归档件无导航需求 |
| `docs/diagrams/_icon_sources/**` | 81 | §3.5 图表资产刚性保护；第三方图标素材库（Kubernetes-Architecture-Icons 等），已在 diagrams/README 登记豁免说明 |
| `docs/06-testing/` | 33 | 全部为 2026-10-16～11-03 历史报告（jdk21-unified-auth、jwt-unification 16 篇、virtual-thread-bench 3 篇等）；06-testing/README 已有"历史报告导航"节且声明历史快照不作为现状依据 |
| `docs/08-project-management` | 55 | 历史周期报告与历史计划（当次口径），§3.6 |
| 编号/专题历史目录 | 71（03-api 16、architecture 13、05-operations 13、01-guides 9、04-development 9、07-commercial 6、02-architecture 4、cache 1） | §3.2"成体系的历史材料留在原编号目录"；新产出按规范归位并登记，历史正文不批量补索引 |
| **合计** | **479** | 与 498 − 19（登记）= 479 闭环 |

## 4. 连带发现与处置：BE-083 潜在私有路径残留（2 处）

处置孤岛过程中 `check-doc-refs` 报 3 项（BE-083 收口时为 0）：BE-083 的两份整改文档（计划正文修正表第 13 项、变更记录"治理连带"段）在**提交前门禁时为未跟踪文件未被扫描**，提交入库后成为潜在残留——属门禁时序盲区，非内容错误；本轮 BE-084 新增的 PROVENANCE 索引行字面私有路径为真实新引入。处置：

1. `docs/reference/ai-knowledge/README.md` PROVENANCE 行改写去除字面路径（活文档，直接修正）。
2. 两份 BE-083 整改文档按白名单既有"需引用问题位置取证"惯例补登 `doc-refs-allowlist.txt`（带理由注释）。
3. 复核后 `check-doc-refs` 0 项、`verify-docs --strict` 0 项。

**流程改进建议**（后续观察项）：治理脚本收口门禁应在提交后（`git add` 暂存态）复跑一次，覆盖新增未跟踪文件。

## 5. 验证证据（真实执行）

| 门禁 | 结果 |
| --- | --- |
| `report-doc-orphans.sh` | 孤岛 498 → **479**（全为 §3.2/§3.5/§3.6 豁免桶，清单 `/tmp/orphans-be084-after.md`） |
| `verify-docs.sh --strict` | ✅ 0 项（中途 1 项为上述连带发现，已修复） |
| `check-doc-refs.sh` | ✅ 0 项（中途 3 项为上述连带发现，已修复） |
| `check-doc-layout.sh` | ✅ 0 项 |
| `check-doc-links.sh` | 908 md + 17 HTML / 全量链接 0 断裂（含本轮新增 19 处链接） |
| `git diff --check` | ✅ 干净 |

## 6. 影响面与回滚

- 影响面：仅 6 个 README 索引、1 个白名单文件、1 个新记录文档；**零文件移动、零正文修改**（归档件 4 项仅链接语法变化）。
- 回滚：`git revert` 本轮两笔提交即可；白名单回退仅恢复告警口径。

## 7. 未验证项

无。本轮无代码/配置变更，未触发构建门禁；`check-doc-links.sh` 全量校验覆盖新增链接。
