# 2026-12-09 剩余 9 张待复核卡：静态产物核对结论

> 表中「未复验」「保持待复核」指 12-09 的范围；后续真实运行、独立结论及 MF-4 勘误见 [12-11 验收复核](../records/2026-12-11-be098-acceptance-review.md)。

## 1. 背景

前一轮第三方复核把 17 张待复核卡处置为：6 张关闭、3 张（本会话执行的 BE-088/095/096）经独立子代理三轮复核关闭，
剩 9 张因「验收物需要真实平台凭据 / 中间件容器栈 / K8s 集群」判为「无法判定」。

本轮对这 9 张做**静态产物核对**：确认卡上声称的代码/配置/迁移是否真实存在于当前 HEAD，
以及现有测试是否全绿。目的是把「完全未知」缩小为「已知产物存在，仅运行期未复验」。

> **重要边界**：本文的核对**不能**替代原卡的运行期验收。原卡多数要求「真实平台凭据下创建日历」
> 「真实 Seata TC 写 distributed_lock」「真实网关 18 接口 18/18」这类需要外部环境的结论，
> 本轮**未执行**这些验证。因此**不据此关闭任何一张卡**。

## 2. 逐卡核对结果

| 卡 | 卡上声称的关键产物 | 静态核对 | 运行期验收 |
| --- | --- | --- | --- |
| BE-036 | 联调修复（MapStruct 丢字段、租户传播、菜单范围） | 相关模块测试全绿（office 210 / office-service 408 用例 0 失败） | **未复验**：原卡要求「重建环境后经网关 18 条真实接口 18/18」 |
| BE-037 | `FeishuCalendarClient` / `DingtalkCalendarClient` / `WecomCalendarClient` 三实现 | **三文件均存在**（`apex-components-parent/apex-office/.../infrastructure/client/`） | **未复验**：原卡「真实创建需平台凭据」 |
| BE-038 | 端口补父资源标识 + `office_organization_mapping` 换算 | 换算逻辑存在于 `OfficeCalendarService` / `OfficeOrganizationSyncService` | **未复验**：真实链路需平台凭据（结论止于「appId 未配置」） |
| BE-039 | `apex.office.platforms[*].base-url` 覆盖 | 基址优先读取逻辑存在于 `AbstractOfficeApiSupport`（注释明示 `base-url` 优先） | **未复验**：原卡「本地模拟平台端到端 6/6」需起模拟平台 |
| BE-040 | office/auth 各装配 `AuditFieldFillHandler`，覆盖两套时间命名 | **两模块文件均存在**；auth 侧注释明确写覆盖 `createdAt`/`updatedAt` | 部分可验：office/auth 测试全绿；**「真实环境验证日历创建时间由填充器写入」未复验** |
| BE-064 | PMD Java 21 字节码兼容 + 握手超时用例锁 JDBC 配置 | `ExampleDataSourceTimeoutTest`（**2026-12-10 更正**：此前误写为 `MigrationJdbcTimeoutTest`，后者 mtime 2026-10-22 早于 BE-064 基线，非本任务改动）存在且随全量 verify 通过 | **已复验**（2026-12-10）：测试 1/1 + spotless + pmd 全过，无 `Unsupported class file major version 65`；见[复跑取证](../records/2026-12-10-be064-be074-be076-rerun-evidence.md) |
| BE-074 | 启动阻断 10 项修复（dynamic datasource 结构、R2dbc 排除、MailService `ObjectProvider` 等） | **逐项确认存在**：`application.yml` 的 `spring.datasource.dynamic.datasource.*` 结构、`application-basic.yml` 与主 yml 均排除 `R2dbcAutoConfiguration`、`MailService` 构造器为 `ObjectProvider<JavaMailSender>` | **未复验**：原卡多为「basic 档真实启动」结论 |
| BE-076 | Seata TC（`config/seata/` 派生镜像 + 建表 SQL）、Keycloak 26、metrics-server | **三者产物均存在**：`config/seata/{Dockerfile,mysql-schema.sql,server.yml}`、compose `keycloak` profile、`k8s/metrics-server.yaml` | **未复验**：原卡「三组件全部实证可用」需起真实容器栈 |
| BE-078 | auth V66 + system V92 迁移、时间 JSON 兼容 | **两迁移文件均存在**：`V66__normalize_auth_datetime_columns.sql`、`V92__drop_orphan_domain_tables.sql`；双库迁移测试在全量 verify 中通过 | **未复验**：原卡要求「真实网关联调」+ 前端 OAuth2 页签下线提示（前端不在本仓） |

### 2.1 BE-040 的 MF-4：双库迁移测试不经过目标填充器（2026-12-11 勘误）

12-09 将这两套测试视为 MF-4 的替代证据，复查调用路径后撤回该结论。`AuthMfaMigrationIntegrationTest` 的 4 项走 Flyway、JDBC 与 **R2DBC 的 `mfa_config`**，用例还显式提供 `createdAt`；`MfaHandlerIntegrationTest` 的 30 项是 HTTP 层测试。两者都不能证明 MyBatis-Plus 在插入、更新 `auth_mfa_config` 和 `auth_totp` 时调用了 auth 的 `AuditFieldFillHandler`。MF-4 的本地证据须用真实 Mapper 写这两张表并查回审计列；真实认证器登录是另一种验收，不是这项测试的前提。见 [BE-040 规格与后续复核](../specs/2026-11-17-meta-field-fill.md)。

## 3. 测试基线（本轮实跑）

| 模块 | 用例数 | 结果 |
| --- | ---: | --- |
| `apex-office` | 210 | 0 失败 / 0 错误 |
| `apex-office-service` | 408 | 0 失败 / 0 错误 |
| `apex-system`（BE-036/064/074/078 相关） | 1826 | 0 失败 / 0 错误 |
| 全反应堆 | 6732 | 0 失败 / 0 错误 / 34 跳过 |

各卡原记录的用例数（195/198/199/204/406 等）均小于当前值，说明**用例只增不减**，无删测试掩盖问题的迹象。

## 4. 结论

| 卡 | 本轮判定 |
| --- | --- |
| BE-036 / BE-037 / BE-038 / BE-039 / BE-064 / BE-074 / BE-076 / BE-078 | **产物存在且测试全绿，但运行期验收未复验 → 保持「待复核」** |
| BE-040 | 当日仅验证了响应式仓储；这不是 MF-4 要求的 MyBatis 写入路径，见 §2.1 勘误 |

**为什么不关闭**：这些卡的验收标准写的是运行期结论（真实凭据 / 真实中间件 / 真实集群），
静态产物存在不等于那些结论成立。按 §0.9-8，把它们标成「已完成」会是虚关——宁可如实标注。

**可执行的下一步**（需要环境或业主决策，非本轮能完成）：

1. **BE-074 / BE-076**：起 podman-compose 全栈（`config/seata` 镜像 + keycloak profile）复跑原卡的启动验证。
2. **BE-036 / BE-037 / BE-038 / BE-039**：需要飞书/钉钉/企微任一平台的真实凭据，或重新拉起本地模拟平台。
3. **BE-078**：前端 OAuth2 页签下线提示属另一仓（admin-web），需前端侧确认。
4. **BE-040**：MF-4 的验收对象是 auth 的两个 MyBatis Mapper，不能以双库 R2DBC 用例代替；更正及本地复核见 §2.1。
5. **BE-064**：缺「任务专属集成提交 + 整包最终 R5」，属流程补齐而非技术验证。

## 5. 相关

- 任务盘：[project-tasks.md](../tasks/project-tasks.md)
- 前一轮复核：[2026-12-09-pending-review-third-party-verification.md](./2026-12-09-pending-review-third-party-verification.md)