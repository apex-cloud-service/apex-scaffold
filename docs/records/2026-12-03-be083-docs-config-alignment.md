# 2026-12-03 文档/脚本/配置与代码实现对齐（BE-083）

## 1. 背景与目标

用户要求评审全部文档、脚本、配置文件与当前代码实现的一致性：不一致处以代码实现为准修正，最终实现完全对齐，同步核对测试代码并重新生成测试报告。任务卡 [BE-083](../tasks/project-tasks.md)；计划 [2026-12-03-docs-config-code-alignment-plan.md](../plans/2026-12-03-docs-config-code-alignment-plan.md)。

## 2. 评审范围与核实结论（2026-12-03 实测）

实测权威口径：45 reactor 项目（8 POM + 37 JAR）、`apex-services-bom` `<modules>` = 11 个运行模块、继承子项目 14 个（11 运行模块 + api-contract/integration/boot-all 三例外）、版本 1.3.1、MySQL 144 + PostgreSQL 144 = 288 迁移、`docs/` 1487 文件（852 md / 271 svg / 92 mmd）、diagrams 顶层 149 SVG + 57 MMD、MMD↔SVG 缺口 0。

**核实一致（不改）**：版本徽章/技术栈表/JAR 产物名、全部服务端口（application.yml ↔ README ↔ .env.example 三方）、`build-manifest.yaml` ↔ 根 POM ↔ `release.sh` SERVICES ↔ Containerfile（`BuildManifestSyncTest` 门禁锁定）、依赖版本表、环境变量 337 项、API_ROUTES.md 存在、迁移命名规范。

**确认不一致并修正（13 处）**：

| # | 文件 | 修正 |
| --- | --- | --- |
| 1 | `AGENTS.md` 0.3 基线 | 1302/247/68（diagrams 130+38）→ 1487/271/92（149+57，2026-12-03） |
| 2 | `AGENTS.md` 0.3 第 4 条引用链 | 保持（缺口 0 实测仍成立） |
| 3 | `AGENTS.md` 附录 A 第一阶段段 | “13 个子项目/10 个运行模块” → “14 项（11 运行模块 + 3 例外，knowledge 落地后）” |
| 4 | `AGENTS.md` 附录 A 表格 | “聚合十个运行模块” → “聚合 11 个运行模块” |
| 5 | `.trae/rules/project_rules.md` L66（本地镜像） | SVG=217/MMD=68 → 271/92，与 AGENTS.md 对齐 |
| 6 | `docs/README.md` L187 | “200+ 张 SVG” → “270+ 张” |
| 7 | `docs/README.md` L304 | “265/86（2026-11-28 基线）” → “271/92（2026-12-03 基线）” |
| 8 | `README.md` 分组与父链段 | “原有 13 个子项目仍继承” → “14 项（knowledge 落地后）”；“35 个原 JAR” → “37 个 JAR 模块” |
| 9 | `pom.xml` modules 注释 | “十个运行模块” → “11 个运行模块”（仅注释，无构建语义） |
| 10 | `docs/04-development/development-standards.md` L112 | 13/10 → 14 项/11（同口径） |
| 11 | `docs/02-architecture/legacy/system-architecture.md` L69 | “10 个运行模块共 13 个 parent” → “11 个运行模块共 14 个 parent” |
| 12 | `scripts/governance/verify-docs.sh` | 基线门槛 SVG≥247/MMD≥68 → ≥271/≥92（注释注明采集日期） |
| 13 | `docs/reference/ai-knowledge/README.md` L15 | 去除字面私有目录路径（消除 `check-doc-refs` 唯一 WARN，保留跨仓导航语义） |

**明确不改**：历史归档（`docs/08-project-management` 既有计划/交付记录、`CHANGELOG.md`、`docs/archive/ai-sessions`、`docs/08-project-management/reports/legacy`，按治理规范 §3.6 不改正文）；`docs/02-architecture/architecture-overview.md`（已正确）；`docs/diagrams/README.md`（登记型索引，已声明非总数）；测试代码（全仓核查无断言引用过时计数；`@since 1.3.2` 为既定“下一发布版注释口径”）；`build-manifest.yaml`/`release.sh`/`.env.example`/`Containerfile`（与代码一致且有门禁锁定）。

**治理连带**：计划正文按 §0.2/§0.4 迁入 `docs/plans/2026-12-03-docs-config-code-alignment-plan.md` 并登记 `docs/plans/README.md`；`.trae/documents/` 原位留 `MIGRATED.md` 指针（消除“私有目录疑似存放业务正文”告警）。

## 3. 验证结果（真实执行）

| 门禁 | 结果 |
| --- | --- |
| `verify-docs.sh --strict` | ✅ 0 项问题（修复前 2 项：check-doc-refs WARN + 计划正文位于私有目录） |
| `check-doc-refs.sh` | ✅ 0 项（修复前 1 项 WARN） |
| `check-doc-layout.sh` | ✅ 0 项 |
| `check-doc-consistency.sh` | ✅ 0 错误 0 警告 |
| `check-doc-links.sh` | ✅ 908 md + 17 HTML / 4161 链接 / 断裂 0 |
| `git diff --check` | ✅ 干净 |
| `mvnd -T4 -B clean verify` | ✅ **45/45 BUILD SUCCESS**，25:32 min，完成 2026-12-03T14:39:39+08:00 |
| `generate-test-report.sh` | ✅ 单元 6310 + 集成 413 = 6723 用例，0 失败 / 0 错误 / 34 跳过；重复 testcase 告警 4 条（`BaseEntityTest` 已知存量，与 2026-11-22 报告同口径） |

跳过项全部为环境依赖（TC/双库 9、RocketMQ 13、外部环境 5、system 集成 5、auth/office 各 1），如实披露不记为通过。测试报告快照：[2026-12-03 全量验证报告](../06-testing/2026-12-03-full-verify-report.md)（构建产物 `target/reports/summary/test-report.md` + `test-summary.json` 不入库）。

## 4. 未验证项与回滚

- 未验证：无（本轮为纯文档/脚本对齐，无生产代码逻辑变更；全量门禁已覆盖）。
- 回滚：按文件 `git revert` 本轮三类提交即可；`verify-docs.sh` 门槛回退仅影响告警阈值，不影响构建。

## 5. 提交

一类一提交，均含 `memory:` 标记指向台账 #194：

1. `docs(align):` 文档计数口径对齐（AGENTS/镜像/README/docs 各处 + ai-knowledge 指针 + 任务盘/记录/报告归档）。
2. `chore(scripts):` verify-docs.sh 基线门槛 271/92（+pom 注释、计划迁入 docs/plans）。
3. `docs(test):` 2026-12-03 全量验证报告归档与索引登记。
