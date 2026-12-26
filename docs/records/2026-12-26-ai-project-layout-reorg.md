# 2026-12-26 双仓「AI 项目目录规范 v2」统一重构（BE-122 / FE-043）

## 范围

- 依据：[双仓「AI 项目目录规范 v2」统一重构计划](../plans/2026-12-26-ai-project-layout-reorg-plan.md)（业主 2026-12-26 确认「全面重构 / 图表按类型分子目录并重命名 / 归档区按新结构整理」）。
- 对象：`apex-scaffold`（本仓，BE-122）与 `apex-admin-web`（FE-043）的 `docs/`、`docs/diagrams/`、`scripts/` 目录结构、全部链接与治理门禁；**不改业务代码与测试断言**。
- 映射清单：[2026-12-26-ai-project-layout-map.tsv](./2026-12-26-ai-project-layout-map.tsv)（本仓 681 条 `old → new`；前端仓另有同名清单 231 条）。

## 改动清单

### 1) docs 一级目录归并（本仓）

| 原路径 | 新路径 |
| --- | --- |
| `docs/architecture/` | `docs/02-architecture/legacy/` |
| `docs/api/` | `docs/03-api/legacy/` |
| `docs/cache/` | `docs/02-architecture/cache/` |
| `docs/reports/` | `docs/08-project-management/reports/legacy/` |
| `docs/fix-reports/` | `docs/records/fix-reports/` |
| `docs/migration/` | `docs/records/migration/` |
| `docs/_archive/` | `docs/archive/legacy/` |
| `docs/archived/ai-sessions/`、`docs/archived/README.md` | `docs/archive/ai-sessions/` |
| 一级目录 | 18 个：编号 `00–08` + 规范六目录 + `reference/` + `diagrams/` + `archive/`（白名单见 `scripts/governance/check-doc-layout.sh`） |

### 2) 图表分类 + 重命名（本仓）

- 原 `docs/diagrams/` 顶层 149 SVG + 57 MMD 与 `sequence/` 35 + 35，按类型迁入：`architecture/`、`deployment/`、`flow/`、`sequence/`、`er/`、`uml/`、`state/`、`module/`、`attachments/{plans,specs}/`；文件名为小写 kebab-case 语义名（去数字前缀与类型冗余前后缀）。
- `_templates/`（4 SVG）、`_icon_sources/`（83 SVG）原样保留；`docs/diagrams/sequence/README.md` 保留并已改写链接。
- 计数不变：**SVG 271 / MMD 92**（与 2026-12-03 基线一致）。
- `docs/diagrams/README.md` 重建为按类型索引（文件 → 源/导出）。

### 3) scripts 分组归并（本仓）

`backup/`→`ops/backup/`、`diagnostics/`→`ops/diagnostics/`、`bench/`→`performance/bench/`、`datasource/`→`data/datasource/`、`keycloak/`→`deploy/keycloak/`、`license/`→`release/license/`、`office/`→`test/office/`、`codegen/`→`dev/codegen/`、`init/`→`dev/init/`；一级分组固定为 13 组（`archive build ci data deploy dev governance lib ops performance release test utils`）。`scripts/archive/` 正文冻结（README 注明历史路径）；迁入脚本内部的相对根路径同步上移一级（`ops/backup`、`performance/bench`、`release/license`、`test/office`、`dev/codegen`、`dev/init`），已 `bash -n` 校验。

### 4) 链接与索引改写

- 全仓 Markdown/HTML 相对链接、仓库根路径字面量、跨仓 `../apex-admin-web/...` 引用、脚本/配置中的 `docs/...`、`scripts/...` 字面量统一按映射改写；归档区（`docs/archive/`）链接同步改写为可达路径。
- 重建 `docs/README.md` 目录总览、`docs/02-architecture/README.md`、`docs/03-api/README.md`、`docs/08-project-management/README.md`、`docs/records/README.md`、`docs/diagrams/README.md`、新增 `docs/archive/README.md`；各一级目录 README 补登同层全部 `.md`；`scripts/README.md` 与各分组 README 更新。
- 迁移计划文档由工具私有目录迁入 `docs/plans/2026-12-26-ai-project-layout-reorg-plan.md`。

### 5) 治理条款与门禁

- `AGENTS.md` 第 0 章 §0.2/§0.3 改写为 v2 布局与图表目录规范（**附录 A 未改动**，哈希不变）；`docs/specs/project-governance.md` §3.2/§3.5/§3.6/§3.7 同步。
- `scripts/governance/check-doc-layout.sh`：新 18 目录白名单 + README 同层覆盖 + `diagrams/` 禁平铺与子目录白名单 + `scripts/` 分组白名单/README；`verify-docs.sh` 提示文案动态化；`check-doc-refs.py` `ARCHIVE_PREFIX="docs/archive/"`；`doc-refs-allowlist.txt` 路径随迁。
- `scripts/utils/verify-svg-quality.sh`、`batch-verify-svg.sh` 改为递归扫描类型子目录（排除 `_icon_sources`/`_templates`）；`scripts/ops/maintenance/{weekly-link-check,quarterly-archive}.sh` 报告目录改为 `docs/08-project-management/reports/`；`scripts/test/jvm-diagnostics-test.sh` 诊断脚本路径更新。

## 验证证据（本仓，2026-12-26 实跑）

| 命令 | 结果 |
| --- | --- |
| `bash scripts/governance/check-doc-layout.sh --strict` | 通过（0 项；18 个一级目录、13 个 scripts 分组） |
| `bash scripts/governance/check-doc-refs.sh --strict` | 0 项（无私有目录路径残留、无断链） |
| `bash scripts/governance/verify-docs.sh --strict` | 0 项问题（SVG 271 / MMD 92 基线达标、OpenAPI MANIFEST 在位） |
| `bash scripts/ci/check-doc-links.sh` | 扫描 1026 MD + 17 HTML、5131 链接，**断裂 0** |
| `bash scripts/ci/check-doc-consistency.sh` | 0 错误 / 0 警告 |
| `bash scripts/dev/apex-preflight.sh --fast` | FAIL=0（WARN 5：远端跳过/JDK 25/根 target 副本等环境项）；AGENTS.md 附录 A 未被改动 |
| `mvnd -T4 -B clean verify`（JDK 21.0.13.0+9-tem + mvnd 2.0.0-rc-3） | 全模块 **BUILD SUCCESS**（36:22）；`Failures: 0 / Errors: 0`；Spotless、PMD/p3c、ArchUnit、JaCoCo、Failsafe IT 全通过 |
| `bash scripts/utils/verify-svg-quality.sh` | 184/184 图表通过（XML 格式、CSS 变量、文本标签、深色配色） |
| 全量 SVG XML 解析（271 个） | 全部有效、0 损坏 |

## 影响面

- 仅文档、图表资产与脚本目录/路径；业务 Java 代码与测试断言未改动，构建门禁强度未降低（新增 `check-doc-layout.sh` 断言更严）。
- 外部引用（README、CI workflow、hooks、`.githooks`、前端 `package.json` 与跨仓链接）已按映射同步；旧路径残留仅存在于：迁移记录/清单、各 README 的「v2 归并说明」、历史归档报告正文叙述（`docs/archive/**`、`docs/08-project-management/reports/legacy/**`）、`docs/06-testing/` 下 >3MB 历史取证 JSON 快照、`scripts/archive/` 冻结脚本、图表 SVG/MMD 内文字标签。

## 未验证项

- 无（2026-12-26 补验：后端全量 `mvnd -T4 -B clean verify` 通过；SVG 质量与 XML 完整性通过）。
- 说明：未重绘任何 SVG（仅移动与改名，内容未改）；`docs/06-testing/` 下 >3MB 历史取证 JSON 快照按「历史证据」保留原路径字符串。

## 回滚方式

- 未提交前：`git restore --staged --worktree .` 并按清单反向 `git mv`（或 `git checkout` 恢复）；禁止 `git reset --hard` 覆盖他人改动。
- 已提交后：`git revert <commit>`（文档治理与目录迁移各自独立提交，可分别回滚）。
