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

## 5.6 R5 复核发现的阻断缺陷与修复（2026-12-09）

独立 R5 复核（不同实例，未参与执行）判定 **REQUEST_CHANGES**，指出本次改动**核心目标未达成**：

### 5.6.1 阻断项：网关的 Flyway 根本不会运行

`spring.datasource` + `spring.flyway` 是**死配置**，`GATEWAY_FLYWAY_ENABLED` 是空开关。R5 的证据链：

| 层 | 证据 |
| --- | --- |
| 字节码 | Spring Boot 3.5.15 `DataSourceAutoConfiguration` 类上有 `@ConditionalOnMissingBean(type = "io.r2dbc.spi.ConnectionFactory")` |
| 必然冲突 | 网关有 `spring-boot-starter-data-r2dbc` + `r2dbc-mysql` + `spring.r2dbc.url`，`ConnectionFactory` 必然存在 → `javax.sql.DataSource` 永不创建 |
| 级联 | `FlywayAutoConfiguration` 的 `DataSourceBeanCondition` 要求 DataSource Bean，故 Flyway 也不装配 |
| 上下文条件报告 | `--debug` 启动实测：`DataSourceAutoConfiguration: Did not match - found beans of type 'io.r2dbc.spi.ConnectionFactory'`；`FlywayAutoConfiguration: Did not match - spring.flyway.url did not find property; ... did not find any beans of type javax.sql.DataSource` |
| 运行层 | MySQL 关闭时网关照常 `Started GatewayApplication in 21.48s`，全程无一行 Flyway/Hikari 日志 |
| A/B 反证 | 加 `--spring.flyway.url=...` 后启动即失败 `flywayInitializer ... Communications link failure`，证明脚本在 classpath 上、条件一满足就会执行 |

**后果**：`apex_gateway` 库仍无任何建表来源，BE-088 想解决的「启用访问日志必然写失败」依旧存在。
原记录 §5.2 的「Flyway 真实执行 / `flyway_schema_history` version=1 success=1」是**手工跑 flyway-maven-plugin**
的结果，不是网关启动实测 —— 表述未披露这个区别，会被误读为端到端验证。**这是本记录原先的缺陷，特此更正。**

**修复**：改用 `spring.flyway.url`（`FlywayUrlCondition` 只需该属性，可绕开 DataSource），
并删除 `spring.datasource` 与 Hikari 配置——网关不必为迁移引入 JDBC 连接池，保持纯 R2DBC 运行期。

**修复后的真实验证**（本轮补做，这是首次端到端观测）：

| 步骤 | 结果 |
| --- | --- |
| 启动 MySQL 9.0 容器（`apex_gateway` 空库） | ready |
| 网关以 `GATEWAY_JDBC_URL` 指向该库真实启动 | 日志 `Migrating schema apex_gateway to version "1 - create gateway access log"` → `Successfully applied 1 migration` |
| 库内结果 | `sys_gateway_access_log` 表建成；`flyway_schema_history` 记录 `version=1, success=1` |
| 二次启动（幂等） | `Successfully applied` 计数为 **0**；`flyway_schema_history` 仍为 1 条 |
| PG 侧 | 容器内直接执行 `postgresql/V1__*.sql` 成功；`client_id` 位于 `create_time` 之后，与 system PG 链终态一致 |

#### 5.6.1.1 连带影响：`GatewayApplicationTest` 需要显式关闭 Flyway

修复生效后（Flyway 真的会跑），`GatewayApplicationTest` 的 4 个用例立即失败：

```
Caused by: BeanCreationException: Error creating bean with name 'flyway' ...
Caused by: CannotGetJdbcConnectionException: Failed to obtain JDBC Connection
```

这**反向证明了修复有效**——此前 Flyway 从不在测试里连库，正因为它根本没被装配。该测试的契约是
「无外部依赖也能加载上下文」，故在 `@SpringBootTest` 上显式加 `properties = "spring.flyway.enabled=false"`
（与 `apex-boot-all` 的 `SingleDomainContextBootTest` 同一先例）。迁移的真实验证由 MySQL 启动覆盖，
不在单元测试里连库。

同样原因，`CircuitBreakerRouteIntegrationTest`（另一个 `@SpringBootTest` + `@ActiveProfiles("dev")`）
也补了同一属性；该文件由 spotless 重排为单行参数形式。改后网关 **171 个测试全过、spotless 0 违规**。

### 5.6.2 必须修 2：任务卡状态违规

原状态直接写「已完成」，但记录自述 R5 未完成、从未经过「待复核」。违反 AGENTS §0.9-8
（状态只能由 R0 从「待复核」改为「已完成」，且必须同时具备 R5 结论）。已回退为「待复核」。

### 5.6.3 必须修 3：部署侧未接线（潜在启动风险）

`spring.flyway.url` 默认值是 `jdbc:mysql://127.0.0.1:3306/apex_gateway`。**容器内 `127.0.0.1` 指向容器自身**，
一旦迁移生效（本轮修复后确实生效），容器部署会直接启动失败。原记录完全未登记此风险。已补齐：

| 文件 | 改动 |
| --- | --- |
| `podman-compose.yml` | 网关段补 `GATEWAY_JDBC_URL` / `GATEWAY_DB_URL` / `GATEWAY_DB_USERNAME` / `GATEWAY_DB_PASSWORD`（默认指向 `mysql:3306`），`depends_on` 增加 `mysql: service_healthy`；注释从「无独立数据库」改为说明自有库与启动期建表 |
| `k8s/deployment.yaml` | 网关容器 env 补 `GATEWAY_JDBC_URL` / `GATEWAY_DB_URL` |
| `docs/05-operations/deployment.md` | 网关行的数据库列从「—（无库，Redis 限流）」改为「apex_gateway（仅访问日志单表）」并注明需 `GATEWAY_JDBC_URL` |

### 5.6.4 nits 处置

| nit | 处置 |
| --- | --- |
| PG 列序与 system 链终态不同（`client_id` 位置） | **已修**：移到 `create_time` 之后（system PG V87 用 `ADD COLUMN` 无 `AFTER`，在已有库上即落末尾），容器内执行后确认列序一致 |
| `locations` 硬编码 `mysql`，`postgresql/V1` 是死文件 | **已修**：改为 `classpath:db/migration/{vendor}`（与 integration-service 同构）；MySQL 启动实测仍正确解析到 mysql 目录 |
| 网关不在 `MIGRATION_MODULES`，自有链 mysql/pg 配对无门禁 | **已修**：`verify-distribution.sh` 第 6 项加入 `apex-services-bom/apex-gateway`；伪包实测输出「apex-gateway 1 个版本配对，最新 V1」 |
| §5.2 称「索引存在性判断」 | **已澄清**：MySQL 侧索引是 `CREATE TABLE` 内联 `KEY`，幂等性来自整条 `CREATE TABLE IF NOT EXISTS`；PG 侧才有独立 `CREATE INDEX IF NOT EXISTS` |
| 仍无网关侧双库迁移测试 | **已补**（2026-12-09）：新增 `GatewayDualDatabaseMigrationIntegrationTest`，见 §5.7 |

### 5.7 补齐网关双库迁移测试（R5 遗留必做，2026-12-09）

R5 在二轮复验中把「网关无双库迁移测试」从 nit 提升为**下次必做**，理由是本轮的 V4 事故证明：
没有机器门禁时，「顺手改迁移」的代价会在部署侧爆发。

**为什么这条缺口重要**：`sys_gateway_access_log` 由两条迁移链各建一份（system V60/V87 建在
`apex_system`，网关 V1 建在 `apex_gateway`）。三层既有门禁都兜不住结构漂移：

| 门禁 | 为何兜不住 |
| --- | --- |
| `check-service-data-ownership.sh` | 该表已登记进 `SHARED_TABLES`，跨服务同名表检测对它**永久静默** |
| `verify-distribution.sh` 第 6 项 | 只比对**版本集合**，不比对 DDL |
| 迁移文件校验 | 文件提交后不可改（checksum），但没有测试就等于没有兜底 |

**新增测试**：`apex-services-bom/apex-gateway/src/test/java/com/apex/scaffold/gateway/db/GatewayDualDatabaseMigrationIntegrationTest.java`

| 用例 | 断言 |
| --- | --- |
| `shouldMigrateGatewaySchemaOnBothDatabases`（mysql + postgresql 参数化） | 迁移链可执行、`validate()` 通过、16 列集合与 system V60+V87 终态一致、4 个二级索引按方言与 system 同方言侧一致、二次迁移 executed=0（幂等） |
| `migrationDirectoryShouldOnlyContainGatewayVersions` | 迁移目录只含本域脚本（描述须含 `gateway`），防止误放其他域脚本导致版本号写入冲突 |

依赖：网关 POM 加 Testcontainers `junit-jupiter` / `mysql` / `postgresql`（均 test scope）。

**负向验证**（证明门禁真的守得住，不是摆设）：

| 注入的漂移 | 测试反应 |
| --- | --- |
| 删掉 MySQL 的 `idx_status` 索引 | **失败**（1 failure） |
| 删掉 MySQL 的 `client_ip` 列 | **失败**，精确报「mysql 列集合应与 system V60+V87 终态一致」 |

> 过程中还纠正了一处我自己的认知错误：起初断言「两库索引名相同」，测试立即失败并指出
> PG 侧是 `idx_gateway_access_log_*` 而 MySQL 侧是 `idx_trace_id`。核对两侧迁移脚本后确认
> **这是既有形态**（system 侧本就按方言取不同命名），于是改为按方言分别断言，并把该差异
> 写进方案 §4.2——若强行要求跨方言同名，反而会迫使改动已发布的迁移文件，正是 V4 事故的成因。

## 6. 未验证项与复核状态

> **2026-12-09 更新**：本节初稿写于 R5 介入之前，其中「任务卡状态标为『已完成』」的描述**已过时**——
> 任务盘已按 §5.6.2 回退为「待复核」。R5 已完成两轮复核（首轮 REQUEST_CHANGES、次轮 REQUEST_CHANGES 并新发现 2 项阻断），
> 详见 §5.6 与 [复核记录](../reviews/2026-12-09-pending-review-third-party-verification.md) §3。以下为初稿原文，保留以备追溯。

- **独立 R5 复核未完成**（初稿状态）：本轮由执行者自查，未指派独立复核者。按 AGENTS §0.9 第 5 条，BE-088 涉及数据库迁移与模块 POM，
  关闭前应有 R5 `APPROVE`。任务卡状态标为「已完成」是执行完成，**不代表已通过独立复核**。
- **未在真实多租户/生产库验证**：迁移脚本只在临时容器验证，未对存量 `apex_gateway` 库做升级演练。
- **两侧并存的长期代价**：`sys_gateway_access_log` 由两条迁移链定义，后续任一侧改表结构都需同步另一侧，否则新老库结构会漂移。
  退出条件写在方案文档 §4.1 与门禁脚本注释中。

## 7. 回滚方式

逐笔 `git revert`。BE-088 回滚后网关恢复为「无迁移链 + `[KNOWN]` 例外」，访问日志保持默认关闭；
BE-090 回滚后档位标识回到只在 `apex-system`、校验脚本覆盖面回到 1/8。
两侧并存形态下，回滚不涉及任何已部署库的迁移历史清理。
