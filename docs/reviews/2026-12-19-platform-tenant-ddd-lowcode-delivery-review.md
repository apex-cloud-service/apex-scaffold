# 2026-12-19 多租户、DDD、低代码与交付规范评估及整改评审

> **评审日期**：2026-12-19
> **评审对象**：后端 `apex-scaffold`（`dev`，基线 `fbcb3635` + 本次整改工作区）与前端 `apex-admin-web`（`dev`，基线 `5df527e` + 本次整改工作区）
> **评审执行**：Trae 当前会话（R0/执行）；独立 R5 复核待执行完成后指派
> **整改计划**：[2026-12-19-platform-tenant-ddd-lowcode-delivery-remediation-plan.md](../plans/2026-12-19-platform-tenant-ddd-lowcode-delivery-remediation-plan.md)

## 1. 评估结论

| 维度 | 评审前判定 | 主要问题 | 本轮处理 | 处理后判定 |
| --- | --- | --- | --- | --- |
| 多租户中台架构 | 基本实现，存在收口缺口 | `MybatisPlusConfig` 缺省 `false` 且字段注入；低代码分页先查后过滤导致 total 不准；office 显式租户例外缺文档口径 | 缺省改 `true` + 构造器注入；低代码分页租户条件下推 SQL；配置注释/运维文档登记 office 例外；红线脚本新增字段级 `@Value` 检查 | 通过（见 §3.1） |
| DDD 设计与开发 | 战略/分层基本达标，护栏不足 | `LayeringArchTest` 仅覆盖 system；`@Value` 全限定写法绕过 `NoAutowiredArchTest`；`SystemMessageHandler` 直接编排仓储；auth 两处字段 `@Value` | 新增七业务库 DDD 分层守卫；强化全限定 `@Value` 识别；站内信用例下沉应用服务；auth 改构造器注入 | 通过（见 §3.2） |
| 前端低代码平台 | 未达平台门槛 | 设计器仅 JSON 文本框；运行期 `api={}` 只读预览；无 `dataSource` 契约；低代码路由未做权限判定 | 表单/页面设计器改为物料面板 + 列表排序/删除 + 属性面板 + 数据源编辑 + 实时预览（保留高级 JSON）；运行期实现同源白名单 `dataSource` 适配器；低代码路由权限守卫与 403；单测/E2E 补齐 | 通过（见 §3.3） |
| 交付文档/脚本/配置/测试/报告 | 骨架完整，时效性不足 | 交付文档停留在 2026-12-05 / FE-038 之前；缺当前全量验证报告；前后端计数与迁移版本过期 | 刷新前后端交付文档、测试报告与索引；新增本轮评审/变更记录；任务盘与记忆台账同步 | 通过（见 §3.4） |

## 2. 关键证据

### 2.1 多租户

- `TenantContext`、`DefaultTenantLineHandler`（缺租户 fail-closed）、`MybatisPlusConfig` 租房拦截器注册；
- `MybatisPlusConfig` 改为 `MybatisPlusConfig(DatabaseProperties, @Value("${apex.tenant.enabled:true}") boolean)`；
- `FormSchemaRepositoryImpl/PageSchemaRepositoryImpl.search` 显式 `eq(tenantId)`，服务层移除查后过滤与 total 回算；
- 配置说明：`apex-components-parent/apex-system/src/main/resources/application-enterprise.yml`、`apex-services-bom/apex-office-service/src/main/resources/application.yml`、`docs/05-operations/configuration.md`（见 3.1 实施记录）；
- 测试：`MybatisPlusConfigTest`、`FormSchemaServiceTest`、`PageSchemaServiceTest`、`TenantIsolationArchTest`、`ReactorMdcTenantIsolationTest`、`TenantLineE2eTest`。

### 2.2 DDD 与编码红线

- `BusinessDddLayeringArchTest` 扫描 system/auth/workflow/file/office/integration/knowledge 七个业务库；
- `NoAutowiredArchTest` 增加全限定 `@org.springframework.beans.factory.annotation.Value` 字段注入识别；
- `audit-backend-rules.sh` 新增“字段级 @Value”检查项（`scripts/governance/audit-backend-rules.sh`）；
- `SystemMessageHandler` 仅保留协议适配，新增 `SystemMessageApplicationService` 编排站内信用例；
- `AuthenticationApplicationService`、`SessionService` 改显式构造器注入并同步测试。

### 2.3 低代码

- 后端：`SchemaJsonValidator` 新增 `dataSource` 白名单（`/api/`、`/admin-api/` 同源路径、CRUD 方法约束、拒绝外部 URL/路径穿越/内部接口/脚本协议）；`SchemaJsonValidatorTest` 增加正反用例；
- 前端：`schema.ts` 解析 `dataSource`；`lowcodeDataSource.ts` 转换为 `PageApi`；`SchemaPage.vue` 非预览按数据源加载，`render.vue` 移除固定预览；`designer-model.ts` 与表单/页面设计器可视化编辑；`permissionGuard.ts` + `router/index.ts` + `error/Forbidden.vue` 低代码路由权限与 403；
- 测试：`lowcodeDataSource.spec.ts`、`designer-model.spec.ts`、`schema-deserialize.spec.ts`、`SchemaPage.spec.ts`、`render.spec.ts`、`designers.spec.ts`、`permissionGuard.spec.ts`、`dynamic.spec.ts`、`e2e/lowcode.spec.ts`。

### 2.4 交付治理

- 见 [2026-12-19-full-verify-report.md](../06-testing/2026-12-19-full-verify-report.md) 与前端 `docs/records/2026-12-19-lowcode-visual-designer-delivery.md`；
- 治理脚本：后端 `verify-docs.sh --strict`、`check-doc-layout.sh --strict`、`check-doc-refs.sh --strict`、`audit-backend-rules.sh --strict`、`check-memory-sync.sh --strict --worktree` 均退出 0；前端 `check-arch-baseline.sh --strict`、`check:registry`、`check:comments` 与 `scripts/governance/*` 全部退出 0（实跑记录见各交付记录）。
- 后端全量：`mvnd -T1 -B clean verify` 45/45 BUILD SUCCESS（22:00:31，25:19），Surefire 6563 + Failsafe 426 = 6989 用例，0 失败/0 错误/34 跳过（见全量报告；19:23–21:27 的 `-T2/-T4` 复跑出现 daemon 崩溃与 3 条计时 flake——aggregation IT、tools-build 路径守卫、workflow 租户扫描，均单模块复跑通过，见全量报告 §4）。前端：单测 89 文件/794 用例、E2E 10 spec/33 用例、`npm run build` 通过（见前端交付记录）。

## 3. 实施记录

### 3.1 多租户与配置口径

- `MybatisPlusConfig` 缺省改为 `true`，basic 档与 `apex-auth-service` 全 profile 显式 `false`（认证仓储显式租户条件；独立 R5 发现 dev/prod 下 MFA/密码找回风险后补齐）；配置注释说明 office 不注册共享拦截器、由仓储显式 `tenant_id/tenant_code` 条件隔离（BE-104 口径）；
- 新增 `.trae/documents` 计划并登记 `BE-115` 任务与执行租约；独立 R5 指出 `apex-auth-service` 与 `apex-example` 的租户开关配置不在租约写入范围后，已在任务盘补登（仅配置、不改认证语义）；
- 未改动 `docs/reference/ai-knowledge/02-*.md` 的既有未提交改动，其租户默认值差异以配置文档/代码注释与本评审为准，待该文件维护任务同步。

### 3.2 DDD 与红线

- `NoAutowiredArchTest`（强化全限定 `@Value` 识别后）发现 auth 的 `AuthenticationApplicationService`、`SessionService` 字段级 `@Value` 违规，已改构造器注入并更新测试；`BusinessDddLayeringArchTest` 首版仅按顶层 `domain/` 等前缀分类，独立 R5 首轮指出 integration 的 `connector/domain`、`device/infrastructure` 子域不会被任何规则命中，已改为按路径段识别层归属，并新增“integration 必须命中三层”的断言；连接器 Domain 直用 `WebClient` 属既有架构，登记为精确例外（其余层仍禁止服务端 Web 栈与 HTTP 客户端）；
- `SystemMessageHandlerTest` 通过组装 `SystemMessageApplicationService` 保持行为断言；
- `LayeringArchTest`、`KnowledgeLayeringArchTest`、`ContextBoundaryArchTest`（新增 knowledge 上下文）继续保留。

### 3.3 低代码能力

- 后端仅扩展 `schema_json` 内白名单，无新增表/Flyway；前端低代码路由权限仅对 `meta.lowcodePage=true` 发布页强制，存量菜单路由维持原有可见性控制，避免历史权限码误拦；
- 业务接口仍由后端 `@RequirePermission` 与租户隔离兜底，`dataSource` 仅允许同源相对路径；
- 前端 E2E 低代码 9 条用例（含可视化设计器、运行期按 dataSource 新增/编辑/删除、真实 mock 数据加载、403 权限拦截）实跑记录见前端交付记录。

### 3.4 交付文档与报告

- 后端交付文档九篇同步至 2026-12-19 基线/迁移版本/测试报告；
- 新增全量验证报告 `docs/06-testing/2026-12-19-full-verify-report.md`；
- 独立 R5 首轮指出交付文档“只改日期未实质增补”后：`requirements-traceability.md` 新增 §8.1（TENANT-003 多租户默认隔离、ARCH-001 七库 DDD 守卫、ARCH-002 注入红线、LC-001 低代码元数据与 dataSource 白名单），`acceptance-plan.md` 新增 A-08/A-09/A-10 与 E-08，`quality-plan.md` §4 增补 `BusinessDddLayeringArchTest`、`NoAutowiredArchTest`、`ContextBoundaryArchTest` 三行覆盖；
- 前端交付文档八件套同步新页面/测试计数（89 文件/794 用例、E2E 10 spec/33 用例、API 41/契约 32、views 73）/低代码能力与未验证项。

## 4. 未验证项与保留风险

- 真实全栈联调（低代码经网关 → 后端 17 端点 + 真实权限种子/租户数据）仍属环境依赖项，未在本轮本地门禁中执行；
- 真实 MySQL 9 + PostgreSQL 15 Testcontainers 并发环境问题沿用既有门禁说明；
- 浏览器矩阵（Safari/Firefox）未纳入本轮 E2E；
- 真实外部消费者、独立发布与 SLO 运营闭环沿用 BE-079 登记，不因本轮技术中台能力判定而宣称商业运营成熟；
- 前端 `package.json` 版本维持 `1.3.0`，未擅自 bump/tag；交付基线以工作区提交后哈希为准。

## 5. 独立复核

### 5.1 首轮独立 R5（REQUEST_CHANGES）

新的独立上下文子代理只读复核，结论 `REQUEST_CHANGES`，2 项必须修：

1. `BusinessDddLayeringArchTest` 以顶层 `domain/` 前缀判定层归属，integration 的 `connector/domain`、`device/infrastructure` 等子域不会被任何规则命中（七库守卫名不副实），且 `connector/domain` 下 4 个 Connector 直用 `WebClient`。
2. 后端交付文档（`acceptance-plan`、`requirements-traceability`、`quality-plan`）只改日期/基线未实质增补，追踪矩阵头部却称“已补充条目”属不实。

### 5.2 整改

- 守卫改为按路径段识别层归属，新增“integration 必须命中 domain/application/infrastructure 三层”断言；连接器 Domain 的 `WebClient` 以 `connector/domain/connector/` 为精确例外登记（其余层与其余六库仍禁止）；定向复验 1/1 通过。
- 追踪矩阵新增 §8.1（TENANT-003/ARCH-001/ARCH-002/LC-001），验收方案新增 A-08/A-09/A-10 与 E-08，质量计划 §4 增补三行守卫覆盖；矩阵头部表述改为与实际一致；分模块测试类表按实测重算（合计 798）。
- 采纳建议修：`MybatisPlusConfigTest` 断言 `@Value` 缺省值；`SchemaJsonValidatorTest` 增补 `javascript:`/`//`/`internal` 反例；任务盘写入范围补登 auth-service、office-service、example 的租户开关配置。

### 5.3 复验（新的独立实例，APPROVE_WITH_NITS）

第二个独立上下文子代理只读复验：两项必须修全部 **PASS**，必须修 0 项，结论 `APPROVE_WITH_NITS`；3 条建议修（分模块测试类表合计不一致、office-service 注释未登记租约、例外前缀偏宽）已全部处置（表按实测重算 798、租约补登、前缀收窄至 `connector/domain/connector/`）。

> 复核边界：R5 未运行构建/测试，A-01..A-10 的“通过”依赖本评审 §2.4 与全量报告的实际执行记录。
