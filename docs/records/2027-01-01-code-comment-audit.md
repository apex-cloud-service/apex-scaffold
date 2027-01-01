# 全仓代码注释规范审计与修复记录（BE-125）

## 1. 范围与基线

- 任务：BE-125（`docs/tasks/project-tasks.md`），串行单写，不改代码行为、签名、注解与业务逻辑。
- 基线：`HEAD = 7d72ffc6`（2027-01-01 工作区，未提交）。
- 扫描范围：`src/main/java` 2416 个 Java 文件、`src/test/java` 856 个 Java 文件、活跃 Shell 脚本 117 个、SQL/Flyway 迁移 338 个（只读）。
- 排除：`target/`、`docs/`、`backups/`、`_tmp/`、`logs/`、各 AI 私有目录、`scripts/archive/**`、`scripts/ci/source-archive/**`。
- 规范依据：`AGENTS.md` B7、`docs/specs/project-governance.md` §6、`docs/04-development/development-standards.md` 第 4 章。

## 2. 改动清单

### 2.1 审计工具与回归

- 新增 `scripts/dev/check/audit-code-comments.py`：Python 标准库只读扫描器，覆盖类级文档/`@author`/`@since`、`@param` 顺序与签名、`@return`/`@throws`、占位符、英文正文、叠块/空块、`TODO` 格式、注释代码候选、枚举/常量文档、Shell 文件头；报告写入 `_tmp/code-comment-audit/`。
- 新增 `scripts/test/test-audit-code-comments.sh`：夹具验证合规样例零误报（含模板变量示例、`Mono<Void>` 类方法、`@Override`/getter/builder 白名单）与主要违规可识别。
- 登记脚本索引：`scripts/dev/README.md`、`scripts/README.md`。

### 2.2 主代码（`src/main/java`）

- 将类/普通方法中 `void`、`Mono<Void>`、`Flux<Void>` 误写的 `@return` 改为正文「完成语义」说明；接口与抽象方法因 p3c PMD 规则要求保留/补齐 `@return`（见 §3 例外）。
- 补齐/修正方法 `@param`、`@return` 标签与构造器参数说明；修正 `@param` 顺序与签名不一致。
- 修正非法 `@since`：`1.0` → `1.0.0`；`1.TOKEN_PARTS_COUNT.0` → `1.0.0`（按文件首次引入版本）；`@since 1.2.1 新增...` 收敛为纯版本号。
- 修复英文 Javadoc（`NotificationConsumerAutoConfiguration`、`TenantStatusSnapshotDTO` 等）；删除相邻叠放 JavaDoc（`LowCodeDataModelService`）；枚举常量改用 `/** 说明 */`（`MqAlertManager`）。
- 删除 Router OpenAPI 配置中与完整方法文档重复的短文档，避免叠块/孤儿注释。
- 将 `TraceIdUtil` 的非白名单行注释横幅改为 `/* == */` 分节横幅。
- 保留 `@author` 历史多种写法（按 §4.7.3 不专项批量替换）、`/* == */` 既有横幅、`@created` 不补。

### 2.3 测试代码（`src/test/java`）

- 修复 `RedisBenchmark` 中不合规 `TODO(Apex Team)`：补工单号与可执行下一步。
- 将测试中的 `// Given` / `// When` / `// Then` 等 BDD 标记统一为中文前置条件/触发操作/断言结果；翻译其余英文测试注释，测试分节横幅改为 `/* == */`。
- 不强制补测试类级 JavaDoc/`@author`/`@since`/`@param`/`@return`。

### 2.4 Shell 脚本

- 对活跃脚本按 §4.3.3 补齐/纠正 `用途`、`用法`、`作者` 头注释；兼容旧路径的包装脚本用途改为「兼容旧路径，转交规范目录中的实际脚本执行」。
- 归档目录 `scripts/archive/**`、`scripts/ci/source-archive/**` 未改；未修改任何命令、参数或退出码。
- 用 `bash -n` 复核活跃脚本；`scripts/release/release.sh` 的 zsh 扩展 glob `(N)` 在 `bash -n` 下报语法错误，属既有脚本解释器差异，本次未改其代码。

### 2.5 SQL

- 338 个 SQL 文件只读审计，**未修改任何 Flyway 迁移文件**（checksum 保护）。迁移文件头模板缺失项记为例外，不落盘修复。

## 3. 规范冲突与例外

1. **p3c PMD 与 §4.4.2 的 `@return` 冲突**：`AbstractMethodOrInterfaceMethodMustUseJavadocRule` 要求接口方法（含 `void`/`Mono<Void>`）有 `@return`；本次对接口方法保留/补齐 `@return`，对类/普通方法仍执行「`void`/`Mono<Void>`/`Flux<Void>` 禁止 `@return`」并改为正文完成语义。该处理同时满足 `AGENTS.md` B7 与既有 PMD 门禁，不通过放宽门禁绕过。
2. **历史 `@author` 写法**：`Apex Scaffold Team`、`Apex Scaffold`、`Apex Security Team`、`Apex Scaffold Generator` 等按 §4.7.3 保留，不做专项批量替换。
3. **纯中英空格/术语大小写**：不单独批量替换全仓存量，只在本次已修改注释中顺手校正。
4. **SQL 迁移**：历史迁移注释受 checksum 保护，只读不修改。
5. **测试类/字段级既有合法风格**：按 §4.7.2 白名单保留。

## 4. 影响面

- 仅注释/文件头/审计脚本/索引文档；未改 Java 代码行为、接口签名、注解、SQL 迁移、配置键与依赖。
- 工作区既有他人日报改动未纳入、未清理。

## 5. 验证证据

- `source scripts/build/init-build-env.sh`：JDK `21.0.13.0+9-tem`、mvnd `2.0.0-rc-3`。
- `mvnd -T4 -B -DskipTests compile`：BUILD SUCCESS（45/45 模块）。
- `mvnd -T4 -B spotless:check`：BUILD SUCCESS。
- `JAVADOC_OUTPUT_DIR=/tmp/javadoc-final bash scripts/dev/check/scan-javadoc-issues.sh`：0 个问题项（四份输出为空）。
- `python3 -B scripts/dev/check/audit-code-comments.py --scope all`：强制违规 0、人工复核 0。
- `bash scripts/test/test-check-javadoc-comments.sh`：通过（既有测试）。
- `bash scripts/test/test-audit-code-comments.sh`：PASS。
- `git diff --check`：通过；SQL 迁移文件未修改。
- 代码 token 对比：166 个变更 Java 文件与 `HEAD` 去除注释后的代码 token 完全一致（0 处差异），确认注释改动未触碰代码。
- 首次 `mvnd -T4 -B clean verify`：在 `apex-file` 被 p3c PMD 拦截 2 项（抽象方法 `ensureBucketExistsInternal`、`createBucketInternal` 缺 `@return`）；已按同一规则修复，并补充检查 `CloudStorage`、`AbstractProductionConfigValidator` 共 6 个接口/抽象方法。
- 修复后 `mvnd -T4 -B verify`：BUILD SUCCESS，45/45 模块全部 SUCCESS（含全部单测/IT、PMD、Spotless、ArchUnit、JaCoCo），总耗时 18:22。
- 最终 `mvnd -T4 -B clean verify`：BUILD SUCCESS，45/45 模块全部 SUCCESS，总耗时 24:20（2027-01-01 15:48:56 完成）。
- `bash scripts/governance/audit-backend-rules.sh --strict`：通过（无阻断项；既有 `@RestControllerAdvice` 例外与测试代码 Logger 不计阻断）。
- `bash scripts/governance/verify-docs.sh --strict`：通过（0 项问题；计划文档已从 `.trae/documents` 迁入 `docs/plans/2027-01-01-code-comment-audit-plan.md`）。

## 6. 回滚方式

- 未提交：按批次 `git checkout -- <本批注释文件>`；审计脚本、测试与索引文档单独回滚。
- 已提交：`git revert <commit>`，禁止 `git reset --hard`；回滚后在 `docs/records` 追加原因与复验结果。
