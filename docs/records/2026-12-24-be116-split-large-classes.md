# 2026-12-24 后端千行大类拆分记录（BE-116）

> 对应任务：`docs/tasks/project-tasks.md` BE-116；评审依据：[2026-12-23 全量评审报告](../reviews/2026-12-23-full-repo-review.md) P2-B5。
> 性质：纯结构调整，按文件拆分；保持公开签名、Bean 名、路由注解、CLI 输出与 OpenAPI 语义不变。

## 范围

拆分 8 个千行以上生产 Java 类，使每个主文件降到 1000 行以下；抽出职责内聚的包级协作者类，未改动接口契约、数据库迁移、POM 依赖与运行配置。前端巨型 SFC 拆分与浏览器矩阵由 `apex-admin-web` 的 FE-041 处理。

## 拆分清单

| 原文件（模块） | 拆分前 | 拆分后主文件 | 新增协作类 |
| --- | ---: | ---: | --- |
| `interfaces/config/OpenApiDocumentationCustomizer.java`（apex-system） | 1360 | 750 | `OpenApiOperationMetadata`、`OpenApiOauthDocumentation`、`OpenApiSchemaSupport` |
| `interfaces/config/RouterOpenApiConfig.java`（apex-system） | 1617 | 606 | `AdminRouterOpenApiConfig`、`SystemRouterOpenApiConfig`、`RouterOpenApiPlaceholder` |
| `application/service/GeneratorWizardService.java`（apex-system） | 1423 | 990 | `GeneratorArtifactStore`、`GeneratorRenderingSupport`、`GeneratorSupport` |
| `application/service/AuthService.java`（apex-system） | 1070 | 830 | `LoginBruteForceGuard`、`LoginClientInfo` |
| `application/support/sso/SamlProtocolAdapter.java`（apex-system） | 1046 | 737 | `SamlXmlBuilder`、`SamlSignatureSupport` |
| `interfaces/monitor/dashboard/MonitorMetricsCollector.java`（apex-system） | 1040 | 760 | `MonitorMetricNames`、`MonitorHostMetrics`、`MonitorMiddlewareMetrics` |
| `infrastructure/remote/service/RemoteApiClient.java`（apex-infrastructure-remote） | 1188 | 919 | `RemoteApiWebClientFactory`、`RemoteApiMultipartSupport`、`RemoteApiBodySupport` |
| `tools/deployment/TokenV42Recover.java`（apex-tools-deployment） | 1031 | 732 | `TokenV42Constants`、`TokenV42SourceParser` |

> 台账更正：#308 中将 `TokenV42Recover` 拆后行数记为 731，实测为 732 行，以本记录为准。

### 提交清单

| 序号 | 提交 | 内容 |
| --- | --- | --- |
| 1 | `da2d2a5a` | OpenAPI 配置与文档定制拆分（含测试反射扫描适配） |
| 2 | `003738bb` | `GeneratorWizardService` 拆分 |
| 3 | `f1bd0be6` | `AuthService` 拆分 |
| 4 | `4d96a82b` | `SamlProtocolAdapter` 拆分 |
| 5 | `a9a67abb` | `MonitorMetricsCollector` 拆分 |
| 6 | `bf9c0c57` | `RemoteApiClient` 拆分 |
| 7 | `55392c6f` | `TokenV42Recover` 拆分 |

## 验证证据

| 检查 | 结果 |
| --- | --- |
| `mvnd -B -pl :apex-system -am test` | BUILD SUCCESS；`apex-system` 1872 用例 0 失败 0 错误（含 `OpenApiExportTest`、`RouterOpenApiCoverageTest`、`GeneratorWizardServiceTest` 18、`GeneratorTaskServiceTest` 13、`AuthServiceTest` 21、`SsoCredentialSafetyTest` 14、`MonitorDashboardHandlerTest` 3） |
| `mvnd -B -pl :apex-infrastructure-remote,:apex-tools-deployment -am test` | BUILD SUCCESS；remote 84 用例 0 失败（`RemoteApiClientTest` 42），tools 90 用例 0 失败（含 `TokenV42RecoverTest`） |
| `mvnd -B -pl :apex-system,:apex-infrastructure-remote,:apex-tools-deployment spotless:check` | BUILD SUCCESS（spotless:apply 后复核） |
| `mvnd -B -pl :apex-system,:apex-infrastructure-remote,:apex-tools-deployment -am verify -DskipITs` | BUILD SUCCESS（17/17 项目；spotless/PMD/JaCoCo 通过；Failsafe IT 跳过） |
| OpenAPI 产物 | `OpenApiExportTest` 重新导出与 `docs/03-api/openapi/openapi-latest.json` JSON 语义完全相等（`json.load ==` 为 True；仅 `Map.of` 示例键序与 Schema 反射属性序差异，无路径/字段/契约差异） |
| `bash scripts/governance/audit-backend-rules.sh --strict` | 0 阻断 |
| `bash scripts/governance/verify-docs.sh --strict` / `check-doc-refs.sh --strict` | 见提交前复核结果（0 项） |
| `git diff --check` | 通过（0 空白错误） |

### verify 结果

`mvnd -B -pl :apex-system,:apex-infrastructure-remote,:apex-tools-deployment -am verify -DskipITs`：**BUILD SUCCESS**（Reactor 17 个项目全部 SUCCESS；`apex-system` 03:36 min、`apex-tools-deployment` 01:37 min、`apex-infrastructure-remote` 12.2s；单测 0 失败，spotless/PMD/p3c/JaCoCo 覆盖率检查全部通过；Failsafe IT 按 `-DskipITs` 跳过）。

## 影响面

- 仅生产代码内部类结构与协作关系调整；公开构造器、公开方法、包级常量、嵌套 record/接口、Spring Bean 名、`@RouterOperations` 注解、OpenAPI 路径与字段、CLI 输出与退出码均保持不变。
- `OpenApiExportTest` 固定路由文档 Bean 导出顺序以稳定快照路径键序；`RouterOpenApiCoverageTest` 改为扫描 `OpenApiOperationMetadata` 元数据字段，断言未减少。
- 未改动 POM、模块边界、数据库迁移、配置与运行脚本。

## 未验证项

- 默认 Failsafe 集成测试（含 Testcontainers 双库迁移等）未纳入本次 `verify -DskipITs`，仍由完整 `mvnd -T4 -B clean verify` 门禁覆盖。
- 未执行全仓 `clean verify`；本次仅对受影响三个模块及其上游依赖执行单测与质量门禁。

## 回滚方式

按提交逐个 `git revert`（`da2d2a5a`、`003738bb`、`f1bd0be6`、`4d96a82b`、`a9a67abb`、`bf9c0c57`、`55392c6f`）及本记录提交；纯结构拆分互不依赖数据库迁移与外部契约。
