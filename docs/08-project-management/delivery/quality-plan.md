# 质量与验证计划

> **版本**: v1.1
> **核对日期**: 2026-12-19
> **基线提交**: `fbcb3635`（`dev`；本轮整改工作区增量验证，提交后由 R0 回填哈希；2026-10-30 建立时为 `b8e5733`）
> **维护者**: Apex Team

本文档定义交付质量的判定方式：用哪些门禁、覆盖什么范围、以什么证据判定质量。**门禁通过不等于运行验收通过**，两类证据分别登记。

---

## 1. 质量目标

| 维度 | 目标 | 判定方式 |
| --- | --- | --- |
| 构建一致性 | 全反应堆 `BUILD SUCCESS` | `mvnd -T4 -B clean verify` 退出码 |
| 单元与集成测试 | `Failures: 0 / Errors: 0` | Surefire / Failsafe 报告 |
| 代码格式 | 零违规 | `spotless:check` |
| 静态规则 | 零阻断违规 | `pmd:check`（p3c 规则集） |
| 覆盖率 | 行 ≥ 60%、分支 ≥ 50%（父 POM 默认） | `jacoco:check` |
| 分层与边界 | 架构测试通过 | ArchUnit 测试类 |
| 数据库迁移 | MySQL / PostgreSQL 版本集合一致 | `FlywayMigrationVersionTest` |
| 接口文档一致性 | 路由与 OpenAPI 声明一致 | `RouterOpenApiCoverageTest` |
| 文档链接 | 零断链 | `scripts/ci/check-doc-links.sh` |
| 文档与仓库治理 | 自检 0 项 | `scripts/governance/*.sh --strict`（见 §3.3） |

> 覆盖率阈值、排除项与模块生效范围以父 POM 的有效配置和实际报告为准，不以文档描述代替。

---

## 2. 构建环境要求

| 项 | 要求 | 依据 |
| --- | --- | --- |
| JDK | SDKMAN `21.0.13.0+9-tem` | [.sdkmanrc](../../../.sdkmanrc) |
| 构建工具 | Maven Daemon `2.0.0-rc-3` | 同上 |
| 本地仓库 | `~/.m2/repository` | 仓库约定 |
| 环境激活 | 先 `source scripts/build/init-build-env.sh` 或 `sdk env` | 同上 |

> 不得使用 `~/.sdkman/candidates/java/current`，该链接可能漂移到不兼容 JDK。不得回退到系统 `mvn`。

---

## 3. 分层门禁

### 3.1 快速验证（提交前）

| 命令 | 范围 | 用途 |
| --- | --- | --- |
| `mvnd -T4 -B -pl <模块> -am test` | 受影响模块及其依赖 | 快速确认改动未破坏上游 |
| `mvnd -T4 -B spotless:check` | 全仓 | 格式检查 |
| `git diff --check` | 变更文件 | 空白错误 |

### 3.2 完整门禁（发布前）

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B clean verify
```

绑定在 `verify` 阶段的检查：Surefire、Failsafe（`*IntegrationTest`、`*E2ETest`、`FlywayMigrationStartupTest`）、Spotless、PMD/p3c、JaCoCo。

**通过标准**：反应堆全部模块 `BUILD SUCCESS`，测试 `Failures: 0 / Errors: 0`。

### 3.3 文档与治理门禁

治理脚本默认只警告，`--strict` 才产生非零退出码；下表统一按 `--strict` 执行。

| 命令 | 校验内容 |
| --- | --- |
| `bash scripts/governance/verify-docs.sh --strict` | 六标准目录与索引、任务大盘、私有目录边界、图表数量门槛（SVG ≥ 271 / MMD ≥ 92）、`.mmd`↔`.svg` 配对、目录结构 |
| `bash scripts/governance/check-doc-layout.sh --strict` | `docs/` 一级目录 README、总览表覆盖、根目录散落业务文档 |
| `bash scripts/governance/check-doc-refs.sh --strict` | 活文档私有路径残留与 Markdown 断链（含白名单豁免） |
| `bash scripts/governance/check-memory-sync.sh --msg "<提交信息>"` | 改动是否登记记忆台账、提交信息是否带 `memory:` 标记 |
| `bash scripts/governance/audit-backend-rules.sh --strict` | 后端编码红线静态扫描（注解式控制器、`@Autowired`、`BeanUtils`、手写 Logger、构建环境） |
| `bash scripts/governance/check-helm-chart.sh` | Helm chart 静态约束；环境装有 helm 时追加 `helm lint` 与 `helm template`，未装时明确输出「未验证」 |
| `bash scripts/governance/check-service-data-ownership.sh --strict` | 服务数据所有权与跨服务同名表 |
| `bash scripts/ci/check-doc-links.sh` | 全仓 Markdown 本地路径、大小写、锚点 |
| `bash scripts/ci/check-doc-consistency.sh` | 版本号一致性、环境变量文档覆盖、Handler Javadoc、路由文档存在性、Flyway 命名规范 |
| `bash scripts/ci/check-springdoc-coverage.sh` | SpringDoc 注解覆盖率阈值 |
| `bash scripts/ci/check-api-contract-gate.sh --strict` | 契约敏感路径变更是否附随 `docs/specs/` 规格 |
| `bash scripts/dev/apex-preflight.sh` | 开工预检：分支与远端、附录 A 完整性、台账、治理脚本、图表基线、工具链（`--fast` 跳过远端与治理自检，`--commit` 追加台账暂存检查） |

> 链接检查依赖 `apex-tools-deployment/target/local-deployment.jar`；JAR 缺失时脚本会自动构建。
> `check-service-data-ownership.sh` 对 `apex-gateway` 以 `[KNOWN]` 例外展示（访问日志库无迁移链，见 [风险登记册](./risk-register.md) R-12），不阻断。

---

## 4. 已有架构检查的实际覆盖

| 检查 | 模块 | 覆盖内容 | 不覆盖 |
| --- | --- | --- | --- |
| `LayeringArchTest` | apex-system | domain/application/infrastructure 分层；部分 Query/Statistics/LogService 例外 | 其他业务库 |
| `BusinessDddLayeringArchTest` | apex-system（源码扫描七业务库） | system/auth/workflow/file/office/integration/knowledge 的 domain/application/infrastructure 依赖方向；按路径段识别层归属（含 integration 的 `connector/domain`、`device/infrastructure` 子域），并断言 integration 三层均被实际命中；连接器 Domain 直接使用 `WebClient` 为登记例外 | 运行期装配、跨库调用语义 |
| `NoAutowiredArchTest` | apex-system | `@Autowired` 与字段注入（含全限定 `@Value` 写法） | 构造器参数语义、运行期注入结果 |
| `ContextBoundaryArchTest` | apex-system | 上下文边界（含 knowledge 上下文） | 跨上下文调用语义 |
| `TenantIsolationArchTest` | apex-infrastructure-persistence | persistence 范围 `@InterceptorIgnore` 禁用 | 业务表字段完整性 |
| `TimeFieldArchTest` | apex-infrastructure-persistence | 指定命名时间字段类型 | 全部时间字段 |
| `GatewayArchTest` | apex-gateway | 网关包边界、业务层与 Servlet 依赖 | 路由正确性 |
| `NoBoundedElasticArchGuardTest` | apex-system | 指定目录直接使用 `boundedElastic` | 全仓调度器 |
| `SystemServiceBoundaryTest` | apex-system-service | 扫描声明与类可加载性 | 实际服务启动 |
| `FlywayMigrationVersionTest` | apex-system | MySQL/PostgreSQL 版本集合一致与连续性 | SQL 语义等价 |
| `PersistenceContractTest` | apex-auth | auth domain 与持久化边界 | 业务逻辑 |
| `BuildManifestSyncTest` | apex-tools-build | 模块注册表与根 POM 递归聚合集合、打包插件、`release.sh` 服务清单一致 | 运行期装配 |

> 这些检查只覆盖其声明范围。业务变更还需验证实际调用链、失败路径、事务回滚与权限行为。

---

## 5. 测试资产现状

| 模块 | 测试类数量 | 说明 |
| --- | --- | --- |
| `apex-system` | 282 | 主要业务域 |
| `apex-auth` | 67 | 认证域 |
| `apex-common` | 61 | 共享工具与注解 |
| `apex-office-service` | 50 | 办公服务与迁移 |
| `apex-auth-service` | 31 | 认证服务与集成测试 |
| `apex-integration` | 29 | 连接器与设备接入 |
| `apex-infrastructure-messaging` | 26 | 消息与 Outbox |
| `apex-gateway` | 25 | 路由与熔断 |
| `apex-office` | 22 | 办公域 |
| `apex-infrastructure-cache` | 21 | 缓存 |
| `apex-workflow-service` | 21 | 工作流服务 |
| `apex-knowledge` | 17 | 知识库域 |
| `apex-infrastructure-integration` | 16 | 第三方集成 |
| `apex-infrastructure-persistence` | 14 | 持久化与数据权限 |
| `apex-knowledge-service` | 11 | 知识库服务 |
| `apex-tools-deployment` | 10 | 运维工具 |
| `apex-file` | 11 | 文件域 |
| `apex-aggregation-service` | 8 | 只读聚合 |
| `apex-file-service` | 9 | 文件服务 |
| `apex-infrastructure-remote` | 8 | 远程调用 |
| `apex-seata-spring-boot-starter` | 8 | 分布式事务模式 |
| `apex-integration-service` | 7 | 集成服务装配 |
| `apex-workflow` | 7 | 工作流域 |
| `apex-boot-all` | 5 | 组合装配 |
| `apex-tools-build` | 5 | 构建管理 |
| `apex-api-contract` | 4 | 跨服务契约 |
| `apex-example` | 4 | 示例与能力集成 |
| `apex-storage-spring-boot-starter` | 4 | 存储策略 |
| `apex-job-spring-boot-starter` | 3 | 任务执行器 |
| `apex-masking-service` | 3 | 脱敏服务 |
| `apex-job-service` | 2 | 任务代理 |
| `apex-license-spring-boot-starter` | 2 | 授权校验 |
| `apex-system-service` | 3 | 启动装配 |
| `apex-domain` | 1 | 基础实体 |
| `apex-generator` | 1 | 代码生成 |
| `apex-infrastructure`、`apex-license-tools` | 0 | 旧坐标兼容聚合 / 无测试 |

**合计**: 798 个测试类（2026-12-19 逐模块实测求和，覆盖全部 37 个 JAR 模块；含新增 `BusinessDddLayeringArchTest` 等）。

> 数量为各模块 `src/test` 下 `*Test.java` 文件数（2026-12-19 统计），不等于用例数，也不代表全部通过。通过与否以最近一次 `verify` 的实际报告为准。

---

## 6. 已归档的验证证据

| 证据 | 位置 | 结论 | 时效 |
| --- | --- | --- | --- |
| 完整回归门禁 | [2026-12-03 全量验证报告](../../06-testing/2026-12-03-full-verify-report.md)；[2026-12-19 全量验证报告](../../06-testing/2026-12-19-full-verify-report.md) | 门禁命令 `mvnd -T4 -B clean verify`；最新实跑结果与计数以 2026-12-19 报告为准（含 TC/双库、RocketMQ 等外部环境跳过项） | 2026-12-19，`dev` |
| 完整回归门禁（历史） | [虚拟线程压测报告](../../06-testing/virtual-thread-bench/20261027/report.md) | `mvnd -T4 -B clean verify` BUILD SUCCESS，31 模块，Surefire 5057 / Failsafe 389，`Failures: 0 / Errors: 0` | 2026-10-27，早于 `b8e5733` |
| 各模块测试报告 | [TEST_REPORT.md](../../06-testing/TEST_REPORT.md)、[gateway](../../06-testing/gateway-module-test-report.md)、[workflow](../../06-testing/workflow-module-test-report.md)、[contract](../../06-testing/contract-module-test-report.md)、[auth-center JWT/JWKS](../../06-testing/auth-center-jwt-jwks-test-report.md) | 模块级结论，范围见各报告 | 2026-10-29 前后 |
| 微服务验收 | [microservice-acceptance-checklist.md](../checklists/microservice-acceptance-checklist.md) | 离线项已满足，在线项待环境 | 2026-10-12 |
| Python→Java 工具迁移 | [迁移总结](../../06-testing/python-to-java-tools-migration-summary-20261021.md) | 链接检查器已 Java 化 | 2026-10-21 |
| 真实集群清单校验 | [治理脚本说明 · check-k8s-cluster 实测记录](../../../scripts/governance/README.md) | OrbStack K8s 上 helm 渲染 50/50、原生清单 3 文件通过服务端 dry-run；仅覆盖单服务（脱敏服务） | 2026-11-29 |

> **时效声明**：每份证据只覆盖产出时的基线。原登记的未提交 V70～V72 迁移已于 2026-10-31 随 `0e9dba36` 入库（[风险登记册](./risk-register.md) R-01 已于 2026-11-14 关闭）。发布前仍必须以当前基线重跑完整门禁。

---

## 7. 验证范围

### 7.1 文档集建立时的验证（2026-10-30）

当时仅新增文档，未修改代码、配置或迁移。实际执行的检查：

| 检查 | 命令 | 结果 |
| --- | --- | --- |
| 文档链接与锚点 | `bash scripts/ci/check-doc-links.sh` | 建立文档集后重跑，见文末记录 |
| 空白错误 | `git diff --check` | 通过 |
| 事实抽样复核 | 人工比对源码/配置 | 见各文档“证据”列 |

**未执行**：Java 编译、单元测试、Failsafe、Spotless、PMD、JaCoCo。

### 7.2 CI 覆盖边界（2026-12-05）

| 工作流 | 实际执行 | 不覆盖 |
| --- | --- | --- |
| `ci-cd.yml` · 代码质量 | `clean compile spotless:check`、`pmd:check`、SpringDoc 覆盖率、契约变更门禁 | JaCoCo |
| `ci-cd.yml` · 单元测试 | `-P basic` 下 `clean test jacoco:report` | 只出报告，不判定覆盖率阈值；只跑 basic 档 |
| `ci-cd.yml` · 集成测试 | `-P standard` 下 failsafe 套件 | 显式跳过 JaCoCo 与单元测试 |
| `doc-consistency-check.yml` | 文档一致性 + 治理脚本 `--strict` 门禁 | — |
| `doc-link-check.yml` | 内部链接检查（阻断）；外链巡检（不阻断） | — |
| `release.yml`（标签触发） | `mvnd -T4 -B test` 后三档打包与交付包校验 | 完整 Failsafe 套件与 JaCoCo 阈值 |

> **完整门禁（全量 Failsafe + JaCoCo 阈值）在 CI 中不执行**。发布候选版本的 A-01、A-06 证据必须由同一提交上的本地 `mvnd -T4 -B clean verify` 记录提供，不得以 CI 绿灯替代。

---

## 8. 发布前门禁清单

发布候选版本必须逐项完成，缺一不可：

- [ ] `mvnd -T4 -B clean verify` 全反应堆通过（含未提交改动提交后）
- [ ] Spotless / PMD / JaCoCo 报告无阻断项
- [ ] MySQL 与 PostgreSQL 迁移在真实库执行成功
- [ ] 三档构建产物均可启动
- [ ] 服务间路由与鉴权联调通过
- [ ] 许可与授权路径验证（有效 License 放行、无效降级）
- [ ] 文档链接检查通过
- [ ] 治理门禁 0 项（`verify-docs.sh` / `check-doc-layout.sh` / `check-doc-refs.sh` 三个 `--strict`，`audit-backend-rules.sh --strict` 无阻断）
- [ ] 交付物完整性校验（见 [交付物清单](./deliverables.md) §5）对三档包全部通过

---

## 9. 例外与豁免

| 场景 | 处理 | 批准 |
| --- | --- | --- |
| 真实 Redis/HTTPS 计时敏感测试偶发超时 | 分析日志后重跑或降低并行度，不放宽 SLA 断言 | 技术负责人 |
| 缺少 TC/双库导致 Seata 端到端测试跳过 | 单独披露为“未验证”，不计为通过 | 技术负责人 |
| 云桶测试缺少凭据 | 单独披露，不计为通过 | 技术负责人 |
| 覆盖率阈值调整 | 需说明理由并在本文件登记 | 架构负责人 |

---

**维护者**: Apex Team
**下次核对**: 每个发布候选版本
