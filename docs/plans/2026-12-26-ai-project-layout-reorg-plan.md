# 双仓「AI 项目目录规范 v2」统一重构计划（待确认后执行）

> 范围：`/Users/work/apex-scaffold`（后端，dev 分支，工作区干净）与 `/Users/work/apex-admin-web`（前端，dev 分支，工作区干净）。
> 目标：按统一 AI 项目目录规范重整 `docs/`、`docs/diagrams/`、`scripts/` 与归档区；图表按类型分子目录并重命名为语义名；重写两仓及跨仓引用链接；同步治理条款与门禁脚本；不改变业务代码、构建与测试行为。
> 本文为执行前确认稿，**未获确认前不执行任何改动**。

---

## 一、现状盘点（2026-12-26 实测）

| 维度 | apex-scaffold | apex-admin-web |
| --- | --- | --- |
| docs 一级目录 | 25 个（编号 00–08 + 专题历史 `api/architecture/cache/reports/fix-reports/migration/_archive/archived` + 规范六目录 + `reference` + `diagrams`） | 14 个（`api/architecture/archived/delivery/diagrams/features/guides/notes/plans/records/reference/reviews/specs/tasks`） |
| docs 文件 | 1565（md 927 / svg 271 / mmd 92） | 288（md 148 / svg 70 / mmd 70） |
| 图表分布 | `docs/diagrams/` 顶层 149 svg + 57 mmd；`sequence/` 35+35；`_templates/` 4 svg；`_icon_sources/` 83 svg；`README.md` 仅部分登记 | `docs/diagrams/` 顶层 48+48；`_legacy/` 22+22；`README.md` 为命名规则说明 |
| scripts 一级分组 | 24 组 200 文件（其中 9 组职责游离：`backup/bench/codegen/datasource/diagnostics/init/keycloak/license/office`） | 10 组（`build/database/dev/governance/integration/performance/quality/security/verify`） |
| 门禁 | `scripts/governance/{verify-docs,check-doc-layout,check-doc-refs}.{sh,py}`、`scripts/dev/apex-preflight.sh`、`scripts/ci/check-doc-links.sh` | 同左 + `check-diagram-assets.sh`、`check-arch-baseline.sh` |
| 引用耦合 | 571 文件引用 `scripts/`；172 篇 md 引用 `docs/diagrams/` | 102 文件引用 `scripts/`；`package.json`/CI 引用 `scripts/*` |
| 跨仓引用 | 560 处指向 `apex-admin-web`（含 `docs/records|reference|specs|...`） | 169 处指向 `apex-scaffold`（含 `docs/architecture|02-architecture|03-api|records|...`） |
| 附录 A 冻结哈希 | 后 306 行 SHA-256 `2747ea02…`，仅引用 `scripts/ci/check-doc-links.sh`、`scripts/lib/common.sh`、`docs/05-operations/configuration.md`（本次均不移动） | 后 700 行 SHA-256 `9e9f3cda…`，引用 `docs/guides/deployment.md`、`docs/architecture/*.md`、`docs/api/README.md`、`docs/archived/...`、`scripts/database/menu-init.sql`、`scripts/quality/check-comments.mjs`、`scripts/verify/post-deploy-check.sh`（本次均移动，须改附录 A 并重钉哈希） |

---

## 二、目标规范：AI 项目目录规范 v2（两仓统一）

### 2.1 `docs/` 固定一级目录（白名单，不再新增其他一级目录）

| 类别 | 目录 | 说明 |
| --- | --- | --- |
| 编号体系（按内容存在） | `00-getting-started/`、`01-guides/`、`02-architecture/`、`03-api/`、`04-development/`、`05-operations/`、`06-testing/`、`07-commercial/`、`08-project-management/` | 权威落点：架构→`02-architecture`；接口→`03-api`；测试→`06-testing`；周期/交付→`08-project-management` |
| 规范六目录（必有） | `tasks/`、`specs/`、`plans/`、`records/`、`reviews/`、`notes/` | 任务大盘唯一入口 `tasks/project-tasks.md` |
| 受控参考（必有） | `reference/` | `ai-knowledge/` 记忆台账与知识库 |
| 图表资产（必有） | `diagrams/` | 仅放现行图；按类型子目录；根目录禁止直接放 `*.svg/*.mmd` |
| 归档总仓（必有） | `archive/` | 合并原 `_archive/`、`archived/`、`diagrams/_legacy/` 与历史报告 |

### 2.2 `docs/diagrams/` 目标结构（两仓一致）

```
docs/diagrams/
├── README.md                 # 按类型索引：文件 → 标题 → 来源文档
├── architecture/             # 系统/逻辑/物理/技术/功能架构、依赖、分层、拓扑（非部署）
├── deployment/               # 部署拓扑、运行拓扑、容器/Compose
├── flow/                     # 业务流、数据流、交互流（flow/upload/login/outbox/ingestion/SSE...）
├── sequence/                 # 时序图
├── er/                       # ER / 表结构
├── uml/                      # UML 类图 / 领域模型
├── state/                    # 状态机
├── module/                   # 模块/包结构
├── attachments/              # 文档附属图（按来源文档分组）
│   ├── plans/  specs/  reviews/
│   └── api/  architecture/  guides/  archived/     # admin-web 既有前缀图
├── _templates/               # 模板（保留，不重命名）
└── _icon_sources/            # 第三方图标源（保留，不重命名，不参与索引）
```

命名规则：去数字前缀（`^\d+[a-z]?_`）→ 全小写 → `_` 转 `-` → 合并连续 `-`；类型冗余后缀保留（如 `sequence/user-login-sequence`）；`.mmd` 与同名 `.svg` 必须成对同步移动/改名。

分类规则（按文件名关键字，先命中先归属；`.svg` 跟随其同名 `.mmd`，无 `.mmd` 的独立 SVG 按同规则分类）：

| 顺序 | 规则 | 目标 |
| --- | --- | --- |
| 1 | 前缀 `plans-` / `specs-` / `reviews-` | `attachments/plans|specs|reviews/` |
| 2 | 前缀 `api-` / `architecture-` / `guides-` / `mp-review-` / `archived-`（admin-web） | `attachments/api|architecture|guides|reviews|archived/` |
| 3 | 含 `uml` | `uml/` |
| 4 | 含 `_er_`/`tables_er`/`_tables` | `er/` |
| 5 | 含 `state_machine` 或 `state` | `state/` |
| 6 | 含 `sequence`（admin-web 另含 `workflow-` 前缀） | `sequence/` |
| 7 | 含 `flow` / `upload` / `sse` / `websocket` / `stream` | `flow/` |
| 8 | 含 `module`（模块结构） | `module/` |
| 9 | 含 `deployment` / `topology` / `runtime` / `docker_compose` / `podman` | `deployment/` |
| 10 | 其余（含 `architecture` / `overview` / `layered` / `dependency` / `cache` / `security` 等） | `architecture/` |

> 预览统计（按上述规则，仅统计 `.mmd`）：
> - scaffold 92 张：architecture 26、module 14、sequence 15、flow 12、uml 7、er 7、state 4、deployment 3、attachments/plans 1、attachments/specs 3。
> - admin-web 70 张：attachments/architecture 32、attachments/guides 10、attachments/reviews 9、attachments/archived 5、flow 6、attachments/api 2、attachments/specs 2、attachments/plans 1、architecture 2、state 1。
> - 执行时以脚本生成清单为准；重名冲突按 `-2`、`-3` 追加序号并在清单中登记。

### 2.3 `docs/` 归档区（两仓统一命名 `archive/`）

```
docs/archive/
├── README.md
├── legacy/            # scaffold：原 docs/_archive/（18 子目录 + 根文件，252 文件）
├── legacy-docs/       # admin-web：原 docs/archived/ 根下历史 md（10 篇）
├── ai-sessions/       # 两仓：原 docs/archived/ai-sessions/（含 zcode-plans/）
├── project-reports/   # admin-web：原 docs/archived/project-reports/
└── diagrams/          # admin-web：原 docs/diagrams/_legacy/（按类型子目录 + 重命名）
```

归档区按新结构整理：文件迁入后，**归档文档内的旧链接同样改写为新路径**（不再豁免 `_archive` 前缀）；历史语义不改写，只改路径。

### 2.4 `scripts/` 固定一级分组（两仓统一）

```
scripts/
├── README.md
├── build/        # 构建、打包、镜像、签名
├── dev/          # 开发辅助（预检、代码生成、格式、OpenAPI、本地脚本）
├── test/         # 单测/集成/E2E/性能/验收/领域冒烟
├── deploy/       # 部署与编排（含 keycloak 初始化）
├── ops/          # 运维（备份、监控、诊断、维护）
├── data/         # 数据库/数据源脚本
├── ci/           # CI 门禁与检查（doc links/contract/springdoc/quality/security）
├── governance/   # 治理自检（路径保持稳定，CI 与 hook 直接引用）
├── release/      # 发布与交付校验（含 license 生成）
├── lib/          # 公共函数库（路径保持稳定，附录 A 引用）
├── utils/        # 通用工具（图表渲染/校验、配置导出等）
└── archive/      # 历史脚本归档（冻结，不再修改；README 注明路径已过时）
```

- 每个一级分组必须有 `README.md`；`scripts/README.md` 为总索引。
- 稳定路径（本次不移动）：`scripts/build/init-build-env.sh`、`scripts/ci/check-doc-links.sh`、`scripts/lib/common.sh`、`scripts/governance/*`、`scripts/dev/apex-preflight.sh`、`scripts/release/verify-distribution.sh`、`scripts/utils/render-mermaid-svg.sh`。
- `scripts/archive/` 内脚本正文冻结，不追改内部旧路径（README 说明其为历史脚本）。

---

## 三、迁移映射表（old → new）

### 3.1 scaffold：docs 目录归并

| 原路径 | 新路径 | 说明 |
| --- | --- | --- |
| `docs/architecture/`（30 md + `_templates/` + `advanced-features/`） | `docs/02-architecture/legacy/` | 原样整体迁入，`README.md` 保留为 `legacy/README.md` |
| `docs/api/`（`job-pagination-api.md`、`README.md`） | `docs/03-api/legacy/` | 原样整体迁入 |
| `docs/cache/`（11 md + 1 json） | `docs/02-architecture/cache/` | 原 `README.md` 保留为 `cache/README.md` |
| `docs/reports/`（37 md + 2 子目录） | `docs/08-project-management/reports/legacy/` | 原样整体迁入（避开现有 `reports/README.md`） |
| `docs/fix-reports/`（2 文件） | `docs/records/fix-reports/` | 原样迁入 |
| `docs/migration/`（4 文件） | `docs/records/migration/` | 原样迁入 |
| `docs/_archive/`（252 文件，18 子目录） | `docs/archive/legacy/` | 原样整体迁入 |
| `docs/archived/ai-sessions/` | `docs/archive/ai-sessions/` | 含 `zcode-plans/` |
| `docs/00–08`、`tasks/specs/plans/records/reviews/notes/reference` | 不变 | 仅改写其中链接与 README 索引 |
| `docs/06-testing/{jwt-unification,middle-platform,virtual-thread-bench,jdk21-unified-auth,aggregation-todo-20261113}` | 不变 | 保留 topic 子目录 |
| `docs/08-project-management/{plans,features,checklists,workspace-governance,periodic-reports,delivery,quick-guides,reports}` | 不变 | 保留；`reports/legacy/` 为新增子目录 |
| `docs/diagrams/` 顶层 149 svg + 57 mmd、`sequence/` 35+35 | `docs/diagrams/{architecture,deployment,flow,sequence,er,uml,state,module,attachments/*}/` | 按 §2.2 规则分类 + 重命名；`_templates/`、`_icon_sources/` 不动 |
| `docs/diagrams/README.md` | 重写 | 按类型索引（文件 → 标题/来源文档） |

### 3.2 admin-web：docs 目录归并

| 原路径 | 新路径 |
| --- | --- |
| `docs/guides/`（7 文件，含 `MIGRATED.md`） | `docs/01-guides/` |
| `docs/features/`（5 文件） | `docs/01-guides/features/` |
| `docs/architecture/`（4 文件） | `docs/02-architecture/` |
| `docs/api/`（1 文件 `README.md`） | `docs/03-api/` |
| `docs/delivery/`（10 文件） | `docs/07-commercial/delivery/` |
| `docs/archived/ai-sessions/` | `docs/archive/ai-sessions/` |
| `docs/archived/project-reports/` | `docs/archive/project-reports/` |
| `docs/archived/` 根下 10 篇历史 md | `docs/archive/legacy-docs/` |
| `docs/archived/README.md` | 合并进 `docs/archive/README.md` |
| `docs/diagrams/` 顶层 48+48、`_legacy/` 22+22 | 现行 → `docs/diagrams/<类型>/`；历史 → `docs/archive/diagrams/<类型>/`（同规则重命名） |
| `docs/notes/plans/records/reference/reviews/specs/tasks` | 不变 |

> admin-web 编号体系仅建 `01-guides/`、`02-architecture/`、`03-api/`、`07-commercial/` 四个（无内容的编号目录不建空壳）。

### 3.3 scaffold：scripts 分组归并

| 原路径 | 新路径 |
| --- | --- |
| `scripts/backup/` | `scripts/ops/backup/` |
| `scripts/diagnostics/` | `scripts/ops/diagnostics/` |
| `scripts/bench/` | `scripts/performance/bench/` |
| `scripts/datasource/` | `scripts/data/datasource/` |
| `scripts/keycloak/` | `scripts/deploy/keycloak/` |
| `scripts/license/` | `scripts/release/license/` |
| `scripts/office/` | `scripts/test/office/` |
| `scripts/codegen/` | `scripts/dev/codegen/` |
| `scripts/init/` | `scripts/dev/init/` |
| 其余 15 组（archive/build/ci/data/deploy/dev/governance/lib/ops/performance/release/test/utils） | 不变 |

### 3.4 admin-web：scripts 分组归并

| 原路径 | 新路径 |
| --- | --- |
| `scripts/database/` | `scripts/data/` |
| `scripts/integration/` | `scripts/test/integration/` |
| `scripts/performance/` | `scripts/test/performance/` |
| `scripts/verify/` | `scripts/test/verify/` |
| `scripts/quality/` | `scripts/ci/quality/` |
| `scripts/security/` | `scripts/ci/security/` |
| `scripts/build/`、`scripts/dev/`、`scripts/governance/` | 不变 |

---

## 四、执行步骤

### Phase 0：登记（两仓）
1. `docs/tasks/project-tasks.md` 登记任务：scaffold `BE-122`（双仓目录规范统一重构）、admin-web `FE-041`；状态 `执行中`，写明 R0/执行者/写入范围（两仓 `docs/**`、`scripts/**`、`AGENTS.md`、门禁脚本）/验收命令/回滚方式。
2. 两仓记忆台账各追加条目占位：`docs/reference/ai-knowledge/07-change-memory.md`（scaffold）、`docs/reference/ai-knowledge/04-change-memory.md`（admin-web）。

### Phase 1：生成迁移清单（只读，不落库）
3. 在 `/tmp/apex-reorg/` 写一次性脚本 `build_manifest.py`，输出两仓 `manifest.tsv`（`old_path \t new_path \t kind`；kind ∈ doc/diagram/script/readme），规则：
   - 按 §三 映射 + §2.2 图表分类/命名规则；`.mmd` 与同名 `.svg` 成对生成；无 `.mmd` 的独立 SVG 按文件名规则分类。
   - 重名检测：目标已存在或清单内重复时追加 `-2`、`-3`，并在清单备注列标注。
   - 断言：`svg`/`mmd` 总数迁移前后相等（scaffold 271/92，admin-web 70/70）；每个源文件恰好出现一次；`_templates/`、`_icon_sources/` 不在清单内。
4. 人工复核清单中 `attachments/` 与默认 `architecture/` 归类（重点：scaffold 26 张默认架构图、admin-web 2 张默认架构图），必要时在清单内直接改目标路径；确认后保存为 `docs/records/2026-12-26-ai-project-layout-map.tsv`（两仓各一份）。

### Phase 2：移动文档（`git mv`，保留历史）
5. scaffold：按 §3.1 执行 `git mv`；`docs/archive/` 新建并写 `README.md`；`docs/archive/legacy/`、`docs/archive/ai-sessions/` 迁入；合并后删除空目录（`git mv` 后不残留空目录）。
6. admin-web：按 §3.2 执行 `git mv`；新建 `docs/01-guides/`、`docs/02-architecture/`、`docs/03-api/`、`docs/07-commercial/delivery/`、`docs/archive/{legacy-docs,ai-sessions,project-reports,diagrams}/`。

### Phase 3：图表分类 + 重命名（两仓）
7. 按 `manifest.tsv` 的 `diagram` 项执行 `git mv`（`.mmd` 与同名 `.svg` 同一目标目录、同一基名）；scaffold `_templates/`、`_icon_sources/` 原地不动；admin-web `_legacy/` → `docs/archive/diagrams/<类型>/`。
8. 迁移后断言：`find docs -name '*.mmd'` 数量不变、每个 `.mmd` 有同名 `.svg`（`check-diagram-assets.sh` / `verify-docs.sh` 第 6 项口径）；`docs/diagrams/` 根下无 `*.svg`/`*.mmd`。

### Phase 4：scripts 移动（两仓）
9. scaffold 按 §3.3、admin-web 按 §3.4 执行 `git mv`；同步更新被移动分组内的 `README.md`（路径/示例命令）。
10. `scripts/archive/` 内脚本正文不改，仅在 `scripts/archive/README.md` 增加「历史路径说明」。

### Phase 5：全仓链接改写（核心，脚本化）
11. 在 `/tmp/apex-reorg/` 写 `rewrite_links.py`，输入两仓合并映射（old→new，含仓库标识），处理范围：
    - Markdown：`](path)`、`![alt](path)`、`href="path"`、行内反引号路径 `` `docs/...` `` / `` `scripts/...` ``；
    - HTML（`docs/**/*.html`）：`href`/`src`；
    - 配置与脚本：`.sh/.py/.mjs/.ts/.java/.xml/.yml/.yaml/.json/.toml/.properties`、`Containerfile*`、`.githooks/*`、`package.json` 中的 `docs/...`、`scripts/...`、`../apex-*/...` 字面量；
    - 跨仓引用：`../apex-admin-web/...`、`apex-admin-web/docs/...`、`../apex-scaffold/...`、`apex-scaffold/docs/...` 按对方仓映射重算相对路径。
    - 相对链接先按「源文件旧位置」解析为仓内绝对路径 → 映射 → 相对「源文件新位置」重写；锚点（`#...`）原样保留；外链、图片 URL 跳过。
    - 排除：`.git/`、`node_modules/`、`target/`、`dist/`、`logs/`、`.runtime/`、`.workbuddy/`、`.zcode/`、`.trae/`、二进制文件。
12. 输出未解析引用报告（old path 找不到映射的引用）→ 人工逐条核对；目标：0 未解析。
13. 改写后做残留扫描：两仓全仓 grep 旧路径关键字（`docs/_archive`、`docs/archived/`、`docs/diagrams/sequence/`、`docs/architecture/`、`docs/api/`、`docs/cache/`、`docs/reports/`、`docs/fix-reports/`、`docs/migration/`、`scripts/backup/`、`scripts/diagnostics/`、`scripts/bench/`、`scripts/datasource/`、`scripts/keycloak/`、`scripts/license/`、`scripts/office/`、`scripts/codegen/`、`scripts/init/`、`scripts/database/`、`scripts/integration/`、`scripts/quality/`、`scripts/security/`、`scripts/verify/`、旧图表文件名如 `01_logical_architecture`、`115_flow_workflow_approval`），仅允许出现在：本次迁移记录/清单、`docs/archive/` 内明确标注的「迁移前路径」说明、`scripts/archive/` 冻结脚本。

### Phase 6：索引与 README 重建（两仓）
14. scaffold `docs/README.md`：重写「🗂 目录总览」表（19 个一级目录）与导航链接；保留 verify-docs 断言的字符串「项目治理与任务管理（2026-11-16 增补）」。
15. admin-web `docs/README.md`：重写「🗂 目录总览」表（13 个一级目录）与导航；保留同一治理字符串。
16. `docs/diagrams/README.md`（两仓）：按类型分组重建索引表（文件链接 → 说明 → 来源文档）；admin-web 追加 `docs/archive/diagrams/` 索引。
17. 各一级目录 `README.md`（两仓）：更新目录说明、子目录（`legacy/`、`cache/`、`features/`、`delivery/`、`archive/*`）与索引；确保「同层全部 .md 被 README 登记」（admin-web check-doc-layout 第 7 项、scaffold 新增同口径检查）。
18. `scripts/README.md` 与各分组 `README.md`（两仓）更新；scaffold `scripts/archive/README.md` 加历史路径说明。
19. 根文档链接更新：两仓 `README.md`、`AGENTS.md`（第 0 章内链接）、`MEMORY-CARD.md`、`CONTRIBUTING.md`、`SECURITY.md`、`CHANGELOG.md`（仅活链接，不改历史条目正文）；admin-web `package.json`、`config/architecture-baseline.json` 中路径字段。

### Phase 7：治理条款与门禁脚本更新

**scaffold**
20. `AGENTS.md` 第 0 章：§0.2 改写为「docs 固定一级目录 + 统一布局」；§0.3 改写为「图表按类型子目录 + 命名规则 + 归档 `docs/archive/`」，删除「既有目录不搬迁 / 禁止批量移动图表」旧条款，替换为 v2 规则与「禁止平铺新图 / 禁止回退旧目录」；**不动附录 A**（哈希 `2747ea02…` 不变）。
21. `docs/specs/project-governance.md` §3 同步 v2（§3.1/§3.2/§3.5/§3.7 与 §11 目录样例）。
22. `scripts/governance/check-doc-layout.sh`：
    - `EXPECTED` 改为 19 个一级目录：`00-getting-started 01-guides 02-architecture 03-api 04-development 05-operations 06-testing 07-commercial 08-project-management archive diagrams notes plans records reference reviews specs tasks`；
    - 新增断言：`docs/diagrams/` 根下不得有 `*.svg`/`*.mmd`；`docs/diagrams/` 子目录白名单（`architecture deployment flow sequence er uml state module attachments _templates _icon_sources`）；`scripts/` 一级分组白名单（`archive build ci data deploy dev governance lib ops performance release test utils`）且均有 README；`docs/` 每个一级目录 README 覆盖同层全部 `.md`。
23. `scripts/governance/verify-docs.sh`：第 9 项提示文案中的「25 个一级目录」改为按 `check-doc-layout.sh` 输出动态数量；其余断言保持（SVG≥271、MMD≥92、OpenAPI MANIFEST 路径 `docs/03-api/openapi/MANIFEST.md`、`docs/plans/archived-ai-sessions/README.md` 均不变）。
24. `scripts/governance/check-doc-refs.py`：`ARCHIVE_PREFIX = "docs/archive/"`；注释同步。
25. `scripts/governance/doc-refs-allowlist.txt`：路径改写为新路径（`docs/reports/...` → `docs/08-project-management/reports/legacy/...`；`docs/06-testing/...` 等不变；原 `_archive` 条目移除，因整体豁免改为 `docs/archive/`）。
26. `scripts/utils/verify-svg-quality.sh`、`scripts/utils/batch-verify-svg.sh`：`docs/diagrams/*.svg` 改为递归扫描 `docs/diagrams`（排除 `_icon_sources/`、`_templates/`）。
27. `.github/workflows/doc-link-check.yml`：`docs/diagrams` 路径断言/引用改为新目录（如存在）。
28. `scripts/dev/apex-preflight.sh`：核对所有被移动脚本/文档路径断言（现仅引用 `scripts/build|lib|dev|governance|utils` 与 `docs/reference/ai-knowledge/...`，均未移动，预期零改动；若 grep 到其他路径则同步）；附录 A 哈希不动。

**admin-web**
29. `AGENTS.md` 第 0 章 §0.2/§0.3 改写为 v2 布局；附录 A 中 7 类被移动路径（`docs/guides/deployment.md`、`docs/architecture/*.md`、`docs/api/README.md`、`docs/archived/project-reports/*.md`、`scripts/database/menu-init.sql`、`scripts/quality/check-comments.mjs`、`scripts/verify/post-deploy-check.sh` 等）改写为新路径；按治理规则重钉 `scripts/dev/apex-preflight.sh` 的 `H_EXPECT`（重新计算 `tail -n 700 AGENTS.md | shasum -a 256`），并在 `docs/records/` 留痕。
30. `scripts/governance/check-doc-layout.sh`：`EXPECTED="01-guides 02-architecture 03-api 07-commercial archive diagrams notes plans records reference reviews specs tasks"`；scripts 分组白名单 `build ci data dev governance test`（递归检查 depth-1/depth-2 目录均有 README）；其余断言保留（reports 分层、根目录白名单）。
31. `scripts/governance/check-diagram-assets.sh`：改为递归扫描 `docs/diagrams` 与 `docs/archive/diagrams` 全部 `.mmd`。
32. `scripts/governance/check-doc-refs.py`：`ARCHIVE_PREFIX = "docs/archive/"`；`doc-refs-allowlist.txt` 路径更新。
33. `scripts/governance/verify-docs.sh`：`docs/archived/ai-sessions/zcode-plans` → `docs/archive/ai-sessions/zcode-plans`；其余保留。
34. `scripts/dev/apex-preflight.sh`：重钉附录 A 哈希；图表基线块（仅 `REPO=backend` 生效）同步为实际 70/70 基线并注明（可选但建议）。
35. `config/architecture-baseline.json`：`source`/注释中的 `../apex-scaffold/docs/...` 与 `scripts/...` 路径按映射更新；`scripts/governance/*` 保持不变。

### Phase 8：验证（两仓，全部实跑）
36. scaffold：
    - `bash scripts/governance/check-doc-layout.sh --strict`（0 项）
    - `bash scripts/governance/check-doc-refs.sh --strict`（0 项）
    - `bash scripts/governance/verify-docs.sh --strict`（0 项；输出 `svg=271 mmd=92`）
    - `bash scripts/dev/apex-preflight.sh --fast`（FAIL=0，附录 A 哈希通过）
    - `bash scripts/ci/check-doc-links.sh`（全仓 md/html 本地链接与锚点 0 断链；若 JAR 缺失先构建 `apex-tools-deployment`）
    - `bash scripts/ci/check-doc-consistency.sh`（若可独立运行）
37. admin-web：
    - `bash scripts/governance/check-doc-layout.sh --strict`、`check-diagram-assets.sh --strict`、`check-doc-refs.sh --strict`、`verify-docs.sh --strict`（均 0 项；`svg=70 mmd=70`）
    - `bash scripts/dev/apex-preflight.sh --fast`（FAIL=0，附录 A 新哈希通过）
    - `bash scripts/governance/check-arch-baseline.sh --strict`（若适用）
    - `npm run check:comments` / `npm run test:report` 等引用被移动脚本的 npm script 可执行性抽检（至少 `node scripts/ci/quality/check-comments.mjs` 存在且可跑）
38. 残留扫描（§Phase 5 第 13 步关键字）两仓均为 0（豁免清单除外）；`git status` 复核只含预期 rename/modify，无临时文件；`git diff --check` 无空白错误。

### Phase 9：记录与收口
39. 写 `docs/records/2026-12-26-ai-project-layout-reorg.md`（两仓各一份）：改动摘要、映射清单引用、验证命令与原始结果、未验证项、回滚方式；登记到各仓 `docs/records/README.md` 与 `docs/README.md` 顶部条目。
40. 更新记忆台账条目（scaffold `07-change-memory.md`、admin-web `04-change-memory.md`）；任务盘 `BE-122`/`FE-041` 改为 `待复核`（未提交前不标 `已完成`）。
41. 不自动 `git commit`/`push`；如用户要求提交，按治理「一类改动一次提交」拆为：`docs(governance):`（规范/索引/门禁/记录）+ `chore(reorg):`（目录与图表/脚本迁移+链接改写），提交信息带 `memory:` 标记。

---

## 五、关键文件清单（需修改/新建）

**apex-scaffold**
- 新建：`docs/archive/README.md`、`docs/records/2026-12-26-ai-project-layout-map.tsv`、`docs/records/2026-12-26-ai-project-layout-reorg.md`
- 重写/更新：`docs/README.md`、`docs/diagrams/README.md`、`docs/02-architecture/README.md`、`docs/03-api/README.md`、`docs/08-project-management/README.md`、`docs/records/README.md`、`docs/tasks/project-tasks.md`、`docs/reference/ai-knowledge/07-change-memory.md`、`docs/specs/project-governance.md`、`AGENTS.md`（仅第 0 章）、`README.md`、`MEMORY-CARD.md`、`CONTRIBUTING.md`、`scripts/README.md`、`scripts/archive/README.md`、`scripts/ops/README.md`、`scripts/performance/README.md`、`scripts/data/README.md`、`scripts/deploy/README.md`、`scripts/release/README.md`、`scripts/test/README.md`、`scripts/dev/README.md`
- 门禁/脚本：`scripts/governance/check-doc-layout.sh`、`verify-docs.sh`、`check-doc-refs.py`、`doc-refs-allowlist.txt`、`scripts/utils/verify-svg-quality.sh`、`scripts/utils/batch-verify-svg.sh`、`.github/workflows/doc-link-check.yml`

**apex-admin-web**
- 新建：`docs/archive/README.md`、`docs/records/2026-12-26-ai-project-layout-map.tsv`、`docs/records/2026-12-26-ai-project-layout-reorg.md`
- 重写/更新：`docs/README.md`、`docs/diagrams/README.md`、`docs/01-guides/README.md`、`docs/01-guides/features/README.md`、`docs/02-architecture/README.md`、`docs/03-api/README.md`、`docs/07-commercial/README.md`、`docs/07-commercial/delivery/README.md`、`docs/archive/README.md`、`docs/records/README.md`、`docs/tasks/project-tasks.md`、`docs/reference/ai-knowledge/04-change-memory.md`、`AGENTS.md`（第 0 章 + 附录 A 路径）、`README.md`、`MEMORY-CARD.md`、`CONTRIBUTING.md`、`scripts/README.md`、`scripts/data/README.md`、`scripts/test/README.md`、`scripts/ci/README.md`、`scripts/ci/quality/README.md`、`scripts/ci/security/README.md`、`scripts/test/integration/README.md`、`scripts/test/performance/README.md`、`scripts/test/verify/README.md`
- 门禁/配置：`scripts/governance/check-doc-layout.sh`、`check-diagram-assets.sh`、`check-doc-refs.py`、`doc-refs-allowlist.txt`、`verify-docs.sh`、`scripts/dev/apex-preflight.sh`（重钉哈希 + 图表基线）、`config/architecture-baseline.json`、`package.json`

---

## 六、假设与决策（已按你的选择定稿）

1. **全面重构**：采用 v2 统一布局，覆盖两仓治理规范中「既有目录不搬迁 / 禁止批量移动图表」旧条款；归档区（`docs/_archive`、`docs/archived`、`diagrams/_legacy`、早期 `reports/`）一并按新结构整理并改写链接。
2. **图表**：按类型分子目录 + 重命名为语义 kebab-case；`.mmd` 与同名 `.svg` 成对移动改名；`_templates/`、`_icon_sources/` 原样保留；分类/命名完全按 §2.2 规则，冲突追加 `-2`/`-3`，以清单为准；迁移后 SVG/MMD 总数必须不变（scaffold 271/92，admin-web 70/70）。
3. **合并避冲突**：scaffold 的 `architecture/api/reports/_archive` 以 `legacy/` 子目录并入目标目录（不拆散、不改正文）；`cache/` 直接并入 `02-architecture/cache/`。
4. **scripts 最小必要归并**：只移动 §3.3/§3.4 列出的游离分组；`build/ci/dev/governance/lib/utils/release` 及被 CI、hook、附录 A 引用的具体脚本路径保持稳定，避免破坏构建门禁；`scripts/archive/` 正文冻结。
5. **附录 A**：scaffold 附录 A 不触碰（哈希不变）；admin-web 附录 A 仅改被移动路径字符串并按治理重钉 `H_EXPECT`、在 `docs/records/` 留痕。
6. **归档正文语义不改**：只重写路径，不改历史表述；迁移前旧路径仅允许保留在迁移记录/清单与 `scripts/archive/README.md` 说明中。
7. **不做的事**：不改业务代码、不改测试断言、不删图表、不删归档、不动根目录未跟踪的本地目录（`backups/`、`_tmp/`、`.screenshots/` 等）；`charts/`（Helm chart）属部署资产保持原位；不自动 commit/push。
8. **工具脚本**：迁移用的一次性 Python 脚本放 `/tmp/apex-reorg/`，不进仓库；仓库只留最终映射清单 TSV 与迁移记录。

---

## 七、风险与回滚

| 风险 | 缓解 |
| --- | --- |
| 链接改写遗漏导致断链 | 映射解析 + 残留关键字扫描 + `check-doc-refs.sh --strict` + `check-doc-links.sh` 全仓扫描（0 断链才收口） |
| 图表重命名错配/丢失 | 清单先断言「源文件恰好一次 + 总数不变 + mmd/svg 成对」，`git mv` 后复查计数与配对 |
| 门禁脚本路径失配 | 每仓改完立即跑 `--strict` 四件套 + `apex-preflight.sh --fast`；`check-doc-layout` 白名单与目录一一对应 |
| 跨仓引用失效 | 两仓合并映射同时处理 `../apex-*` 前缀引用；改完双向抽查并跑两仓链接检查 |
| 附录 A 哈希保护失败 | scaffold 不动附录 A；admin-web 改完重算 `tail -n 700 AGENTS.md \| shasum -a 256` 重钉并跑 preflight 验证 |
| 需回滚 | 全部为 `git mv`/文本改写，未提交前 `git status` 可审；回滚用 `git restore` / `git clean` 仅限本次新增路径，禁止 `reset --hard`；已提交则 `git revert` |

---

## 八、验收标准

- 两仓 `docs/` 一级目录 = §2.1 白名单（scaffold 19 个、admin-web 13 个），每个都有 README 且被 `docs/README.md` 总览覆盖；`docs/README.md` 登记全部同层文档。
- `docs/diagrams/` 根下无 `*.svg/*.mmd`；所有图表位于类型子目录（或 `_templates`/`_icon_sources`/admin-web 的 `docs/archive/diagrams`），文件名语义 kebab-case；`.mmd` 与 `.svg` 100% 配对；总数不变。
- `scripts/` 一级分组 = §2.4 白名单，均有 README；`scripts/README.md` 覆盖全部脚本分组。
- 两仓 `verify-docs.sh --strict`、`check-doc-layout.sh --strict`、`check-doc-refs.sh --strict`、`apex-preflight.sh --fast` 全部 0 问题 / FAIL=0；`check-doc-links.sh` 0 断链。
- 旧路径残留扫描为 0（豁免清单除外）；`git diff --check` 通过；两仓迁移记录、映射清单、任务盘与记忆台账条目齐备。
