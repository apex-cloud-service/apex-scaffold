# 计划：项目交付合规评审与整改（BE-087）

## Context

你要求按项目管理与交付标准评审全仓文档、脚本、配置文件，补齐缺失并整改不符合项。本轮的「标准」取自仓库自身：`AGENTS.md` 第 0 章、`docs/specs/project-governance.md`、`docs/08-project-management/delivery/`（交付九篇）、`scripts/governance/README.md`。

Plan 模式下不能执行脚本和 git，以下结论全部来自只读核对（逐文件阅读 + `ls`/`grep` 实测），门禁实跑放在执行阶段第 1 步。

前几轮（BE-083/084/086）已对齐「文档↔代码计数」并补齐模块 README。但**交付标准文档自身仍冻结在 2026-10-30 的 `b8e5733`/`main` 基线**，发布包、CI 与规范条款之间还有多处脱节。

## 已确认的差距

| 领域 | 不符合 / 缺失 | 证据 |
| --- | --- | --- |
| 交付文档集 | 基线写 `b8e5733`（`main`，该分支已于 11-16 删除）；「叶子目录仍在根级」与 11-14 物理归位相反；模块数 42/43；DB 基线 4 处过期；缺 Helm、聚合服务、知识库运行依赖 | `delivery/delivery-scope.md` §2/§4/§5；实测 system V92、auth V66、office V11、knowledge V2 |
| 交付文档集 | 交付物 §1.1 清单无聚合服务却把 job/masking 列为标准件；「13 条告警规则」未计 8 条能力 SLO；公钥「未入库」的说明已被 R-03 修复推翻 | `deliverables.md` §1/§2/§5；`config/monitoring/prometheus/` 实测 13 + 8 |
| 交付文档集 | 引用不存在的 `FeignContractSignatureTest`，称契约为「Feign 接口」；主代码无 `@FeignClient`，AGENTS 明确不引入 Feign | `requirements-traceability.md:62`、`change-control.md:130,149`；`find` 无此测试类 |
| 交付文档集 | 风险登记滞后：R-09 两份旧清单已标注历史、R-03 公钥已入库、R-08 工作区已干净，状态仍为开放/待提交 | `risk-register.md`；`DELIVERY_CHECKLIST.md:7`、`project-delivery-checklist.md:10` |
| 交付文档集 | 文档门禁清单缺治理脚本与 preflight；测试资产表停在 607 类且缺 7 个模块；最新全量验证证据（12-03）未引用 | `quality-plan.md` §3.3/§5/§6 |
| 治理规范 | 图表基线 1302/247/68 与 AGENTS 的 1487/271/92 不一致；根目录门面清单缺 `SECURITY.md`/`NOTICE`；§8 脚本表缺 5 个脚本；私有目录清单缺 `.freebuff/` | `project-governance.md` §3.5/§3.7/§5.1/§8/§10/§11 |
| 治理脚本说明 | 门槛仍写 217/68（脚本实际 271/92）；「存量 30 个缺口」「BE-017 阻断项」已过期；verify-docs 实际 9 项只列 7 项 | `scripts/governance/README.md:21-22,44-45` |
| 发布包 | `podman-compose.yml:9` 指引 `cp .env.example .env`，但包内没有 `.env.example`；`SECURITY.md`、`NOTICE`、`charts/` 均未入包 | `release.sh:107-143` |
| CI | JDK 未固定（`'21'`）；PMD `\|\| true` 吞失败；`release` job 因触发器只有 `branches` 永不运行，且用 `-DskipTests` 打包；治理脚本 `--strict` 规范要求进 CI 但零接线 | `ci-cd.yml:12,56,291-339`；`grep` workflows 无任何治理脚本 |
| CI | `frontend-ci.yml` 指向本仓不存在的 `apex-admin-web/`；`doc-link-check.yml` 路径过滤漏根级门面文档；`doc-consistency-check.yml` 把脚本自身当报告上传 | 三个 workflow 文件 |
| 门面文档 | CONTRIBUTING：`upstream/main`、`your-email@example.com`、覆盖率 70%（POM 门禁为 60/50）、`cd /Users/work/...`、发布流程含「上传 Maven Central」且无完整门禁 | `CONTRIBUTING.md:58,71,107,232,296-297,303` |
| 门面文档 | CODE_OF_CONDUCT 举报邮箱为占位；CHANGELOG 停在 1.3.1（2026-09-04）；README 无知识库能力、无安全/贡献/治理入口；MEMORY-CARD 指向已被取代的目录规范 | `CODE_OF_CONDUCT.md:37`；`MEMORY-CARD.md:55` |
| PR 模板 | 允许 `@Resource` 字段注入（违反红线 0.5.3）；无依据的 `bias` 检查项；OpenAPI 清单只适用 system 集中式 Customizer；缺治理检查 | `.github/PULL_REQUEST_TEMPLATE.md:19-37` |
| Helm | chart 无 `README.md`/`.helmignore`；全仓无 `helm install` 文档；部署指南无 K8s/Helm 章节 | `charts/apex-scaffold/`；`grep` 无命中 |
| 运维文档 | 客户交付文档含本机绝对路径约 50 处；`reactor-netty-metrics-guide.md` 仍用归位前路径 `apex-gateway/...`；3 个 config 顶层模板无任何文档登记；Seata 模板缺省密钥未列入生产必改项 | `deployment.md:156`、`maintenance-scripts-guide.md`、`reactor-netty-metrics-guide.md:50,234,250`、`config/seata/server.yml:92` |

## 角色与边界

- R0 / 执行：ZCode（本会话，共享 checkout 串行单写）；复核 R5：独立子代理（只读取证 + 跑治理脚本，不参与执行）。
- 基线：`dev` 当前 HEAD（快照 `4469936e`，执行时 `git rev-parse --short HEAD` 复核）。
- 禁止触碰：Java 源码、`pom.xml`、Flyway 迁移、图表（SVG/MMD）、他人私有目录、`target/`、历史归档正文。
- 写入范围：`docs/08-project-management/delivery/`、`docs/specs/project-governance.md`、`AGENTS.md` 第 0 章（最小同步）、`scripts/governance/`、`scripts/release/`、根级门面文档、`.github/`、`charts/apex-scaffold/`、`k8s/README.md`、`docs/05-operations/` 涉事文档、任务盘/记录/台账。
- 全局集成租约 `NOT_REQUIRED`（串行单任务）。

## 执行批次（每批一笔提交，均在本地 `dev`，不推送）

**0. 登记与取证**
- 在 `docs/tasks/project-tasks.md` 登记 BE-087（执行时先确认编号未被占用）。
- 实跑全部门禁并保存原始输出：`verify-docs --strict`、`check-doc-layout --strict`、`check-doc-refs --strict`、`check-doc-consistency`、`check-doc-links`、`check-memory-sync`、`audit-backend-rules --strict`、`check-helm-chart`、`check-service-data-ownership --strict`、`report-doc-orphans`、`apex-preflight --fast`。门禁新暴露的问题并入差距清单。

**1. 评审记录**
- 新建 `docs/reviews/2026-12-05-delivery-compliance-review.md`（上表 + 实测证据 + 不改动项），登记到 `docs/reviews/README.md`。

**2. 交付文档集对齐**（`docs(delivery)`）
- `delivery-scope.md`：基线改 `dev` HEAD；物理归位表述；44/45；DB 七域版本；运行依赖补 `apex_knowledge`、Meilisearch、EMQX；§7 追加本次复核行。
- `deliverables.md`：§1.1 改为 8 个标准 JAR + 三个可选模块；§1.2/§2 补 `SECURITY.md`、`NOTICE`、`.env.example`、`charts/`、k8s 新增清单、Helm 行；告警规则 13 + 8；§5 公钥说明改为已修复并指向校验脚本。
- `requirements-traceability.md`：移除 Feign 表述与不存在的测试；DEV-003 证据改为 `WorkflowEventContractTest`、`RouterOpenApiCoverageTest`（执行时复核 `BaseEntity` 结论）。
- `quality-plan.md`：门禁表补治理脚本与 preflight；按模块重测 `*Test.java` 数量（37 个 JAR 模块）；引用 12-03 全量验证报告；写明 CI 覆盖边界。
- `risk-register.md`：R-03/R-08/R-09 关闭，R-10 更新目录清单；新增 R-11 OpenAPI 快照停在 1.2.0；重算汇总表。
- `change-control.md`：迁移域补 integration/knowledge；契约表述去 Feign；契约门禁改引 `check-api-contract-gate.sh`；生产必改项补 `SEATA_SECURITY_SECRET_KEY`；提交与发布流程对齐 `memory:` 尾注与 `dev → master/test` 模型。
- `acceptance-plan.md`、`handover-checklist.md`、`delivery/README.md`：告警规则数、可选能力补知识库与设备接入、迁移域数量、治理门禁与校验脚本条目、目录规范指针改指 AGENTS §0.2。

**3. 治理规范与脚本说明同步**（`docs(governance)` + `chore(scripts)` 分两笔）
- `project-governance.md` 升 v1.3：§3.5 基线 1487/271/92（顶层 149 + 57）、§3.7 门面清单、§5.1 私有目录、§8 脚本表、§10/§11 数字，末尾追加「§13 同步记录」（不改写既有章节的执行记录）。
- `scripts/governance/README.md`：门槛、缺口、已知结论、verify-docs 第 8–9 项。
- `scripts/governance/verify-docs.sh` 第 4 项私有目录列表补 `.freebuff .claude .agents .ai`。
- `AGENTS.md` 第 0 章仅在事实变化处最小同步；附录 A 不动。

**4. 发布包与校验脚本**（`chore(release)`）
- `release.sh`：入包 `SECURITY.md`、`NOTICE`、`.env.example`、`charts/`；同步头注释产出清单。
- 新增 `scripts/release/verify-distribution.sh`（复用 `scripts/lib/common.sh`）：实现交付物清单 §5 的 10 项校验 + 8 个 JAR 唯一 + 门面文件与 chart README 存在；登记到 `scripts/release/README.md` 与 `scripts/README.md`。

**5. 门面文档**（`docs(facade)`）
- `CONTRIBUTING.md`：`upstream/dev`；JDK/mvnd 固定版本；覆盖率 60/50；发布流程对齐 `change-control.md`（删 Maven Central）；补治理章节（任务登记、台账与 `memory:` 尾注、钩子、preflight、文档归位）；`cd apex-scaffold`；邮箱 `anqli@outlook.com`。
- `CODE_OF_CONDUCT.md:37`：替换为 `anqli@outlook.com`。
- `README.md`：项目能力补知识库；新增「安全、贡献与治理」入口（`SECURITY.md`、`CONTRIBUTING.md`、`CODE_OF_CONDUCT.md`、`NOTICE`、`CHANGELOG.md`）；文档入口补 Helm/K8s。
- `CHANGELOG.md`：在 `[1.3.1]` 之上新增 `[Unreleased]`，按 Added/Changed/Fixed 归纳自 1.3.1 起的交付内容，只取 `MEMORY-CARD.md` §6 与台账有提交哈希的事实；历史条目一字不动。
- `MEMORY-CARD.md` §4.6：指针改指 `AGENTS.md` 第 0 章与治理规范。

**6. CI 与 GitHub 配置**（`ci`）
- `ci-cd.yml`：三个 job 改用 `release.yml`/`doc-link-check.yml` 已实跑通过的同款 SDKMAN 安装写法固定 JDK；PMD 去掉 `|| true`；删除永不触发的 `release` job。
- `doc-consistency-check.yml`：新增治理门禁 job（verify-docs / layout / refs 三个 `--strict` + `check-helm-chart` + `check-service-data-ownership --strict`）；修正报告上传内容。
- `doc-link-check.yml`：路径过滤补根级门面文档、`.gitignore`、检查脚本自身。
- `release.yml`：打包后对三档各调 `verify-distribution.sh`。
- 删除 `frontend-ci.yml`。
- 新增 `.github/dependabot.yml`（maven + github-actions，每周，只提 PR）。
- 新增 `.github/ISSUE_TEMPLATE/`（`bug_report.yml`、`feature_request.yml`、`config.yml`）。
- 新增 `.github/CODEOWNERS`：owner 用只读 `gh api` 查组织 `apex-cloud-service` 的真实团队/管理员后填写；查不到或 gh 未登录则停下来问你，不写猜测值。
- `PULL_REQUEST_TEMPLATE.md`：构造器注入、删 `bias` 项、OpenAPI 清单通用化（保留 system 集中式例外说明）、补治理检查段。

**7. Helm 与运维文档**（`docs(ops)`）
- 新增 `charts/apex-scaffold/README.md`（用途、前置条件、values 表、校验命令——全部取自 `values.yaml` 与 `check-helm-chart.sh` 的实际约束）和 `.helmignore`。
- `k8s/README.md` 增加 Helm 小节，链接到 chart README（正文只存一份）。
- `docs/05-operations/configuration.md` 增加 `config/` 顶层模板文件登记表（4 个文件，先读各文件头注释确认用途）。
- `reactor-netty-metrics-guide.md` 修正归位前路径。
- 客户交付与门面文档中的 `/Users/work/apex-scaffold` 改为 `<仓库根目录>` 或 `/path/to/apex-scaffold`（`MEMORY-CARD.md` 与治理规范 §5.3 的本机命令除外）。

**8. 收尾**（`docs(governance)`）
- 新建 `docs/records/2026-12-05-be087-delivery-compliance.md`，登记索引。
- 台账 `07-change-memory.md` 追加 #198；任务盘流转 `待复核 → 已完成`。

## 验证

| 项 | 命令 | 期望 |
| --- | --- | --- |
| 治理门禁 | 批次 0 的全部门禁复跑 | verify-docs/layout/refs `--strict` 均 0 项；孤岛数不高于 479 |
| 脚本语法 | `bash -n` 覆盖全部改动脚本；`zsh -n scripts/release/release.sh` | 无错误 |
| Workflow 语法 | Python `yaml.safe_load` 解析全部 workflow / dependabot / issue 表单 | 可解析；触发器与 job 依赖自洽 |
| 发布包端到端 | `source scripts/build/init-build-env.sh && ./scripts/release/release.sh standard`，再 `verify-distribution.sh dist/<包>.zip` | 10 项校验全过；包内含 `.env.example`、`SECURITY.md`、`NOTICE`、`charts/`，无私钥 |
| 本地 PMD | `mvnd -T4 -B pmd:check` | 0 违规（通过后才去掉 CI 的 `\|\| true`） |
| 完整回归 | `mvnd -T4 -B clean verify`（后台，约 25 分钟） | 45/45 BUILD SUCCESS，`Failures: 0 / Errors: 0` |
| 其他 | `git diff --check`；`check-doc-links.sh` | 干净；0 断裂 |
| R5 | 独立子代理按 §4.10 复核并抽样实证 | `APPROVE` 或必须修项清零 |

## 不改动项（仅登记）

- 历史归档正文、图表资产（本轮不新增也不修改任何 SVG/MMD）。
- `scripts/` 根级 11 个兼容转发壳（既有裁决保留）。
- 两份内容相同的 `phase-2-3-delivery-checklist.md`（08 根与 checklists/）：执行时 `cmp` 确认后只登记。
- OpenAPI 快照重新导出：需要运行中的服务栈，登记为 R-11。

## 未验证与风险

- **CI 改动本地无法验证**：JDK 固定、PMD 阻断、治理门禁 job、发布包校验接线均需推送后实跑。若你授权推送，我会在推送后跟进首轮运行结果。
- CODEOWNERS 是否生效取决于 owner 是否对仓库有权限，需在 GitHub 上确认一次。
- `[Unreleased]` 只归纳有提交哈希可查的事实，不逐条还原 197 条台账。
- 回滚：逐笔 `git revert`；脚本与 CI 改动均不影响运行时行为。
