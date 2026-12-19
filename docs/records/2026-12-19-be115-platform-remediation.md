# 2026-12-19 BE-115 多租户、DDD 护栏、低代码数据源与交付文档整改记录

> **任务**：BE-115（业主 2026-12-19 批准整改计划）
> **执行**：Trae 当前会话；独立 R5 待指派
> **基线**：`dev @ fbcb3635` + 本次整改工作区
> **评审**：[2026-12-19-platform-tenant-ddd-lowcode-delivery-review.md](../reviews/2026-12-19-platform-tenant-ddd-lowcode-delivery-review.md)
> **计划**：`docs/plans/2026-12-19-platform-tenant-ddd-lowcode-delivery-remediation-plan.md`

## 1. 改动摘要

1. **多租户收口**：`MybatisPlusConfig` 缺省开启（`apex.tenant.enabled:true`）并改显式构造器参数注入；更新 `MybatisPlusConfigTest` 及直接构造测试；enterprise/office 配置注释与 `docs/05-operations/configuration.md` 统一 basic 例外与 office 显式租户口径；`apex-auth-service` 全 profile 在 `application.yml` 显式 `apex.tenant.enabled: false`（认证仓储均显式租户条件，避免 dev/prod MFA 与密码找回被共享拦截器 fail-closed 拦截或错误注入 default 租户）。
2. **低代码分页租户下推**：`FormSchemaRepository/PageSchemaRepository.search` 显式带 `tenantId`；两个仓储实现 SQL 条件显式租户；两个 Service 去掉查后过滤与 total 回算；同步单测断言租户参数。
3. **红线与 DDD**：
   - `NoAutowiredArchTest` 识别全限定 `@org.springframework.beans.factory.annotation.Value` 字段注入；
   - `audit-backend-rules.sh` 新增字段级 `@Value` 检查；修复 auth `AuthenticationApplicationService`、`SessionService` 字段 `@Value` 为构造器注入并同步测试；
   - 新增 `SystemMessageApplicationService`，`SystemMessageHandler` 只保留协议适配；
   - 新增 `BusinessDddLayeringArchTest` 覆盖七个业务库（按基础包路径下钻并断言各库扫描文件数 > 0，防路径失配空扫描），`ContextBoundaryArchTest` 增加 knowledge 上下文。
4. **低代码 dataSource 白名单**：`SchemaJsonValidator` 增加页面 `dataSource` 校验（同源 `/api/`、`/admin-api/`、CRUD 方法、参数名、拒绝外部 URL/穿越/`javascript:`/`/internal/`）；补充正反单测；无表结构/迁移变更。
5. **文档与报告**：评审/记录/交付文档九篇同步，新增 `2026-12-19-full-verify-report.md`（见 §6）；任务盘与台账登记。

## 2. 涉及文件（主要）

- `apex-shared-parent/apex-infrastructure-persistence/.../MybatisPlusConfig.java` 及测试；
- `apex-components-parent/apex-system/.../lowcode/*`（Repository/Impl/Service/Validator/Tests）；
- `apex-components-parent/apex-system/.../arch/NoAutowiredArchTest.java`、`ContextBoundaryArchTest.java`、`BusinessDddLayeringArchTest.java`；
- `apex-components-parent/apex-system/.../SystemMessageHandler.java`、`SystemMessageApplicationService.java` 及测试；
- `apex-components-parent/apex-auth/.../AuthenticationApplicationService.java`、`SessionService.java` 及测试；
- `scripts/governance/audit-backend-rules.sh`；
- 交付文档与 `docs/05-operations/configuration.md`。

## 3. 验证命令与结果

| 项 | 结果 | 证据 |
| --- | --- | --- |
| 针对性单测 | 通过 | `mvnd -pl :apex-system,:apex-auth -am -Dtest='MybatisPlusConfigTest,BusinessDddLayeringArchTest,NoAutowiredArchTest,ContextBoundaryArchTest,FormSchemaServiceTest,PageSchemaServiceTest,SchemaJsonValidatorTest,SystemMessageHandlerTest,AuthenticationApplicationServiceTest,AuthenticationMfaFlowTest,SessionServiceTest' test` |
| R5 整改后定向复验 | 通过 | `mvnd -T1 -B -pl :apex-system -am test -Dtest=BusinessDddLayeringArchTest -Dsurefire.failIfNoSpecifiedTests=false`（1/1）；`mvnd -T1 -B -pl :apex-system,:apex-infrastructure-persistence -am test -Dtest='SchemaJsonValidatorTest,MybatisPlusConfigTest'`（28 + 4 用例，0 失败） |
| 全量门禁 | 见 §6 与 `docs/06-testing/2026-12-19-full-verify-report.md` | `mvnd -T4 -B clean verify` |
| 红线审计 | 通过（0 违规） | `bash scripts/governance/audit-backend-rules.sh --strict` |
| 文档治理 | 见 §6 | `verify-docs.sh --strict`、`check-doc-layout.sh --strict`、`check-doc-refs.sh --strict` |

## 4. 未验证项与风险

- 真实全栈联调（低代码 dataSource 经网关到真实业务端点 + 真实权限种子/租户数据）未执行；
- 真实 MySQL/PostgreSQL Testcontainers 并发门禁沿用既有说明；外部 TC/RocketMQ 等跳过项以全量报告为准；
- 未修改 `docs/reference/ai-knowledge/02-*.md` 的既有未提交改动，租户默认值口径已在本记录/配置文档说明；
- 未创建 Git 提交/未 push；提交后由 R0 回填哈希并更新任务盘/台账。

## 5. 回滚方式

- 按批次 `git revert`；无数据库迁移变更，无数据回滚脚本；
- `MybatisPlusConfig` 缺省值变更可单文件回退（basic 例外仍显式 false）；
- 低代码 `dataSource` 为既有 `schema_json` 可选字段，回退不破坏旧页面。

## 6. 收口记录

- **全量 `clean verify`（最终）**：`source scripts/build/init-build-env.sh && mvnd -T1 -B clean verify`，`BUILD SUCCESS`、退出码 0，45/45 模块 SUCCESS，25:19 min（`Finished at 2026-12-19T22:00:31+08:00`）；日志 `~/.cache/apex-verify-final4.log`。并行度取 `-T1` 的原因与 `-T2/-T4` 历次处置见 [2026-12-19 全量验证报告 §4](../06-testing/2026-12-19-full-verify-report.md#4-本轮失败处置记录最终一次全量成功前)。
- **XML 计数口径**：Surefire 1369 个 XML / 35 模块 / 6563 用例（0 失败 / 0 错误 / 15 跳过）；Failsafe 52 个 XML / 14 模块 / 426 用例（0 失败 / 0 错误 / 19 跳过）；合计 **6989 用例**、34 跳过、0 失败/错误。
- **失败处置**：①mvnd daemon 无响应（非代码失败，`mvnd --stop` 后降并行重跑）；②`SchemaJsonValidator` 2 处 PMD 魔术字（提取 `KEY_DATA_SOURCE`/`KEY_OPERATIONS` 常量，`pmd:check` 通过）；③租户拦截器缺省值收口为 `true` 后，`apex-auth-service` basic 档 2 项单测与 `apex-example` 17 项集成测试因测试无租户上下文 fail-closed 失败，在 `apex-auth-service/src/main/resources/application-basic.yml` 与 `apex-example/src/main/resources/application.yml` 显式 `apex.tenant.enabled: false`；后续独立 R5 指出 `apex-auth-service` dev/prod 仍受共享拦截器影响（MFA verify 无 ThreadLocal 故 fail-closed、登录/找回被注入 default 租户），已在该服务 `application.yml` 全 profile 显式关闭并复验；④R5 整改后两处 Spotless 换行违规（`MybatisPlusConfigTest`、`BusinessDddLayeringArchTest`）按建议修复，全仓 `spotless:check` 通过；⑤三条计时 flake（aggregation IT 5s 超时、tools-build 路径守卫 10s 超时、workflow 租户扫描）均单模块复跑全绿，未改断言/SLA。
- **治理脚本 `--strict`**：`verify-docs.sh`、`check-doc-refs.sh`、`check-doc-layout.sh`、`audit-backend-rules.sh`、`check-memory-sync.sh --worktree`、`git diff --check` 全部退出 0（0 项问题）。
- **独立 R5 首轮（REQUEST_CHANGES）与整改**：首轮独立只读复核提出 2 项必须修——①`BusinessDddLayeringArchTest` 仅按顶层 `domain/` 前缀识别，integration 的 `connector/domain`、`device/infrastructure` 子域未被任何规则命中（“七库守卫”名不副实）；②交付文档（`acceptance-plan`、`requirements-traceability`、`quality-plan`）仅改日期/基线未实质增补，且追踪矩阵头部有“已补充条目”的不实表述。整改：守卫改为按路径段识别层归属并断言 integration 三层实际命中，连接器 Domain 直用 `WebClient` 登记为精确例外（其余层仍禁止服务端 Web 栈）；追踪矩阵新增 §8.1 平台能力与工程护栏 4 条（TENANT-003/ARCH-001/ARCH-002/LC-001），验收方案新增 A-08/A-09/A-10 与 E-08，质量计划 §4 增补三行守卫覆盖；同时采纳建议修：`MybatisPlusConfigTest` 增加 `@Value` 缺省值断言、`SchemaJsonValidatorTest` 增加 `javascript:`/`//`/`/internal/` 反例、任务盘 BE-115 写入范围补登 auth-service 与 example 的租户开关配置。复验结果见评审记录 §5。
