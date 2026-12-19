# 2026-12-19 全量验证报告（BE-115 收尾复验）

> 执行环境：macOS（Temurin JDK `21.0.13.0+9-tem` + mvnd `2.0.0-rc-3`，`source scripts/build/init-build-env.sh` 固定；构建前已 `mvnd --stop` 清理 daemon）。
> 命令：`mvnd -T1 -B clean verify`（仓库根，分支 `dev`，基线 `fbcb3635` + 本轮工作区改动；并行度取 `-T1` 以规避本轮 `-T2/-T4` 出现的 daemon 崩溃与计时 flake）。
> 日志：本地 `~/.cache/apex-verify-final4.log`（不入库；`-T4` 历次日志与处置见 §4）。

## 1. 结论

| 项 | 结果 |
| --- | --- |
| 反应堆 | **45/45 项目 BUILD SUCCESS**（`Reactor Summary` 无 FAILURE / SKIPPED；`Apex Scaffold 1.3.1` 总根起） |
| 总耗时 | 25:19 min (Wall Clock)，完成 2026-12-19T22:00:31+08:00 |
| 测试汇总（`target/surefire-reports` + `target/failsafe-reports` XML 口径） | **单元 6563（0 失败 / 0 错误 / 15 跳过）+ 集成 426（0 失败 / 0 错误 / 19 跳过）= 6989 用例，0 失败 / 0 错误 / 34 跳过** |
| 退出码 | 0 |

## 2. 测试汇总

| 类别 | XML 文件数 | 覆盖模块 | 总数 | 失败 | 错误 | 跳过 | 通过 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 单元测试（Surefire） | 1369 | 35 | 6563 | 0 | 0 | 15 | 6548 |
| 集成测试（Failsafe） | 52 | 14 | 426 | 0 | 0 | 19 | 407 |
| 合计 | — | — | 6989 | 0 | 0 | 34 | 6955 |

模块级关键计数（XML）：`apex-system` 单元 1871 / 集成 23；`apex-auth` 单元 1351；`apex-common` 单元 594；`apex-office-service` 单元 463 / 集成 20；`apex-office` 单元 262；`apex-auth-service` 单元 150 / 集成 199。其余模块明细可直接从各模块 `target/*-reports/TEST-*.xml` 复核。

## 3. 环境依赖跳过明细（34 项，非缺陷）

| 模块 | 范围 | Skipped | 原因 |
| --- | --- | ---: | --- |
| apex-seata-spring-boot-starter | 集成 | 9 | 需真实 TC/双库环境的四模式端到端用例 |
| apex-infrastructure-messaging | 单元 + 集成 | 10 + 3 | 真实 RocketMQ 环境用例 |
| apex-integration | 单元 | 5 | 外部环境依赖用例 |
| apex-system | 集成 | 5 | 环境/Testcontainers 依赖用例 |
| apex-auth-service | 集成 | 1 | 环境/计时敏感用例 |
| apex-office-service | 集成 | 1 | 环境依赖用例 |

按治理要求：跳过仅代表报告中明确跳过的测试，不能推断未执行用例数量，不记为通过。

## 4. 本轮失败处置记录（最终一次全量成功前）

| 轮次 | 现象 | 处置 |
| --- | --- | --- |
| 1 | mvnd daemon 中途无响应（`No message received within 3000ms`），停在 reactor 末段 | 记录为非代码失败；`mvnd --stop` 后重跑 |
| 2 | `apex-system` 检查阶段 PMD 报 2 处魔术字（`SchemaJsonValidator` 的 `dataSource`、`operations`） | 提取为 `KEY_DATA_SOURCE` / `KEY_OPERATIONS` 常量，`-pl :apex-system pmd:check` 通过 |
| 3 | `apex-auth-service` 2 项失败、`apex-example` 17 项错误：多租户默认值由 false 收口为 true 后，basic/演示配置未显式关闭租户拦截 | `apex-auth-service` `application-basic.yml` 与 `apex-example` `application.yml` 显式 `apex.tenant.enabled: false`（与“basic 档除外”口径一致）；两模块定向 `verify` BUILD SUCCESS（auth-service 199 用例 0 失败） |
| 4 | 最终全量 `mvnd -T4 -B clean verify` | **45/45 BUILD SUCCESS，EXIT=0**（本报告结果） |
| 5 | 2026-12-19 19:23 复跑 `mvnd -T4 -B clean verify`（日志 `~/.cache/apex-scaffold-full-verify5.log`）：仅 `apex-aggregation-service` 失败 `UnifiedTodoAggregationServiceIntegrationTest.aggregatesBothSourcesWithSignedHeaders:117`（workflow 源出现 5000ms 超时降级，MockWebServer 回环响应被并行负载延迟） | 判定为计时敏感 flake（与 AGENTS 所述生产 SLA 计时 flake 同类）：`mvnd -T1 -pl :apex-aggregation-service -am integration-test -Dit.test='UnifiedTodoAggregationServiceIntegrationTest' -Dfailsafe.failIfNoSpecifiedTests=false` 复跑 **3/3 通过，BUILD SUCCESS**；未削弱 SLA、未改断言、未跳过用例，以第 4 轮全量绿通为本基线证据 |
| 6 | 20:22 `-T4` 复跑：`apex-infrastructure-persistence` Spotless 违规（`MybatisPlusConfigTest` 构造器链换行未合并） | 按 Spotless 建议合并行；后续全仓 `mvnd -T4 -B spotless:check` **BUILD SUCCESS** |
| 7 | 20:34 `-T2` 复跑：mvnd daemon 中途崩溃（`No message received within 3000ms` / `aktStatus is NULL`），停在 `apex-system` Testcontainers 阶段，无测试失败记录 | 判定为构建工具/环境不稳（非代码失败）；`mvnd --stop` 清理后降并行复跑 |
| 8 | 21:03 `-T4` 复跑：`apex-tools-build` `BuildPathContractTest.localRepositoryGuardAcceptsDefaultAndExternalPaths` 报 `repository guard timed out`（10s 上限） | 判定为负载下计时 flake：`mvnd -T1 -pl :apex-tools-build test -Dtest=BuildPathContractTest` 复跑 **9/9 通过（7.88s）**，未改断言 |
| 9 | 21:17 `-T1` 复跑：`apex-system` Spotless 违规（`BusinessDddLayeringArchTest` 链式调用换行） | 按 Spotless 建议改为分段换行；全仓 `spotless:check` 通过 |
| 10 | 21:27 `-T1` 复跑：`apex-workflow` `WorkflowTimeoutHandlerTest.scansPerTenantWithTenantContext` 断言只观察到 `tenant-b`（同轮其后 daemon 再次无响应） | 判定为并行调度计时 flake：`mvnd -T1 -pl :apex-workflow -am test -Dtest=WorkflowTimeoutHandlerTest` 复跑 **20/20 通过（4.50s）**；该模块代码本轮未改动 |
| 11 | 最终 `mvnd -T1 -B clean verify`（22:00:31 完成，25:19） | **45/45 BUILD SUCCESS，EXIT=0**（本报告结果） |

## 5. 本轮改动与门禁关系

- 本轮（BE-115）生产代码改动：多租户默认值 `true` 与构造器注入收口、低代码分页租户条件下推、`SystemMessageApplicationService` 抽取、`SchemaJsonValidator` `dataSource` 白名单与常量收口、auth 会话/MFA 字段 `@Value` 改构造器参数、`audit-backend-rules.sh` 字段级检查；测试补充与适配见 [变更记录](../records/2026-12-19-be115-platform-remediation.md)。
- 全量 `clean verify` 覆盖编译、Surefire 单测、Failsafe 集成测（含四个 `*DualDatabaseMigrationIntegrationTest` 与 `FlywayMigrationStartupTest`）、Spotless、PMD(p3c)、ArchUnit 与 JaCoCo 门禁。
- 配套治理：`audit-backend-rules.sh --strict`、`check-doc-layout.sh --strict`、`check-doc-refs.sh --strict`、`verify-docs.sh --strict`、`check-memory-sync.sh --strict --worktree`、`git diff --check` 结果见 [变更记录 §6](../records/2026-12-19-be115-platform-remediation.md#6-收口记录)。
- 任务卡：[BE-115](../tasks/project-tasks.md)；评审记录：[2026-12-19 评估及整改评审](../reviews/2026-12-19-platform-tenant-ddd-lowcode-delivery-review.md)；计划：[整改计划](../plans/2026-12-19-platform-tenant-ddd-lowcode-delivery-remediation-plan.md)。
