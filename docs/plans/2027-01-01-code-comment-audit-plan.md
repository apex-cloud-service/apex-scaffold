# 全仓代码注释规范审计与修复计划

## 1. 摘要

按项目现行规范对全仓代码注释做一次可追溯审计，并修复不符合强制要求的注释；**只改注释，不改代码行为、签名、注解、导入与业务逻辑**。

规范依据（冲突时按优先级从高到低）：

1. `AGENTS.md` 第 0.5 节 B7、附录 A「分层与实现方式 / 注释」；
2. `docs/specs/project-governance.md` 第 6 节 B7；
3. `docs/04-development/development-standards.md` 第 4 章「注释与 JavaDoc 规范」。

范围：

| 范围 | 数量（当前基线） | 处理方式 |
| --- | ---: | --- |
| `src/main/java` | 2416 个 Java 文件 | 严格按第 4 章执行，逐项审计并修复 |
| `src/test/java` | 856 个 Java 文件 | 只修“坏注释”红线，不强制补类级文档/标签 |
| 活跃 Shell 脚本（`scripts/` 下，排除 `archive`、`source-archive`） | 117 个 | 按 §4.3.3 补齐/纠正文件头，不改命令与逻辑 |
| SQL / Flyway 迁移 | 338 个 SQL 文件 | 只读审计；已入库迁移禁止改注释（checksum 保护），记录例外 |
| YAML / FTL / POM | — | 规范不要求整文件头；本轮不批量改，除非发现事实错误或敏感信息 |

排除：`target/`、`docs/`、`backups/`、`_tmp/`、`logs/`、各 AI 私有目录、`scripts/archive/**`、`scripts/ci/source-archive/**`。

工作区已有他人未提交的日报改动（`docs/08-project-management/periodic-reports/daily/` 等），全程不触碰、不清理、不纳入。

## 2. 现状分析

### 2.1 现有门禁只覆盖机器可查子集

- `scripts/dev/check/scan-javadoc-issues.sh` 当前检查 4 项：类级 JavaDoc、`@author`、`@since`、非豁免 public 方法是否有 JavaDoc；`_tmp/javadoc-issues-*.txt` 在 2026-11-24 的记录为空。
- 该脚本不检查：`@param` 与签名是否逐字一致、`@return`/`@throws` 语义、`void`/`Mono<Void>` 是否误写 `@return`、英文正文、占位符、叠块/孤儿注释、注释掉的代码、敏感信息、`@since` 是否合法语义版本、行内注释格式、枚举/常量文档、Shell 文件头。
- 根 `pom.xml` 的 `maven-javadoc-plugin` 为 `failOnError=false`、`doclint=none`，不能作为注释规范门禁。

### 2.2 已确认的存量问题样例

| 类型 | 位置 | 问题 |
| --- | --- | --- |
| `Mono<Void>` 误写 `@return` | `apex-services-bom/apex-gateway/.../log/AccessLogRepository.java:20-26` | 返回 `Mono<Void>` 却写 `@return 完成信号`，违反 §4.4.2 第 2 条 |
| `Mono<Void>` 误写 `@return` | `apex-services-bom/apex-aggregation-service/.../OverviewPermissionChecker.java:64-71` | `requirePermission` 返回 `Mono<Void>` 仍写 `@return` |
| `Mono<Void>` 误写 `@return` | `apex-components-parent/apex-system/.../lowcode/LowCodeReleaseService.java:92-100` | `deactivate` 返回 `Mono<Void>` 仍写 `@return 完成信号` |
| 英文 Javadoc | `apex-shared-parent/apex-api-contract/.../TenantStatusSnapshotDTO.java:49-60` | 构造器与内部 `Builder` 使用英文描述，违反 §4.2 中文要求 |
| 英文 Javadoc | `apex-shared-parent/apex-infrastructure-messaging/.../NotificationConsumerAutoConfiguration.java:15-20` | 类级描述为英文 |
| 占位/模板残留 | `apex-components-parent/apex-system/.../sso/OidcProtocolAdapter.java:30-32` | `@version/@since` 为 `1.TOKEN_PARTS_COUNT.0`，明显是模板变量误替换 |
| `@since` 非语义版本 | `apex-tools-parent/apex-license-tools/.../LicenseGenerator.java:109` | `@since 1.2.1 新增 machineFingerprint 参数` 夹带说明，应为纯版本号 |
| 复述式行尾注释 | `apex-components-parent/apex-auth/.../RefreshTokenRotationService.java:289-315` | `// 继承Family ID`、`// 记录前一个Token` 等只翻译代码，且中英空格不规范 |
| TODO 不合规 | `apex-shared-parent/apex-infrastructure-cache/src/test/.../RedisBenchmark.java:112` | `// TODO(Apex Team): 实际实现` 缺少工单号与可执行下一步 |

### 2.3 必须保留的合规样例（防止误改）

- `apex-components-parent/apex-auth/.../ClientSecretRotationService.java:263-270`：注释掉的代码已写明「原因 + 移除条件」，符合 §4.6 第 6 条，保留。
- `apex-components-parent/apex-system/.../po/GenTemplatePO.java:150-173`：`<pre>{@code ...}</pre>` 中的 `${author}`、`${date}` 是模板变量示例，不是真实标签，扫描器必须跳过代码示例块。
- `@author` 存量多种写法（`Apex Scaffold Team`、`Apex Scaffold`、`Apex Security Team`、`Apex Scaffold Generator` 等）：按 §4.7.3 不做专项批量替换，仅在文件因其他原因大改时收敛为 `Apex Team`；本轮不主动改署名。
- `/* == */` 分节横幅、`@Override` 无文档、record 组件 `@param`、既有 `@version/@since` 合法值、测试类无类文档：按 §4.7.2 白名单保留，不「顺手」改写。

## 3. 判定口径与修复规则

### 3.1 主代码（`src/main/java`）强制修复项

| 编号 | 规则 | 修复方式 |
| --- | --- | --- |
| R1 | 类/接口/枚举/注解/record 必须有类级 JavaDoc；枚举常量、常量类常量必须有 `/** 说明 */` | 补写准确中文说明；不写空块、不复制签名 |
| R2 | 类级 `@author`/`@since` 必须存在；`@since` 必须是 `x.y.z` 语义版本 | 缺失按现有扫描补齐；非法值（如 `1.TOKEN_PARTS_COUNT.0`）按文件首次引入版本/模块 POM 版本纠正；不改合法存量值 |
| R3 | public/protected 非豁免方法必须有 JavaDoc；接口方法 100% | 补写；`@Override`、getter/setter/is、builder 流式 setter、匿名类实现按白名单豁免 |
| R4 | `@param` 名称与签名逐字一致、顺序一致；DI 构造器逐参 `@param` | 修正错名、漏参、多参；重载方法各自完整或写委托说明 |
| R5 | `@return`：非 `void` 必须有；`void`、`Mono<Void>`、`Flux<Void>` 禁止写 | 删除误写的 `@return`；补写空值/空集合/错误信号语义 |
| R6 | `@throws`：受检异常与业务异常必须有，业务异常落到 `ResultCode` | 补写；响应式错误信号如需要可在正文说明，不伪造受检抛出 |
| R7 | 注释正文统一中文；术语保留英文；不写占位符（`TODO`、`Add method description`、`待补充`） | 翻译/重写；占位符无内容可写时删除而非保留空块 |
| R8 | 禁止叠块、孤儿、空 JavaDoc、言行不一、敏感信息、无说明的注释代码 | 删除重复/孤儿块；与代码不符的以代码事实为准修正；注释代码删除或补「原因 + 移除条件」；敏感信息移除 |
| R9 | `TODO`/`FIXME` 必须为 `TODO(Apex Team / 工单号): 可执行下一步` | 补工单号与下一步；无法执行的过期 TODO 删除 |
| R10 | 行内注释解释「为什么」；不写复述式噪音；单行 ≤120 字符；`// ` 后空格 | 删除噪音、改中文、拆行或升级为方法 JavaDoc |
| R11 | 复杂 Service 类的 `<h2>` 只允许 `职责范围`、`线程安全性`、`设计说明`、`使用示例` | 其他标题改为 `<p><strong>...` 引导或并入允许分节；PO 的 `<h2>表结构</h2>` 按规范示例保留 |

### 3.2 不纳入本轮批量修改的项

- 纯中英空格排版、术语大小写等风格项：只在本次已经修改的注释中顺手校正，不做全仓纯空格批量替换，避免产生数千处无审阅价值的 diff。
- `@author` 历史署名：按 §4.7.3 不专项批量替换。
- `@created`：不回填；`@version` 缺失不补。
- 合法的 `/* == */` 横幅、既有字段级多行 JavaDoc、record 组件 `@param`、测试类无类文档。

### 3.3 测试 / SQL / Shell 口径

- `src/test/java`：只修 R7/R8/R9/R10 中明确属于「坏注释」的问题（占位 TODO、英文正文、复述噪音、注释代码、敏感信息、与代码不符的注释）；不要求补类级 JavaDoc、`@author`、`@since`、`@param`/`@return`。
- SQL：**所有 Flyway 迁移文件只读**。按 `AGENTS.md` 与 `project-governance.md` §7.6，已入库迁移的 checksum 覆盖注释，禁止修改；审计发现的模板缺失只记入记录，不落盘修复。非迁移 SQL 若不在 checksum 保护范围，仅修正明显错误/敏感注释，不改 SQL 语义。
- Shell：对活跃脚本（117 个）按 §4.3.3 补齐/纠正 `用途`、`用法`、`作者` 头注释；归档脚本不改；不改变任何命令、参数或退出码。

## 4. 实施步骤

### 步骤 0：登记任务与冻结边界

1. 在 `docs/tasks/project-tasks.md` 登记本次任务（新任务编号，状态 `执行中`），写明范围、禁止触碰（SQL 迁移、无关日报、他人改动）、验收命令。
2. 确认 `git status --short` 中已有改动仅属于他人日报，不暂存、不清理。
3. 记录基线：`git rev-parse HEAD`、文件数量、现有扫描输出。

### 步骤 1：先补审计工具与回归测试（先改脚本，再改码）

新增 `scripts/dev/check/audit-code-comments.py`（Python 3 标准库、只读、输出到 `_tmp/code-comment-audit/`），覆盖以下高置信度规则：

- 类级文档/`@author`/`@since`、`@since` 语义版本格式；
- 非豁免 public/protected 方法与 DI 构造器文档；
- `@param` 名称/顺序与签名比对；
- 非 `void` 缺 `@return`、`void`/`Mono<Void>`/`Flux<Void>` 误写 `@return`；
- `throws` 子句存在但缺 `@throws`；
- 空 JavaDoc、相邻重复 JavaDoc、占位符/模板残留；
- Javadoc 正文无中文、非技术英文行注释；
- `TODO`/`FIXME` 格式；
- 注释掉的代码候选（保留已写原因/移除条件的白名单）；
- 枚举常量与常量类常量缺文档；
- 活跃 Shell 脚本头注释完整性。

实现约束：

- 必须跳过字符串字面量、字符字面量、`<pre>{@code ...}</pre>` 示例块、Javadoc 内的代码示例；避免把 `GenTemplatePO` 的模板变量示例误报。
- 对无法静态确认的语义项（言行不一、敏感信息、复述噪音、h2 适用范围）输出 `manual-review` 候选，不直接判失败。
- 支持 `--scope main|test|shell|all`、`--root`、`--fail-on`；默认只读，不修改任何源文件。
- 在 `scripts/test/test-audit-code-comments.sh` 增加正反夹具测试，覆盖上述误报场景（模板示例、`@Override`、getter、builder setter、注释代码白名单、`Mono<Void>`、英文 Javadoc、Shell 头）。
- 更新 `scripts/dev/README.md` / `scripts/README.md` 的脚本登记（如新增入口需要登记）。
- 先运行新工具与既有 `scan-javadoc-issues.sh` 形成基线，确认工具对已知合规样例零误报后，再开始改业务注释。

### 步骤 2：P0 事实错误与红线修复

按模块分组顺序处理：`apex-shared-parent` → `apex-components-parent` → `apex-services-bom` → `apex-business-parent` → `apex-starters-parent` → `apex-tools-parent` → `apex-applications-parent`。

每批只处理 R2/R4/R5/R6/R7/R8/R9：

1. `@since` 非法值：用 `git log --follow --diff-filter=A -- <file>` 确认引入版本，或取该模块 POM 当前版本；无法确认时保守使用 `1.0.0` 并在记录中标注待复核。
2. `@param` 错名/漏参/多参：以当前签名逐字修正；构造器同样处理。
3. `Mono<Void>`/`void` 误写 `@return`：删除 `@return`，把完成/错误语义写入正文（如需要）。
4. 非 `void` 缺 `@return`、`throws` 缺 `@throws`：补齐；业务异常写 `ResultCode`。
5. 占位符、模板残留、英文正文、叠块/孤儿/空块、无说明注释代码、敏感信息：重写或删除。
6. 每完成一个模块：运行 `python3 scripts/dev/check/audit-code-comments.py --scope main --root <module>`（或等价范围参数），确认该模块零违规；再运行该模块的 `spotless:check` 与 `test`。

### 步骤 3：P1 文档完整性与格式修复

1. 补齐仍缺失的类/接口/枚举/常量/公开方法 JavaDoc（以扫描器输出为准，不盲目批量生成）。
2. 处理复杂 Service 类中不合规的 `<h2>` 标题（R11），不触碰 PO 的 `<h2>表结构</h2>` 示例写法。
3. 处理超过 120 字符的行注释、`//` 后缺空格、复述式行尾注释（R10）；仅改明确违规处。
4. 逐文件人工复核扫描器的 `manual-review` 候选：言行不一、注释代码、敏感信息、英文技术注释。
5. 每批同样执行模块级 `spotless:check` + `test`。

### 步骤 4：测试、SQL、Shell 分层处理

1. **测试代码**：只修 `RedisBenchmark` 等坏注释红线；不批量补测试类 JavaDoc/标签。修复 TODO 时使用本任务登记的任务编号，并写可执行下一步。
2. **SQL**：只读审计；不改任何 `src/main/resources/db/migration/**` 文件。将不可修复的历史注释例外写入变更记录，注明「Flyway checksum 保护，禁止修改」。
3. **Shell**：对 117 个活跃脚本按 §4.3.3 补/正文件头（用途、用法含参数/退出码、作者），保持 shebang、命令、逻辑不变；`scripts/archive/**` 与 `scripts/ci/source-archive/**` 不改。
4. **生成器模板**：检查 `apex-tools-parent/apex-generator/src/main/resources/templates/**/*.ftl` 输出的 JavaDoc 模板是否包含不合规占位/标签；仅在模板本身会生成违规注释时修正模板文本，不改生成逻辑。

### 步骤 5：治理记录与索引

1. 新增 `docs/records/2027-01-01-code-comment-audit.md`：范围、基线、问题分类与数量、修复清单（按模块）、保留项/例外、验证命令与真实结果、回滚方式。
2. 新增/更新 `docs/reviews/2027-01-01-code-comment-audit-r5.md`（如执行独立 R5 复核）：按任务规则给出 `APPROVE` / `APPROVE_WITH_NITS` 结论与必改项。
3. 在 `docs/reference/ai-knowledge/07-change-memory.md` 追加条目（六字段），并更新 `docs/tasks/project-tasks.md` 状态与 `docs/README.md` / 对应目录 README 索引。
4. 不执行 commit/push（用户未明确要求）；若后续获授权，按「文档治理 / 脚本 / 注释修复」分提交，并在提交信息带 `memory:` 标记。

## 5. 验证与验收

在仓库根、激活固定构建环境后执行：

```bash
source scripts/build/init-build-env.sh
java -version                         # 必须为 21.0.13.0+9-tem
mvnd --version                        # 必须为 2.0.0-rc-3

# 1. 注释专项门禁
python3 scripts/dev/check/audit-code-comments.py --scope all
JAVADOC_OUTPUT_DIR=/tmp/javadoc-final bash scripts/dev/check/scan-javadoc-issues.sh
# 期望：四份 javadoc-issues-*.txt 均为空；新扫描器强制项 0 违规，manual-review 项已逐条闭环

# 2. 扫描器自身回归
bash scripts/test/test-check-javadoc-comments.sh
bash scripts/test/test-audit-code-comments.sh

# 3. 只改注释与边界检查
git diff --check
git diff --name-only -- '*/db/migration/*'   # 必须为空
git diff --stat                              # 仅包含预期注释文件与治理/脚本文件

# 4. 格式与构建门禁
mvnd -T4 -B spotless:check
mvnd -T4 -B clean verify                     # 反应堆全模块 BUILD SUCCESS，Failures: 0 / Errors: 0

# 5. 治理门禁
bash scripts/governance/audit-backend-rules.sh --strict
bash scripts/governance/verify-docs.sh --strict
```

验收标准：

- 主代码强制项（R1–R11）全部闭环，扫描器与既有 Javadoc 扫描均为零违规；无法修复项均有明确规范依据与记录（如 SQL 迁移 checksum 保护、历史署名白名单）。
- 所有改动仅涉及注释/文件头/扫描脚本/治理文档；无代码行为、接口签名、注解、SQL 迁移变更。
- 全仓 `mvnd -T4 -B clean verify` 通过；Spotless、PMD、ArchUnit、JaCoCo 不因本次改动回退。
- 工作区他人未提交日报改动保持原样；未执行 commit/push。

## 6. 回滚方式

- 未提交时：按模块/批次 `git checkout -- <本批修改的注释文件>` 回滚；治理文档与扫描脚本单独回滚，不影响业务代码。
- 若后续已提交：使用 `git revert <commit>`，不执行 `git reset --hard`；回滚后在 `docs/records` 追加原因与复验结果。
