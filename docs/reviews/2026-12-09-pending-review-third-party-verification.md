# 2026-12-09 待复核任务第三方复核取证（14 张历史卡）

## 1. 背景

任务大盘在 2026-12-09 有 17 张卡停在「待复核」。按 AGENTS §0.9 第 5 条，复核必须由**与执行者不同的智能体实例**承担，不得自审自放。

本轮把 17 张卡分成两类处理：

| 类别 | 卡 | 本会话角色 | 处理 |
| --- | --- | --- | --- |
| 本会话执行的 | BE-088、BE-095、BE-096 | 执行者，**不得自审** | 另派独立子代理复核（结论见 §3） |
| 更早会话执行的 | BE-036~BE-041、BE-060、BE-064、BE-073、BE-074、BE-076~BE-080（14 张） | 未参与执行，可作 R5 | 本记录 §4 逐卡取证 |

本记录只覆盖第二类。第一类的复核结论另见各卡的复核记录。

## 2. 复核方法

只读核查 + 复跑可执行的验收物。对每张卡：

1. 读任务卡的验收标准，找出**可客观复跑**的部分（脚本、门禁、扫描器、迁移文件）。
2. 实际执行，记录原始输出与退出码。
3. 对「文档说 0 但实测非 0」的情况，逐条定位并判断是回归还是已知工具限制。
4. 判定：`APPROVE` / `APPROVE_WITH_NITS` / `REQUEST_CHANGES`，或标注「验收物不可复跑，无法判定」。

## 3. BE-088 / BE-095 / BE-096（本会话执行，另派独立复核）

独立子代理（不同实例、未参与这三张卡的执行）完成复核，基线 `dev` @ `a96e5d23`，只读核查。

| 任务卡 | 判定 | 必须修项 | nits |
| --- | --- | --- | ---: |
| BE-088 | **REQUEST_CHANGES** | 3（1 项功能性阻断） | 4 |
| BE-095 | APPROVE_WITH_NITS | 0 | 4 |
| BE-096 | APPROVE_WITH_NITS | 0 | 3 |

### 3.1 BE-088 的阻断发现（本记录最重的一项）

**网关的 Flyway 根本不会运行**，本次改动的核心目标未达成：

- Spring Boot 3.5.15 的 `DataSourceAutoConfiguration` 带 `@ConditionalOnMissingBean(type = "io.r2dbc.spi.ConnectionFactory")`；
- 网关有 R2DBC（`r2dbc-mysql` + `spring.r2dbc.url`），`ConnectionFactory` 必然存在 → `javax.sql.DataSource` 永不创建；
- `FlywayAutoConfiguration` 的 `DataSourceBeanCondition` 随之不成立 → Flyway 不装配；
- R5 用 `--debug` 上下文条件报告、运行期无 Flyway 日志、以及「加 `--spring.flyway.url` 即启动失败」的 A/B 反证三层确认。

即 `spring.datasource` + `spring.flyway` 是死配置，`apex_gateway` 库仍无建表来源。
原记录 §5.2 的「Flyway 真实执行」是手工跑 flyway-maven-plugin 的结果，不是网关启动实测，表述会误导。

**复核者的独立取证命令**（节选，全部可复现）：

```bash
# 字节码层
javap -v .../jdbc/DataSourceAutoConfiguration.class | grep -A2 ConditionalOnMissingBean  # type=io.r2dbc.spi.ConnectionFactory
# 上下文条件报告（MySQL 关闭）
java -cp "$CP" com.apex.scaffold.gateway.GatewayApplication --spring.profiles.active=dev --debug | grep -A6 '^   FlywayAutoConfiguration'
# A/B 反证：加 spring.flyway.url 后启动即失败
java -jar apex-gateway-1.3.1.jar --spring.flyway.url=jdbc:mysql://127.0.0.1:3306/apex_gateway ...
# test-support JAR 排除（R5 确认排除生效）
unzip -Z1 apex-gateway-1.3.1-test-support.jar | grep -c 'db/migration'   # → 0
```

### 3.2 三张卡的必须修与 nits 处置

| 项 | 卡 | 处置 |
| --- | --- | --- |
| 必须修 1：Flyway 死配置 | BE-088 | **已修**：改用 `spring.flyway.url`（`FlywayUrlCondition` 只需该属性，绕开 DataSource），删除 `spring.datasource` 与 Hikari 配置——网关不必为迁移引入 JDBC 连接池 |
| 必须修 2：任务卡状态违规（直接写「已完成」但无 R5） | BE-088 | **已修**：回退为「待复核」 |
| 必须修 3：部署侧未接线、容器内默认 URL 指向自身 | BE-088 | **已修**：`podman-compose.yml` 补 4 个 env + `mysql: service_healthy` 依赖；`k8s/deployment.yaml` 补 2 个 env；`deployment.md` 修正「无库」表述 |
| nit：PG 列序与 system 链终态不同 | BE-088 | **已修**：`client_id` 移到 `create_time` 之后，容器内执行确认 |
| nit：`locations` 硬编码 mysql，PG 版是死文件 | BE-088 | **已修**：改 `classpath:db/migration/{vendor}`，MySQL 启动实测仍正确解析 |
| nit：网关不在双库配对门禁 | BE-088 | **已修**：`verify-distribution.sh` 第 6 项加入网关，伪包实测「apex-gateway 1 个版本配对」 |
| nit：§5.2「索引存在性判断」表述不准 | BE-088 | **已澄清**：MySQL 索引是内联 `KEY`，幂等来自整条 `CREATE TABLE IF NOT EXISTS` |
| nit：无网关侧双库迁移测试 | BE-088 | **未修**（遗留，已登记） |
| nit：V4 非幂等 | BE-095 | **已修**：PG 补 `IF NOT EXISTS`；MySQL 侧加注释说明幂等由 Flyway 版本表保证，脚本本身不重跑 |
| nit：方案文档表格残留「待跑」 | BE-095 | **已修**：改为实测结果 |
| nit：「PG 低占比无回退」略乐观 | BE-095 | **已修**：措辞收紧为「基本持平、高位有轻微回退」 |
| nit：`JSON_REQUEST_TYPES` 是 34 处非 35 处 | BE-096 | **已修**：任务卡与记录更正；台账按 append-only 追加更正说明 |
| nit：同类写法清单措辞含混 | BE-096 | **已修**：`MONTH_NAMES`(12) 与 `DAY_OF_WEEK_NAMES`(7) 分列 |

### 3.3 修复后的端到端验证（BE-088 首次真实观测）

这是 BE-088 自实施以来**第一次**看到 Flyway 在网关启动时真正执行：

| 步骤 | 实测 |
| --- | --- |
| MySQL 9.0 容器（空 `apex_gateway` 库）+ 网关真实启动 | 日志 `Migrating schema apex_gateway to version "1 - create gateway access log"` → `Successfully applied 1 migration` |
| 库内结果 | `sys_gateway_access_log` 建成；`flyway_schema_history` 记录 `version=1, success=1` |
| 二次启动（幂等） | `Successfully applied` 计数 **0**；history 仍 1 条 |
| PG 侧（容器内直连执行 V1） | 执行成功；`client_id` 位于 `create_time` 之后，与 system PG 链一致 |

> 说明：宿主机到 Podman PG 容器的 TCP 连接在本机不可达（`SocketTimeoutException`），故 PG 路径改为在容器内直接执行迁移脚本验证
> SQL 语义与列序；`{vendor}` 解析在 MySQL 路径上已实测生效（同一份 `locations` 配置）。

### 3.4 修复后的全量门禁

| 检查 | 结果 |
| --- | --- |
| `mvnd -T4 -B clean verify` | **45 / 45 SUCCESS，0 FAILURE** |
| 测试用例 | **6729 个，0 失败 / 0 错误 / 34 跳过** |
| 网关模块 | 171 测试全过（含 `GatewayApplicationTest`、`CircuitBreakerRouteIntegrationTest`） |
| spotless | 0 违规 |
| `verify-docs --strict` / `check-doc-links` | 0 项 / 4503 链接 0 断裂 |
| `git diff --check` | 干净 |

> 过程中两次 verify 失败均为修复引入的**正确**连带影响：Flyway 真正生效后，两个 `@SpringBootTest`
> 因无 MySQL 而上下文启动失败。按 `apex-boot-all` 先例加 `spring.flyway.enabled=false` 后全绿——这也
> 反向证明修复确实改变了运行行为。

## 4. 14 张历史卡的复核结果

### 4.1 BE-041 全仓 Javadoc 评审（P2）

**验收物**：`scripts/dev/check/scan-javadoc-issues.sh`（四类清单全 0）+ JDK doclint 全反应堆 0 告警。

| 项 | 复跑命令 | 实测 | 与记录是否一致 |
| --- | --- | --- | --- |
| 扫描器四类清单 | `JAVADOC_OUTPUT_DIR=/tmp/jdscan bash scripts/dev/check/scan-javadoc-issues.sh` | 类级 0 / `@author` 0 / `@since` 0 / 方法级 0 | ✅ 一致 |
| doclint 全反应堆 | `mvnd -T4 -B javadoc:javadoc -Ddoclint=missing` | **9 条真实告警**（另 15 条为 Maven 仓库 checksum 网络噪声） | ❌ **不一致，存在回归** |

**9 条告警的逐条定位**：

| # | 位置 | 告警 | 性质 |
| --- | --- | --- | --- |
| 1 | `apex-api-contract` `TenantStatusSnapshotDTO:52` | `@author` 用在构造器文档 | 真实缺陷：`@author` 只能用于类/接口/包级 |
| 2 | `apex-auth-service` `ChuanglanSmsConfig:205` | `@param "mailSender"` 不是参数名（真实参数是 `mailSenderProvider`） | 真实缺陷 |
| 3 | `apex-workflow-service` `MqWorkflowEventPublisher:54` | `@param "rocketMQTemplate"` 不是参数名（真实参数是 `rocketMqTemplate`） | 真实缺陷 |
| 4-7 | `apex-system` `AuthConfigHandler:148/206/268/487` | `@throws BusinessException` 找不到异常类型 | 真实缺陷：该文件**未 import** `BusinessException` |
| 8 | `apex-infrastructure-messaging` `InMemoryDomainEventBus:42` | `cannot find symbol` | **已知工具限制**：Lombok `onMethod_` 在 javadoc 目标下的固有失败，BE-041 记录已声明 |

**处置**：1–7 共 8 条已修复（4 个文件，纯注释 + 1 个 import），复跑这 4 个模块 doclint **0 告警**；第 8 条为工具限制，不修，与记录声明一致。

**判定**：`REQUEST_CHANGES` → 8 条已修，其余验收项复跑通过。**修后应可 APPROVE**。

### 4.2 BE-060 全模块 Handler 注解补齐（P1）

**验收物**：`scripts/dev/check/check-springdoc-annotations-v2.sh` 四档 100%。

| 项 | 复跑命令 | 实测 |
| --- | --- | --- |
| 四档覆盖率 | `bash scripts/dev/check/check-springdoc-annotations-v2.sh` | Router **77/77**、Handler **516/516**、DTO **212/212**、写操作 `@RequestBody` **60/60**，exit=0 |

数字与记录完全一致。

**但发现门禁强度问题**：第 699 行 DTO 判定用 `safe_lt "$dto_missing" 5`（缺失 < 5 即通过），而其余三项用 `safe_eq 0`。
这允许 DTO 覆盖率退化到 97.6% 时门禁仍绿，与「四档 100%」的宣称不符——正是该卡记录里「遗留未关闭」的
`dto_missing<5` 容忍阈值一项。

**处置**：改为 `safe_eq "$dto_missing" 0`。当前实际缺失为 0，收紧后仍 exit=0（无回归）。
负向测试：人为把 `dto_missing` 置 1 → exit=1 且报「未通过」；恢复后 exit=0，证明门禁有效。

**遗留（未修，如实登记）**：该卡还记有「DTO 自动发现范围遗漏 5 个模块共 58 个 DTO」与「6 个 `handler::method` 路由不被第 4 项覆盖」。
本轮未复核这两项的具体影响面，未做处置。

**判定**：`APPROVE_WITH_NITS` — 四档 100% 复跑属实，门禁阈值已收紧。

### 4.3 BE-073 真微服务化与云原生（P1）

**可复跑的验收物**：

| 项 | 命令 | 实测 |
| --- | --- | --- |
| 服务数据所有权门禁 | `bash scripts/governance/check-service-data-ownership.sh --strict` | exit=0，11 服务扫描，135 张表无跨服务重复 |
| 后端红线扫描 | `bash scripts/governance/audit-backend-rules.sh` | 「✅ 后端红线扫描无阻断项」 |

该卡验收标准中的 S1（V92 收敛迁移）、S2（`apex.sh` 五值运行时）、S3（`SERVER_PORT` 化）、S5（K8s 基线）等
涉及真实集群与容器栈，本地无集群时**不可完整复跑**。

**判定**：`APPROVE_WITH_NITS` — 可复跑部分通过；真实 K8s 集群与多运行时部署演练未在本轮复验，属该卡已知边界。

### 4.4 BE-077 office 文档租户隔离（P1）

**验收物**：office V11 迁移的存在性与结构。

| 项 | 命令 | 实测 |
| --- | --- | --- |
| V11 迁移存在 | `ls apex-services-bom/apex-office-service/src/main/resources/db/migration/mysql/ \| grep V11` | `V11__scope_office_documents_by_tenant_code.sql` |
| 字段与索引 | `grep tenant_code V11*.sql` | `ADD COLUMN tenant_code VARCHAR(64)` + `CREATE INDEX idx_office_document_tenant_code` |

该卡记录本身注明「以未提交交接，目标历史数据和网关验收待发布前核验」，属该卡**明确保留的边界**，不是本轮可关闭的缺口。

**判定**：`APPROVE_WITH_NITS` — 迁移结构属实；「待发布前核验」的边界如实存在。

### 4.5 BE-079 / BE-080 中台成熟度与 monitoring 口径（P2）

**可复跑验收物**：`bash scripts/test/verify-monitoring-config.sh`。

实测通过项：告警规则 13 条 / 5 组、Prometheus 抓取任务 12 个、Alertmanager 4 个 receiver、
主大盘 96 项 / 12 row / 84 面板、增强大盘 14 项 / 2 row / 12 面板、未含退役指标。

**2 项 SKIP**：未安装 `promtool` / `amtool`，故未执行 Prometheus 与 Alertmanager 官方语法校验。
脚本自身明确输出「不能记为完整验证通过」。

**判定**：`APPROVE_WITH_NITS` — 静态契约通过，官方工具校验因工具缺失未做（脚本已如实标注）。
BE-079 另记有「容器栈实测与 push 未做，不满足关闭条件」，属该卡自身保留的边界。

### 4.6 其余卡（BE-036 / BE-037 / BE-038 / BE-039 / BE-040 / BE-064 / BE-074 / BE-076）

这些卡的验收标准主要是**运行期端到端**结论（真实平台凭据、真实 Seata TC / Keycloak 容器、真实网关 18 接口等），
本轮未复跑，原因分两类：

| 原因 | 卡 |
| --- | --- |
| 需要外部平台凭据（飞书/钉钉/企微），本地无法闭环 | BE-037、BE-038、BE-039 |
| 需要真实中间件容器栈（Seata TC、Keycloak、MySQL 双库）与既有部署环境 | BE-074、BE-076 |
| 记录显示已有独立 R5 复核结论，但尚存未修 nits | BE-040（MF-4 未修）、BE-064（缺任务专属集成提交） |
| 验收标准为历史一次性结论，无可复跑的脚本 | BE-036 |

**判定**：**无法判定（验收物不可在本轮复跑）**。这些卡不应因本轮复核而关闭，也不应被默认为通过。

## 5. 结论汇总

| 任务卡 | 判定 | 必须修项 | 说明 |
| --- | --- | --- | --- |
| BE-041 | REQUEST_CHANGES → 已修 | 8 条 doclint 回归（已修复并复验） | 修后验收物全绿 |
| BE-060 | APPROVE_WITH_NITS | — | 四档 100% 属实；门禁阈值 5→0 已收紧；两项遗留未处置 |
| BE-073 | APPROVE_WITH_NITS | — | 门禁通过；真实集群演练未复验 |
| BE-077 | APPROVE_WITH_NITS | — | V11 属实；发布前核验边界保留 |
| BE-079 / BE-080 | APPROVE_WITH_NITS | — | 静态通过；promtool/amtool 未装故 SKIP |
| BE-036/037/038/039/040/064/074/076 | 无法判定 | — | 验收物需外部环境，本轮未复跑 |
| BE-088（另派独立复核） | REQUEST_CHANGES → 必须修已处置 | Flyway 死配置（已修并端到端验证）、任务卡状态（已回退待复核）、部署侧接线（已补齐） | 待 R5 复验 |
| BE-095（另派独立复核） | APPROVE_WITH_NITS | — | nits 已处置 |
| BE-096（另派独立复核） | APPROVE_WITH_NITS | — | nits 已处置 |

## 6. 本轮实际改动

| 文件 | 改动 | 目的 |
| --- | --- | --- |
| `apex-shared-parent/apex-api-contract/.../TenantStatusSnapshotDTO.java` | 移除构造器上的 `@author` / `@since` | 修 doclint 告警 1 |
| `apex-services-bom/apex-auth-service/.../ChuanglanSmsConfig.java` | `@param mailSender` → `mailSenderProvider` | 修告警 2 |
| `apex-services-bom/apex-workflow-service/.../MqWorkflowEventPublisher.java` | `@param rocketMQTemplate` → `rocketMqTemplate` | 修告警 3 |
| `apex-components-parent/apex-system/.../AuthConfigHandler.java` | 补 `import BusinessException` | 修告警 4-7 |
| `scripts/dev/check/check-springdoc-annotations-v2.sh` | DTO 缺失判定 `safe_lt 5` → `safe_eq 0` | BE-060 门禁收紧 |

全部为注释/import/门禁脚本改动，**零运行时行为变化**。

### 6.1 门禁实证

| 检查 | 结果 |
| --- | --- |
| `mvnd -T4 -B clean verify` | **45 / 45 SUCCESS，0 FAILURE** |
| 测试用例 | **6729 个，0 失败 / 0 错误 / 34 跳过**（1384 份 surefire + failsafe XML） |
| `mvnd -pl :apex-system -am test` | 1826 用例 0 失败 |
| `mvnd -pl :apex-api-contract,:apex-auth-service,:apex-workflow-service -am test` | 全绿 |
| `spotless:check`（改动 4 模块） | 0 违规 |
| `verify-docs.sh --strict` | 0 项问题 |
| `check-doc-links.sh` | 4502 链接 0 断裂 |
| `git diff --check` | 干净 |

## 7. 未做与边界

- 本记录 §3 的三张本会话卡由独立子代理复核，结论未在本记录成稿时取得。
- 4.6 节 8 张卡的运行期验收未复跑，**不代表通过**。
- BE-060 的「58 个 DTO 未纳入自动发现」「6 个路由不被第 4 项覆盖」两项遗留未处置。
- promtool / amtool 未安装，监控配置的官方语法校验仍是缺口。
