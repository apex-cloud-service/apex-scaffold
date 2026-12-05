# 2026-12-05 项目交付合规评审（BE-087）

> 评审对象：全仓文档、脚本、配置文件
> 基线：`dev` @ `4469936e`（工作区干净）
> 评审依据：`AGENTS.md` 第 0 章、[项目治理规范](../specs/project-governance.md)、[交付文档集](../08-project-management/delivery/README.md)、[治理脚本说明](../../scripts/governance/README.md)
> 执行 / R0：ZCode；独立复核：R5 子代理（结论见[变更记录](../records/2026-12-05-be087-delivery-compliance.md)）
> 计划：[2026-12-05-delivery-compliance-plan.md](../plans/2026-12-05-delivery-compliance-plan.md)

## 1. 评审范围与方法

本轮回答两个问题：**标准文档自身是否仍与现状一致**；**文档、脚本、配置是否满足标准**。前几轮（BE-083/084/086）已对齐「文档↔代码计数」并补齐模块 README，本轮聚焦此前未覆盖的交付标准文档、发布包、CI 与治理工具链。

方法：逐文件阅读标准与被审文件；事实以 `ls`/`grep`/`find` 与源码、配置实测为准；门禁脚本在基线上实跑并保存原始输出（`/tmp/be087-gates/`，本机临时目录，不入库）。审计类结论均经至少一处源文件位置抽样核对，不以文档转述为据。

### 1.1 基线门禁实跑结果（整改前）

| 门禁 | 结果 | 说明 |
| --- | --- | --- |
| `verify-docs.sh --strict` | **1 项** | 私有目录存有本会话计划正文（121 行），违反私有目录边界 |
| `check-doc-layout.sh --strict` | 0 项 | 通过 |
| `check-doc-refs.sh --strict` | 0 项 | 通过 |
| `audit-backend-rules.sh --strict` | 0 阻断 | 通过 |
| `check-doc-consistency.sh` | 0 错误 0 警告 | 通过 |
| `check-doc-links.sh` | 954 md + 17 HTML / 4331 链接 | 仅 2 条为本任务待建评审记录的链接（任务盘登记先行） |
| `report-doc-orphans.sh` | md 857（README 45）/ 被索引 565 / 孤岛 479 | 与 BE-084 收口数一致 |
| `check-helm-chart.sh` | 静态校验通过 | 本机未装 helm，语义渲染「未验证」 |
| `check-service-data-ownership.sh --strict` | **27 项** | 见 §2.4 |
| `apex-preflight.sh --fast` | **FAIL=1** | 见 §2.4 |
| `check-memory-sync.sh` | 无暂存改动 | 不适用 |

## 2. 不符合与缺失清单

严重度：**P1** 违反规范条款或直接导致交付失败；**P2** 交付标准文档失真或工具链脱节；**P3** 可读性与可移植性。

### 2.1 交付文档集（`docs/08-project-management/delivery/`）

九篇文档是「交付核对以本目录为准」的现行标准，但整体冻结在 2026-10-30 的 `b8e5733`（`main`）基线。`main` 分支已于 2026-11-16 删除。

| # | 严重度 | 文件 | 问题 | 实测依据 |
| --- | --- | --- | --- | --- |
| D1 | P1 | [delivery-scope.md](../08-project-management/delivery/delivery-scope.md) | 基线写 `b8e5733`（`main`）；「所有叶子目录、资源和 target 仍在根级」与 2026-11-14 物理归位相反；模块数 42/43 | `README.md` 分组说明：递归 44、reactor 45，叶子位于各分组父目录下 |
| D2 | P1 | 同上 §4 | DB 基线 4 处过期：system V91、auth V64、office V10、knowledge V1；正文称「六个业务域」而表列七域 | 迁移目录实测：system `V92__drop_orphan_domain_tables.sql`、auth `V66__normalize_auth_datetime_columns.sql`、office V11、knowledge `V2__document_cleanup_lifecycle.sql` |
| D3 | P2 | 同上 §5 | 运行依赖缺 `apex_knowledge`、Meilisearch、EMQX | `README.md` 服务端口与数据边界表 |
| D4 | P1 | [deliverables.md](../08-project-management/delivery/deliverables.md) §1.1 | 标准 JAR 清单无 `apex-aggregation-service`，却把可选的 job/masking 列为标准件 | `release.sh:61` `SERVICES` 数组 8 项含聚合服务 |
| D5 | P1 | 同上 §1.2、§2 | 发布包内容表缺 `.env.example`、`SECURITY.md`、`NOTICE`、`charts/`、k8s 新增清单 | `release.sh:107-143`；`charts/apex-scaffold/` 存在 |
| D6 | P2 | 同上 §2、[acceptance-plan.md](../08-project-management/delivery/acceptance-plan.md) G-02 | 「13 条告警规则」未计入 8 条能力 SLO 规则 | `config/monitoring/prometheus/alert-rules.yml` 13 条 + `capability-slo.rules.yml` 8 条 |
| D7 | P1 | 同上 §5 | 「公钥未纳入版本控制」的基线问题说明已被 R-03 修复推翻 | `.gitignore` 含 `!config/license/public.key` 等三条例外 |
| D8 | P1 | [requirements-traceability.md](../08-project-management/delivery/requirements-traceability.md):62、[change-control.md](../08-project-management/delivery/change-control.md):130,149 | 引用不存在的 `FeignContractSignatureTest`，称跨服务契约为「Feign 接口」 | `find` 全仓无该测试类；主代码无 `@FeignClient`；AGENTS 明确「不引入 Feign」 |
| D9 | P2 | [risk-register.md](../08-project-management/delivery/risk-register.md) | R-03/R-08/R-09 处置已完成但状态仍为开放或待提交；R-10 目录清单含已不存在的 `docs/commercial/` | 两份旧清单首段已标注历史并指向本目录；`git status --porcelain` 无输出 |
| D10 | P2 | [quality-plan.md](../08-project-management/delivery/quality-plan.md) §3.3、§5、§6 | 文档门禁缺治理脚本与 preflight；测试资产表停在 607 类且缺 7 个模块；未引用 2026-12-03 全量验证证据 | 实测 `*Test.java` 771 个（37 个 JAR 模块）；[全量验证报告](../06-testing/2026-12-03-full-verify-report.md) |
| D11 | P2 | [handover-checklist.md](../08-project-management/delivery/handover-checklist.md)、[README.md](../08-project-management/delivery/README.md) | 迁移域数量、可选能力清单滞后；目录规范指针指向已被取代的 `DOCS_STRUCTURE_STANDARD.md` | 该文件首段自述「历史快照（已被取代）」 |

### 2.2 治理规范与治理工具

| # | 严重度 | 文件 | 问题 | 实测依据 |
| --- | --- | --- | --- | --- |
| G1 | P1 | [project-governance.md](../specs/project-governance.md) §3.5、§8、§10、§11 | 图表基线 1302 文件 / 247 SVG / 68 MMD，与 `AGENTS.md` §0.3 的 1487 / 271 / 92 不一致；规范声明「两者同步维护，冲突以 AGENTS 为准」，实际未同步 | `verify-docs.sh` 门槛已是 271/92 |
| G2 | P2 | 同上 §3.7、§5.1、§8 | 根目录门面清单缺 `SECURITY.md`、`NOTICE`；私有目录清单缺 `.freebuff/`；§8 脚本表缺 5 个脚本 | `.gitignore` 私有目录区块；`scripts/governance/` 实有 10 个脚本 |
| G3 | P2 | [scripts/governance/README.md](../../scripts/governance/README.md) | 门槛仍写 217/68；「存量 30 个缺口」「BE-017 阻断项」已过期；`verify-docs` 实际 9 项只列 7 项 | 与脚本实际逻辑逐项比对 |
| G4 | P1 | [apex-preflight.sh](../../scripts/dev/apex-preflight.sh):69 | AGENTS 附录 A 哈希仍钉在 2026-11-16 的 `aa0c25fc…`；其后 `3db5a2dc`（2026-12-03，BE-083）在原位同步了附录 A 的事实表述但未重钉，预检自该提交起 FAIL。本条初稿曾写成「五次已授权提交」，逐提交核对后更正：其余提交只动了第 0 章 | 基线实测 `tail -n 306` 哈希为 `2747ea02…`，行数仍为 306 |
| G5 | P2 | 同上:149-155 | 图表基线 247/68，与 `verify-docs.sh` 的 271/92 不一致 | 同上 |
| G6 | P2 | [check-service-data-ownership.sh](../../scripts/governance/check-service-data-ownership.sh):83 | 数据源判定正则 `spring:[[:space:]]*$\|datasource:` 命中所有 `application.yml` 的顶层 `spring:`，无数据库的 aggregation/job/masking 被误报 | 三个服务资源目录无 `datasource`/`r2dbc`/`jdbc` 声明 |
| G7 | P2 | 同上:100-104 | 只统计 `CREATE TABLE`，同一迁移链内已被后续版本删除的表仍计为「被定义」；system 链 23 张由 V92 删除的孤儿域表全部误报为跨服务重复 | 23 张表与 `V92__drop_orphan_domain_tables.sql` 的 `DROP TABLE` 清单逐一比对，全部命中 |
| G8 | P1 | `verify-docs.sh` 第 4 项 | 私有目录边界检查只覆盖 5 个目录，`.freebuff/`、`.claude/`、`.agents/`、`.ai/` 未纳入 | `AGENTS.md` §0.4 |

### 2.3 发布包与 CI 配置

| # | 严重度 | 文件 | 问题 | 实测依据 |
| --- | --- | --- | --- | --- |
| C1 | P1 | [release.sh](../../scripts/release/release.sh):107-143 | 包内无 `.env.example`，而随包的 `podman-compose.yml:9` 指引 `cp .env.example .env`；`SECURITY.md`、`NOTICE`、`charts/` 亦未入包 | 脚本 `cp` 清单 |
| C2 | P1 | [ci-cd.yml](../../.github/workflows/ci-cd.yml):12 | JDK 为 `'21'`，未固定 `21.0.13.0+9-tem`；`release.yml` 与 `doc-link-check.yml` 已用 SDKMAN 固定 | `AGENTS.md` §0.5 第 9 条 |
| C3 | P1 | 同上:56 | `mvnd pmd:check \|\| true` 吞掉 PMD 失败 | `AGENTS.md` §0.6 第 5 条 |
| C4 | P2 | 同上:291-339 | `release` job 仅在 `refs/tags/v*` 运行，但工作流 `on.push` 只声明 `branches`，标签推送不触发，该 job 永不执行；其内容（`-DskipTests` 打包后直传 JAR）与交付物清单相悖 | GitHub Actions `branches` 过滤语义 |
| C5 | P1 | `.github/workflows/` 全部 | 规范要求治理脚本 `--strict` 进 CI，实际零接线 | `grep` 无任何治理脚本引用 |
| C6 | P2 | `.github/workflows/frontend-ci.yml` | 指向本仓不存在的 `apex-admin-web/`，仅手动触发且必然失败 | `AGENTS.md`：仓库不包含前端源码 |
| C7 | P3 | [doc-link-check.yml](../../.github/workflows/doc-link-check.yml)、[doc-consistency-check.yml](../../.github/workflows/doc-consistency-check.yml) | 路径过滤漏根级门面文档；后者把检查脚本自身当报告上传 | 文件内容 |
| C8 | P1 | [release.sh](../../scripts/release/release.sh):63（基线行号） | `-pl` 模块列表用 zsh 嵌套替换 `${(j:,:)${SERVICES/#/:}}` 拼接，数组先被压成字符串，结果只有第一个模块带冒号、其余空格分隔，mvnd 直接报 `required projects do not exist`，**发布脚本在基线上无法完成打包**；标签触发的发布流水线会失败。该表达式自提交 `be2838a1` 起存在，因从未推送标签而未被发现 | 基线实测复现（`zsh 5.9` 下输出 `:apex-system-service apex-auth-service …`）；执行计划的发布包端到端步骤时首次暴露 |

### 2.3.1 同类写法的其他脚本（仅登记，不在本轮修改）

| 文件 | 现象 | 处置 |
| --- | --- | --- |
| `scripts/test/verify-middle-platform.sh:74` | 定向模式 `-pl "${(j:,:)${(ps:,,:)3/#/#:}}"`，实测输入 `a,b,c` 输出 `#:a,b,c`，不是合法的模块列表 | 登记任务卡 **BE-089**（待规划）：确认预期语义后修复并实跑定向模式 |

### 2.4 门禁新暴露的真实缺陷（不在本轮修复范围）

| # | 严重度 | 问题 | 处置 |
| --- | --- | --- | --- |
| N1 | P2 | `apex-gateway` 声明 R2DBC 数据源 `apex_gateway` 并写入 `sys_gateway_access_log`，但该表只由 system 迁移链 `V60` 创建于 `apex_system`，网关默认库无建表来源，V92 清理亦未包含 | 登记任务卡 **BE-088**（待规划，需先出方案）；风险登记册 R-12；门禁中以 `[KNOWN]` 例外展示 |

### 2.5 门面文档与模板

| # | 严重度 | 文件 | 问题 |
| --- | --- | --- | --- |
| F1 | P1 | [CONTRIBUTING.md](../../CONTRIBUTING.md):58,71,107 | JDK 写「21+」；`cd /Users/work/apex-scaffold` 本机路径；`git rebase upstream/main`（分支已删除） |
| F2 | P1 | 同上:232 | 覆盖率目标「≥ 70%」与父 POM JaCoCo 门禁（行 60% / 分支 50%）冲突 |
| F3 | P2 | 同上:296-297 | 发布流程含「上传 JAR 到 Maven Central（可选）」，且无完整门禁、无分支模型、无台账登记 |
| F4 | P1 | 同上:303、[CODE_OF_CONDUCT.md](../../CODE_OF_CONDUCT.md):37 | 联系邮箱为占位 `your-email@example.com` |
| F5 | P2 | [README.md](../../README.md) | 项目能力无知识库；无安全、贡献、行为准则、第三方声明与治理入口 |
| F6 | P2 | [CHANGELOG.md](../../CHANGELOG.md) | 最新条目停在 `[1.3.1] - 2026-09-04`，其后交付内容无记录；交接清单要求「CHANGELOG 已记录本次版本变更」 |
| F7 | P3 | [MEMORY-CARD.md](../../MEMORY-CARD.md):55 | 硬约束第 6 条指向已被取代的 `DOCS_STRUCTURE_STANDARD.md` |
| F8 | P1 | [PULL_REQUEST_TEMPLATE.md](../../.github/PULL_REQUEST_TEMPLATE.md):35 | 「使用构造器注入或 `@Resource`」——`@Resource` 字段注入违反红线 §0.5 第 3 条 |
| F9 | P3 | 同上:19-37 | OpenAPI 清单只适用 system 集中式 Customizer；无依据的 `bias` 检查项；缺治理检查 |

### 2.6 Helm 与运维文档

| # | 严重度 | 文件 | 问题 |
| --- | --- | --- | --- |
| H1 | P2 | `charts/apex-scaffold/` | chart 无 `README.md`、`.helmignore`；全仓无 `helm install` 文档；部署指南无 Kubernetes / Helm 章节 |
| H2 | P3 | `docs/05-operations/deployment.md:156`、`maintenance-scripts-guide.md`、`docs/00-getting-started/examples-summary.md:520` 等 | 客户交付文档含本机绝对路径 `/Users/work/apex-scaffold` 约 50 处 |
| H3 | P3 | `docs/05-operations/reactor-netty-metrics-guide.md`:50,234,250 | 既含本机路径，又使用归位前的 `apex-gateway/...` 路径 |
| H4 | P3 | `config/` 顶层 | 四个顶层模板文件（`feature-toggle-example.yml`、`rocketmq-prod.yml`、`office-platforms.env.example`、`pmd-exclude.properties`）无集中登记表；其中 `feature-toggle-example.yml` 仅被历史计划引用 |
| H5 | P3 | `config/seata/server.yml`:92 | `seata.security.secretKey` 模板缺省为公开默认值，未列入生产必改项 |
| H6 | P1 | `.gitignore`、`config/office-platforms.env.example` | 模板头注释称复制出的 `office-platforms.env`「已在 .gitignore 中排除」，实测 `git check-ignore` 未命中（现有规则只有 `.env` 与 `.env.*`）；按说明填入飞书、钉钉、企业微信真实密钥后会被 git 跟踪 |

## 3. 不改动项（仅登记）

| 项 | 理由 |
| --- | --- |
| 历史归档正文、`CHANGELOG.md` 既有条目 | 规范 §3.6：历史归档不改正文 |
| 图表资产 | §3.5 刚性保护；本轮不新增、不修改任何 SVG / MMD |
| `scripts/` 根级 11 个兼容转发壳 | 既有裁决保留（`scripts/README.md` 兼容入口说明） |
| `docs/08-project-management/phase-2-3-delivery-checklist.md` 与 `checklists/` 下同名文件 | 两份内容相同的 2026-09-14 历史清单；与 BE-084「零文件移动」裁决一致 |
| OpenAPI 快照重新导出 | 需要运行中的服务栈；登记为风险 R-11 |
| Java 源码、`pom.xml`、Flyway 迁移 | 不在本任务写入范围 |

## 4. 结论与后续动作

**结论：有条件通过。** 基线上交付标准文档、发布包、CI 与治理工具链共 43 项不符合与缺失（P1 19 项、P2 18 项、P3 6 项），其中 C1、C3、C8、G4、H6 会在真实交付、发布、提交或密钥管理环节直接生效。按[计划](../plans/2026-12-05-delivery-compliance-plan.md)分批整改后，由独立 R5 复核放行；N1 转 BE-088，`verify-middle-platform.sh` 的同类缺陷转 BE-089。

| 后续动作 | 任务 |
| --- | --- |
| 本清单 D/G/C/F/H 各项整改 | BE-087 |
| 网关访问日志库数据所有权收口 | BE-088（待规划，R0 待指定） |
| `verify-middle-platform.sh` 定向模式的模块列表拼接缺陷 | BE-089（待规划，R0 待指定） |
| 构建档位标识只由 `apex-system` 携带，其余 7 个服务 JAR 无法自证档位（整改中自查发现） | BE-090（待规划，R0 待指定） |
| CI 改动（JDK 固定、PMD 阻断、治理门禁 job、发布包校验接线）需推送后实跑验证 | BE-087 未验证项 |
