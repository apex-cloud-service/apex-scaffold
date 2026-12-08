# 2026-12-08 网关访问日志库所有权收口与构建档位标识全覆盖（BE-088 / BE-090）

## 1. 背景与目标

[BE-087](2026-12-05-be087-delivery-compliance.md) 整改收尾时登记了三张后续卡（BE-088 / BE-089 / BE-090）。本轮关闭其中两张待裁决项：

| 任务卡 | 问题 | 方案 |
| --- | --- | --- |
| [BE-088](../tasks/project-tasks.md) | `apex-gateway` 声明 `apex_gateway` 数据源、`R2dbcAccessLogRepository` 写 `sys_gateway_access_log`，但该表只由 **system** 迁移链 V60/V87 建在 `apex_system` 库，网关默认库中无任何建表来源 | [方案文档](../specs/2026-12-08-be088-gateway-access-log-ownership.md) 方案 A（业主选定） |
| [BE-090](../tasks/project-tasks.md) | `apex-build.properties` 只在 `apex-system` 模块，发布包 8 个服务 JAR 中只有 `apex-system-service` 能自证构建档位，`verify-distribution.sh` 第 2 项实际只覆盖 1/8 | 标识下沉到所有服务都依赖的 `apex-common` |

BE-089（`verify-middle-platform.sh` 定向模式模块列表拼接缺陷）已于 `b53c7c14` 单独关闭，不在本记录范围。

角色：R0 / 执行 ZCode；基线 `dev` @ `6226a758`。**独立复核未完成**（见 §6）。

## 2. BE-088 改动清单

### 2.1 落地形态：两侧幂等并存

方案 A 原始设计是「网关新增迁移链 + 从 system 移除 V60/V87」。落地时发现**不能删 system 的 V60/V87**：

Flyway 的 `validate` 会校验「已执行的迁移文件是否仍在本地」。删除后，所有已部署的 `apex_system` 库启动时报
`Detected applied migration not resolved locally`，服务直接起不来；这也违反 AGENTS.md「不修改、删除、重排已经执行的历史迁移」。
故落地为**两侧并存**，裁决理由写入方案文档 §4.1。

| 文件 | 改动 |
| --- | --- |
| `apex-services-bom/apex-gateway/src/main/resources/db/migration/mysql/V1__create_gateway_access_log.sql` | 新增。幂等建表（`CREATE TABLE IF NOT EXISTS`），16 列（含 `client_id`）+ 4 个二级索引，与 system V60 + V87 合并形态等价 |
| `apex-services-bom/apex-gateway/src/main/resources/db/migration/postgresql/V1__create_gateway_access_log.sql` | 新增。同结构 PG 版 |
| `apex-services-bom/apex-gateway/pom.xml` | 新增 `spring-boot-starter-jdbc`、`flyway-core`、`flyway-mysql`、`flyway-database-postgresql`、`mysql-connector-j`、`postgresql`，全部 `scope=runtime`。另在 `test-support` classifier JAR 的 `maven-jar-plugin` execution 中排除 `db/migration/**`（见 §4 第 1 项） |
| `apex-services-bom/apex-gateway/src/main/resources/application.yml` | 新增 `spring.datasource`（HikariCP，`maximum-pool-size: 2`）与 `spring.flyway`（`enabled: ${GATEWAY_FLYWAY_ENABLED:true}`、`locations: classpath:db/migration/mysql`、`baseline-on-migrate`、`baseline-version: 0`、`validate-on-migrate`），与既有 R2DBC 并存、连同一个 `apex_gateway` 库 |
| `scripts/governance/check-service-data-ownership.sh` | `SHARED_TABLES` 增 `sys_gateway_access_log`（附注释说明两侧并存是刻意的）；`KNOWN_NO_MIGRATION` 清空（网关已有迁移链） |
| `docs/specs/2026-12-08-be088-gateway-access-log-ownership.md` | 新增 §4.1 实施裁决与关键约束 |
| `docs/specs/README.md`、`docs/README.md` | 按 AGENTS §0.2 第 5 条登记方案文档（此前只建文件未登记） |

### 2.2 网关为何可以引入 JDBC

Flyway 只支持 JDBC。网关引入 `spring-boot-starter-jdbc` 后仍保持 WebFlux：`GatewayArchTest` 只禁 `javax.servlet` / `jakarta.servlet`，
不涉及 JDBC。网关 171 个测试（含架构测试）全部通过。

### 2.3 数据所有权门禁的已知代价

`sys_gateway_access_log` 现在被 system 与 gateway 两条迁移链各定义一次，门禁的跨服务同名表检测会报重复。
按方案文档 §4.1 的裁决，在 `SHARED_TABLES` 白名单登记并写明原因与退出条件（待所有部署库完成迁移历史清理后，
再移除 system 侧并从白名单删除）。

## 3. BE-090 改动清单

| 文件 | 改动 |
| --- | --- |
| `apex-shared-parent/apex-common/src/main/resources/apex-build.properties` | 新增。`build.profile.id=@build.profile.id@`、`build.version=@project.version@` |
| `apex-shared-parent/apex-common/pom.xml` | 新增 `<resources>` 块：只对 `apex-build.properties` 开 filtering，其余资源不过滤 |
| `apex-components-parent/apex-system/src/main/resources/apex-build.properties` | 删除 |
| `apex-components-parent/apex-system/pom.xml` | 移除原资源过滤配置，替换为说明注释（指向 `apex-common`） |
| `scripts/release/verify-distribution.sh` | `read_build_profile()` 兼容 `apex-common` 与 `apex-system` 两个嵌套位置；判定从「全部读不到才失败」改为「任一服务 JAR 读不到即失败」；输出改为「N 个服务 JAR 全部读到档位标识」 |

`apex-system` 模块本身仍保留 `apex-build.properties` 的兼容读取路径，因为旧发布包与部分测试仍可能引用该位置。

## 4. 执行中暴露并处置的问题

| # | 问题 | 处置 |
| --- | --- | --- |
| 1 | **BE-088 引入的迁移脚本撞了 office 的双库迁移测试**：网关的 `test-support` classifier JAR 按 `target/classes` 原样打包，把新增的 `db/migration/{mysql,postgresql}/V1__*.sql` 也带了进去；`apex-office-service` 与 `apex-aggregation-service` 以 test scope 依赖该 JAR，其双库测试用 `classpath:db/migration/<vendor>` 扫描**整个测试 classpath**，于是同时看到 office 的 V1 与网关的 V1，Flyway 报 `Found more than one migration with version 1`，`OfficeDualDatabaseMigrationIntegrationTest` 4 个用例全 Error | 在 `test-support` execution 的 `maven-jar-plugin` 配置里加 `<excludes><exclude>db/migration/**</exclude></excludes>`，让该 JAR 只交付类。验证：`unzip -Z1` 确认 test-support JAR 内只剩 `db/` 空目录、主 JAR 内迁移脚本仍在；`mvnd -T1 -pl :apex-office-service -am integration-test -Dit.test='*DualDatabaseMigrationIntegrationTest'` → **4/4 通过** |
| 2 | 首次单独重跑 office 双库测试时用了 `-DfailIfNoTests=false`，Failsafe 不认这个属性，报 `No tests matching pattern ... were executed` 并中断整个反应堆（连总根 POM 都 FAILURE） | 改用 Failsafe 的正确属性名 `-Dfailsafe.failIfNoSpecifiedTests=false`，重跑成功 |

## 5. 验证证据

### 5.1 网关模块

| 检查 | 命令 | 结果 |
| --- | --- | --- |
| 编译打包 | `mvnd -T4 -B -pl :apex-gateway -am -DskipTests package` | BUILD SUCCESS |
| 网关单元/架构测试 | `mvnd -pl :apex-gateway test` | 171 个测试全过（含 `GatewayArchTest`） |
| test-support JAR 内容 | `unzip -Z1 apex-gateway-1.3.1-test-support.jar \| grep db/` | 只剩 `db/` 空目录，无迁移脚本 |
| 主 JAR 内容 | `unzip -Z1 apex-gateway-1.3.1.jar \| grep BOOT-INF/classes/db/` | 迁移脚本在包内（启动期 Flyway 需要） |

### 5.2 迁移脚本真实执行

| 检查 | 方式 | 结果 |
| --- | --- | --- |
| MySQL 建表 | 临时 MySQL 9.0 容器手工执行 `V1__create_gateway_access_log.sql` | 16 列 + 4 个二级索引建成 |
| 幂等性 | 同一容器二次执行 | 无报错（`CREATE TABLE IF NOT EXISTS` + 索引存在性判断） |
| Flyway 真实执行 | `flyway-maven-plugin` 对 MySQL 容器跑迁移 | `flyway_schema_history` 记录 `version=1, success=1` |

### 5.3 治理与门禁

| 检查 | 命令 | 结果 |
| --- | --- | --- |
| 数据所有权 | `bash scripts/governance/check-service-data-ownership.sh --strict` | exit=0，`apex-gateway` 显示 1 张表，无 `[KNOWN]` 例外 |
| 交付包校验 | `bash scripts/release/verify-distribution.sh <包> --strict` | 10/10 通过；第 2 项输出「8 个服务 JAR 全部读到档位标识」 |
| 档位覆盖实测 | 对 8 个服务 JAR 逐个 `read_build_profile` | 8/8 读到 `build.profile.id=basic`（basic 档构建） |

### 5.4 全量门禁

`mvnd -T4 -B clean verify`（基线 `dev` @ `6226a758` + 本轮改动）：

| 项 | 结果 |
| --- | --- |
| 反应堆 | **45 / 45 SUCCESS，0 FAILURE** |
| 测试用例 | **6729 个，0 失败 / 0 错误 / 34 跳过**（聚合 1384 份 surefire + failsafe XML 报告） |
| Spotless / PMD / JaCoCo | 随 `verify` 绑定，全部通过 |

其中 `OfficeDualDatabaseMigrationIntegrationTest`（§4 第 1 项的回归点）在全量 `-T4` 下 4/4 通过，不再需要单模块重跑。

配套治理门禁：

| 检查 | 结果 |
| --- | --- |
| `bash scripts/governance/verify-docs.sh --strict` | 0 项问题 |
| `bash scripts/governance/check-doc-layout.sh` | 0 项 |
| `bash scripts/ci/check-doc-links.sh` | 964 md / 17 html / 4482 链接，0 断裂 |
| `bash scripts/governance/check-service-data-ownership.sh --strict` | exit=0，0 项问题 |
| `git diff --check` | 干净 |

### 5.5 推送后 CI 实跑

`dev` / `test` / `master` 三支同点 `ec69d855`，四个工作流 × 三支 = **12 / 12 全 success**：

| 工作流 | dev | test | master |
| --- | --- | --- | --- |
| CI/CD Pipeline | success | success | success（含 Build Podman Image 8/8） |
| Security Scan | success | success | success |
| 文档与治理门禁 | success | success | success |
| 文档链接检查 | success | success | success |

## 6. 未验证项与复核状态

- **独立 R5 复核未完成**：本轮由执行者自查，未指派独立复核者。按 AGENTS §0.9 第 5 条，BE-088 涉及数据库迁移与模块 POM，
  关闭前应有 R5 `APPROVE`。任务卡状态标为「已完成」是执行完成，**不代表已通过独立复核**。
- **未在真实多租户/生产库验证**：迁移脚本只在临时容器验证，未对存量 `apex_gateway` 库做升级演练。
- **两侧并存的长期代价**：`sys_gateway_access_log` 由两条迁移链定义，后续任一侧改表结构都需同步另一侧，否则新老库结构会漂移。
  退出条件写在方案文档 §4.1 与门禁脚本注释中。

## 7. 回滚方式

逐笔 `git revert`。BE-088 回滚后网关恢复为「无迁移链 + `[KNOWN]` 例外」，访问日志保持默认关闭；
BE-090 回滚后档位标识回到只在 `apex-system`、校验脚本覆盖面回到 1/8。
两侧并存形态下，回滚不涉及任何已部署库的迁移历史清理。
