# 文档/脚本/配置与代码实现对齐计划（2026-12-03）

## Summary

全面评审项目文档、脚本、配置文件与代码实现的一致性。经实测核实，项目版本、端口、模块注册表、迁移脚本、环境变量等核心口径均一致；存在 **12 处文档/脚本与代码实现不一致**（图表基线三方冲突、services-bom 子项目数与运行模块数过时、1 处私有目录指针 WARN）。本计划按"以代码实现为准"原则逐处修正，不改动历史归档文档；测试代码经核查无需修改；最后执行完整回归门禁并重新生成测试报告。

## Current State Analysis（2026-12-03 实测）

### 已核实一致的口径（不改）

| 项 | 实测事实 | 出处 |
| --- | --- | --- |
| 项目版本 | `1.3.1`，README 徽章/技术栈表/JAR 产物名/CHANGELOG 一致 | `pom.xml`、`README.md` |
| 模块计数 | 7 组直接聚合、递归 44 模块、含根 45 项目、8 POM + 37 JAR | 根 `pom.xml` 递归实测 |
| services-bom 聚合 | `<modules>` = **11** 个运行模块 | `apex-services-bom/pom.xml` |
| services-bom 继承子项目 | **14** 个（11 运行模块 + api-contract/integration/boot-all 三例外） | 全仓 POM parent 解析 |
| 端口 | gateway 8080 / auth 8081 / system 8082(管理 8083) / workflow 8093 / office 8084 / file 8085 / integration 8094(管理 8097) / aggregation 8098 / job 8095 / masking 8096 / knowledge 8100 / XXL 8099 | 各 `application.yml` ↔ `README` ↔ `.env.example` 三方一致 |
| 迁移脚本 | MySQL 144 + PostgreSQL 144 = 288 个已跟踪 | `git ls-files` 实测 |
| 模块注册表 | `build-manifest.yaml` ↔ 根 POM 递归 ↔ `release.sh` SERVICES ↔ Containerfile，由 `BuildManifestSyncTest` 门禁锁定，实测一致 | `apex-tools-build` |
| 依赖版本 | Spring Boot 3.5.15、MyBatis-Plus 3.5.10.1、Flyway 11.20.3、MapStruct 1.5.5、Lombok 1.18.36、Reactor 3.6.13（根 properties 显式声明）等与 `backend-technology-stack.md` 一致 | 根 `pom.xml` properties |
| 文档一致性 CI | `check-doc-consistency.sh` 5 项检查全过（337 环境变量 ≥170、API_ROUTES.md 存在、迁移命名规范） | `scripts/ci` |

### 已确认的不一致点（本计划修正）

实测权威计数：`docs/` 共 **1487** 文件（md=852 / svg=271 / mmd=92）；`docs/diagrams` 顶层 **149 SVG + 57 MMD**；全部 MMD 均有同名 SVG（缺口 0）。

| # | 文件 | 现状（过时/冲突） | 应改为（以代码/实测为准） |
| --- | --- | --- | --- |
| 1 | `AGENTS.md:36`（0.3 第 1 条） | 基线 1302 文件 / 247 SVG / 68 MMD / diagrams 顶层 130+38 | 1487 文件 / 271 SVG / 92 MMD / 顶层 149+57（2026-12-03 实测） |
| 2 | `AGENTS.md:164` | "13 个 services-bom 子项目保持继承……10 个运行模块" | 14 个子项目（11 运行模块 + 3 例外；knowledge 落地后） |
| 3 | `AGENTS.md:180`（附录 A 表格） | "聚合十个运行模块" | "聚合 11 个运行模块" |
| 4 | `.trae/rules/project_rules.md:66` | SVG=217、MMD=68（本地镜像，三方计数各不相同） | SVG=271、MMD=92，与 AGENTS.md 0.3 对齐 |
| 5 | `docs/README.md:304` | "265 SVG / 86 MMD，2026-11-28 基线" | "271 SVG / 92 MMD，2026-12-03 基线" |
| 6 | `docs/README.md:187` | "200+ 张 SVG" | "270+ 张 SVG" |
| 7 | `README.md:64` | "原有 13 个 services-bom 子项目仍继承它" | 14 个（补注 knowledge 落地后口径，措辞对齐 `architecture-overview.md:19`） |
| 8 | `README.md:66` | "35 个原 JAR 的打包形态" | 37 个 JAR 模块（当前实测） |
| 9 | `pom.xml:161` 注释 | "服务依赖管理及十个运行模块聚合" | "11 个运行模块聚合" |
| 10 | `docs/04-development/development-standards.md:112` | "13 个 services-bom 子继承……10 个运行模块" | 14 个子继承、11 个运行模块（同上口径） |
| 11 | `docs/02-architecture/legacy/system-architecture.md:69` | "连同 10 个运行模块共 13 个 parent 不变" | 11 个运行模块共 14 个 parent |
| 12 | `scripts/governance/verify-docs.sh:59-60` | 硬编码门槛 SVG≥247 / MMD≥68 | 提升至当前实测基线 271 / 92（注释注明采集日期） |
| 13 | `docs/reference/ai-knowledge/README.md:15` | 字面私有目录路径 `cold-chain/.workbuddy/knowledge/`，触发 `check-doc-refs` 唯一 WARN | 去除字面私有路径，改为"详见该仓 MEMORY-CARD.md"式指针（保留跨仓导航语义） |

### 明确不改动的部分（含理由）

- **历史归档**：`docs/08-project-management/plans/maven-parent-grouping-optimization-plan.md`（多处"10 个运行模块/35 个 JAR"）、`delivery/delivery-scope.md:167`（"42/43、35 个 JAR"）、`CHANGELOG.md`、`docs/archive/ai-sessions`、`docs/08-project-management/reports/legacy`——按治理规范 §3.6"历史归档不改正文"，保留当时事实。
- **`docs/02-architecture/architecture-overview.md:19`**：已正确写明"knowledge 落地后 services-bom 直接子继承为 14 项"，作为修正 #2/#7/#10/#11 的措辞基准。
- **`docs/diagrams/README.md`**：登记型索引，已声明"登记不代表总数"，编号口径无需跟随总数。
- **测试代码中的 `@since/@version 1.3.2`**（380 个文件）：既定的"下一发布版注释口径"，`docs/reviews/2026-11-22-alignment-campaign-r5-review.md` 已确认为有意为之，非不一致。
- **`build-manifest.yaml` / `release.sh` / `.env.example` / `Containerfile`**：与代码一致，且有 `BuildManifestSyncTest` 门禁锁定，不动。
- **测试代码**：全仓核查无任何测试断言引用上述过时计数（图表基线、13/14 子项目、10/11 运行模块均无 Java 断言）；`BuildManifestSyncTest` 对当前 POM 校验通过。**无需修改任何测试代码**，完整回归门禁即为验证手段。

## Proposed Changes

### 阶段 1：文档与脚本对齐（逐文件修改）

1. **`AGENTS.md`**：改 L36（0.3 基线）、L164（13→14、10→11）、L180（十→11）。
2. **`.trae/rules/project_rules.md`**：改 L66（217/68 → 271/92），与 AGENTS.md 同步。
3. **`docs/README.md`**：改 L187（200+ → 270+）、L304（265/86 → 271/92，基线日期 2026-12-03）。
4. **`README.md`**：改 L64（13 → 14，措辞含三个例外说明）、L66（35 个原 JAR → 37 个 JAR 模块）。
5. **`pom.xml`**：仅改 L161 XML 注释文字（十 → 11），不动任何构建语义。
6. **`docs/04-development/development-standards.md`**：改 L112（13→14、10→11）。
7. **`docs/02-architecture/legacy/system-architecture.md`**：改 L69（10→11、13→14）。
8. **`scripts/governance/verify-docs.sh`**：L59-60 门槛 247/68 → 271/92，注释补"基线采集 2026-12-03"。
9. **`docs/reference/ai-knowledge/README.md`**：改 L15 去除字面私有路径，保持表格导航语义，消除唯一 WARN。

### 阶段 2：治理自检

```bash
bash scripts/governance/verify-docs.sh          # 期望 0 项问题（含图表门槛与配对）
bash scripts/governance/check-doc-refs.sh       # 期望 0 项
bash scripts/ci/check-doc-consistency.sh        # 期望 0 错误 0 警告
bash scripts/governance/audit-backend-rules.sh  # 默认警告模式，基线不变
git diff --check
```

### 阶段 3：全量回归门禁 + 重新生成测试报告

```bash
sdk env        # 或 source scripts/build/init-build-env.sh；必要时先 mvnd --stop
mvnd -T4 -B clean verify
bash scripts/test/generate-test-report.sh      # 输出 target/reports/summary/test-report.md + test-summary.json
```

- 通过标准：反应堆 45 项目 `BUILD SUCCESS`，`Failures: 0 / Errors: 0`。
- 已知 flake 处置：计时敏感测试（`DualServiceAuthorizationIntegrationTest` 3s SLA、`*DualDatabaseMigrationIntegrationTest` 容器竞争）若超时，降为 `-T1` 单独重跑该模块复核，不改弱业务 SLA。
- 报告为真实单次全量构建结果；跳过项（TC/双库、真实云桶等环境缺失）如实披露，不列作通过。

### 阶段 4：报告归档与治理登记

1. 新建 `docs/06-testing/2026-12-03-full-verify-report.md`（快照报告，含环境、计数、跳过项披露），登记进 `docs/06-testing/README.md`。
2. `docs/records` 新增本轮变更记录并登记 `docs/records/README.md`。
3. `docs/README.md` 索引登记新增文件。
4. `docs/reference/ai-knowledge/07-change-memory.md` 追加台账条目（六字段）。

### 阶段 5：提交纪律

一类改动一次提交，提交信息含 `memory:` 标记指向台账条目；先在大盘 `docs/tasks/project-tasks.md` 登记任务：

1. `docs(align):` 阶段 1 文档修正（AGENTS/README/docs 三处计数口径）。
2. `chore(scripts):` verify-docs.sh 基线门槛更新（+pom 注释修正可并入本类或单独 `chore(pom):`）。
3. `docs(test):` 新测试报告 + records/README/台账登记。

不使用 `reset --hard` / `push -f`；改动全部基于 `dev` 分支当前 HEAD `abdc679d`（工作区干净）。

## Assumptions & Decisions

| 决策 | 选择 | 理由 |
| --- | --- | --- |
| 图表基线口径 | 以 2026-12-03 实测值（271/92）统一三方（AGENTS/镜像/docs/README）并抬升脚本门槛 | "只增不删"保护语义不变；消除 217/247/265 三方冲突 |
| `verify-docs.sh` 门槛 | 硬编码数值提升至实测基线 | 保持脚本"低于基线即疑似删除"的守护语义与文档基线一致 |
| 历史归档文档 | 不改 | 治理规范 §3.6 明确历史归档不改正文 |
| 测试代码 | 不修改 | 无断言引用过时计数；`@since 1.3.2` 为既定约定；由全量 verify 提供回归证据 |
| 测试报告 | 真实执行一次全量 `mvnd -T4 -B clean verify` 后用既有工具链生成并归档 | 用户明确要求"重新生成对应的测试报告"；复用 `generate-test-report.sh` 现有链路 |

## Verification Steps

1. `grep -c` 复核各修正点的新数值与实测一致（271/92、14、11、37）。
2. 阶段 2 四个治理脚本全部 0 项问题（verify-docs 由"1 WARN"降为 0）。
3. `mvnd -T4 -B clean verify` 全反应堆 `BUILD SUCCESS`、`Failures: 0 / Errors: 0`。
4. `target/reports/summary/test-report.md` 存在且汇总数与本次构建 XML 一致；快照报告已归档并登记。
5. 台账 `07-change-memory.md` 含本轮条目，提交信息含 `memory:` 标记，`check-memory-sync.sh` 通过。
