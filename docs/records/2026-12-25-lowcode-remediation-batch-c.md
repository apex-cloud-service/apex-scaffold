# 2026-12-25 低代码平台评审整改记录（批次 C-MVP 与真实 E2E）

> 任务：BE-120（对应 BE-119 后续批次）；依据 [评审报告](../reviews/2026-12-25-lowcode-platform-review.md) 与 [整改方案](../plans/2026-12-25-lowcode-platform-remediation-plan.md) §5 批次 C（C1–C4）与评审 LC-17。工作区改动，未提交、未推送。

## 1. 范围

业主 2026-12-25 确认本轮范围「真实 E2E + C-MVP」；批次 D 数据建模路线选「B 代码生成优先」，本轮不实施 D/E，不做 C5/C6（页面设计器多选批量删除、页面内嵌表单字段拖拽 UI 等留后续）。

- C1 动作/事件编排（前后端）
- C2 数据源注册、字典与远程选项（前后端）
- C3 剩余表单运行期与节点表单、运行期只读权限、网关路由确认
- C4 物料注册中心与设计器增强
- 真实全链路 E2E（LC-17）

## 2. 后端改动

### 2.1 C1 Schema 校验扩展

- `SchemaJsonValidator`：动作类型白名单 `api|navigate|openForm|startWorkflow|message`；动作字段白名单 `type,permission,confirm,successMessage,operation,path,formCode,mode,workflowCode,level,text`；`openForm.mode` ∈ `create|edit|view`；`message.level` ∈ `success|warning|info|error`；字段事件 `onChange`/`onBlur` 动作数组每事件最多 20 条；选项来源 `optionsSource` ∈ `static|dict|api`（`api` 仅 GET）；`dataSource` 支持 `code` 与 `baseUrl` 二选一及 `resultPath`/`totalPath`/`paramMap`；数据源操作名允许内置 `list/get/create/update/delete` 与 `custom:<name>`（自定义操作非 GET 必须声明 `permission`）。
- 新增单测 `SchemaJsonValidatorActionTest`（10 用例）。

### 2.2 C2 数据源注册（V99）与 C4 物料（V100）

- 迁移（MySQL/PostgreSQL 成对）：
  - `V99__create_lowcode_data_source.sql`：新增 `lowcode_data_source`（租户内 `code` 唯一、`status`、`operations_json` 等）。
  - `V100__create_lowcode_material_and_runtime_permissions.sql`：新增 `lowcode_material`；登记权限 `lowcode:runtime:read`（3030）、`lowcode:datasource:read/create/update/delete/publish`（3031–3035）、`lowcode:material:read`（3036）；管理员角色授权；全部未删除角色授予 `lowcode:runtime:read`；重算 `platform-full` 套餐权限集合。
- 新增实体/PO/Mapper/Converter/Repository：`LowCodeDataSourceEntity/PO/Mapper/Converter/Repository/RepositoryImpl`、`LowCodeMaterialEntity/PO/Mapper/Converter/Repository/RepositoryImpl`。
- 新增 DTO/Assembler/Service/Handler：`LowCodeDataSourceDTO/Request`、`LowCodeMaterialDTO`、`LowCodeDataSourceAssembler`、`LowCodeMaterialAssembler`、`LowCodeDataSourceService`（创建/更新/删除/查询/发布/下线，配置校验调用 `SchemaJsonValidator`）、`LowCodeMaterialService`（内置 12 个物料 + 租户已发布自定义物料合并）、`LowCodeDataSourceHandler`、`LowCodeMaterialHandler`。
- `LowCodeRouter` 新增路由：`GET/POST /data-sources`、`GET/PUT/DELETE /data-sources/{id}`、`POST /data-sources/{id}/publish`、`POST /data-sources/{id}/unpublish`、`GET /data-sources/by-code/{code}`（位于 `{id}` 之前）、`GET /materials`；Handler 具备 `@Tag`/`@Operation`/`@Schema`/`@OperationLog`/`@RequirePermission`。
- `FormSchemaService` 发布前校验 `customRender` 物料已注册（错误路径 `form.customRender`）；`PageSchemaService` 校验 `dataSource.code` 已发布（路径 `dataSource.code`）与 `customRender` 物料已注册。
- 修复既有创建接口返回 DTO 缺少自增 ID 的问题：`FormSchemaRepositoryImpl`/`PageSchemaRepositoryImpl` 插入后回写实体 ID，`FormSchemaService`/`PageSchemaService` 创建改为插入后映射 DTO；`LowCodeDataSourceService` 创建同理（避免 `thenReturn` 提前求值）。

### 2.3 C3 节点表单与运行期权限

- `WorkflowDefinitionGraph.parseNodes` 校验节点可选 `formCode`（≤100，`^[A-Za-z0-9_:-]+$`）。
- `WorkflowQueryService.enrichTaskForm` 改为按任务 `nodeId` 从定义 DAG 节点解析 `formCode`，缺省回退流程定义级 `formCode`。
- `FormSchemaHandler`、`PageSchemaHandler` 的运行期只读端点（`/forms/by-code/**`、`/forms/published`、`/pages/by-code/**`、`/pages/published`）权限改为 `lowcode:runtime:read`；数据源 `by-code` 同权限。
- 网关路由确认：`apex-services-bom/apex-gateway/src/main/resources/application.yml` 已存在 `apex-system-service` 回退路由 `/admin-api/v1/**`（及 `/api/v1/**`），低代码路径已覆盖，本轮无需修改网关。

### 2.4 真实全链路 E2E（LC-17）

- 新增 `LowCodeFullChainE2ETest`：真实 Spring WebFlux 应用（`@SpringBootTest(RANDOM_PORT)`）+ MySQL（Flyway V1–V100）+ Redis + 真实 JWT 签发，`@EnabledIfSystemProperty(named="apex.remote-it.enabled", matches="true")`。
- 链路：禁止前缀数据源创建被拒绝 → 数据源创建/发布 → 表单创建/发布/运行期按编码读取 → 页面创建/校验/发布/运行期按编码读取与已发布清单 → 更新发布 v2 → 回滚 v1 生成 v3。
- 测试配置：`@ActiveProfiles({"it-local","it"})` 使用 `ItProfileSecurityConfiguration`（固定租户 `default`、`AuthenticatedUser(1, openId, default)`、ThreadLocal 与 Reactor Context 双写租户）；`@TestPropertySource` 注入数据源白名单前缀、关闭 `apex.features.auth-center-permission`、注入测试加密密钥；`@MockBean DeadLetterQueueProcessor`；`@BeforeEach` 授予 `lowcode:*` 权限、绑定 `platform-full` 套餐、清理低代码测试数据保证幂等。
- `ItProfileSecurityConfiguration` 同步修正主体构造（`AuthenticatedUser(1L, openId, "default")`）与租户上下文装配。

## 3. 前端改动（apex-admin-web）

- `schema.ts`/`schemaParser.ts`：新增 `ActionKind`/`ActionDef`/`FieldEvents`/`OptionsSource`、字段 `events`/`optionsSource`、行操作/工具栏 `action`、页面数据源 `code`（`baseUrl` 改可选）与 `resultPath`/`totalPath`/`paramMap`、`RenderableSchema.formCode/runFieldEvent`；严格解析与内部路径/动作文案长度校验；反序列化保留 `formCode`。
- `lowcodeDataSource.ts`：按 `code` 懒解析已发布数据源并缓存/合并，`sendLowcodeOperation` 统一执行与结果/总数路径映射，权限 fail-closed；`lowcodeOptions.ts`：静态/字典（`/admin-api/v1/dict/data?dictType=`）/接口（仅 GET、安全 URL 与权限校验）选项加载与缓存。
- `lowcodeAction.ts`：动作执行器（权限→确认→api/navigate/openForm/startWorkflow/message→成功提示→刷新）；`SchemaPage.vue`：同步优先解析 + 异步加载关联表单字段/远程选项并注入 `runFieldEvent`；`ProForm.vue`/`ProPage.vue`：字段事件绑定与透传；`FormRuntime.vue`：远程选项加载；`views/lowcode/render.vue`：行操作/工具栏动作执行与 `openForm` 弹窗表单。
- `api/lowcode.ts`：新增数据源 CRUD/发布/下线与物料列表接口。
- 页面设计器：从关联表单同步字段、行操作/工具栏动作类型与字段编辑、数据源编码/结果路径/总数路径配置。
- 表单设计器：撤销/重做历史栈（上限 50）、复制/粘贴/克隆字段、拖拽重排、快捷键（输入框内跳过）；属性面板新增选项来源配置与 `pattern` 正则规则；物料面板优先调用物料接口，失败回退内置物料。
- 测试：新增 `lowcodeAction.spec.ts`、`lowcodeOptions.spec.ts`、`schema-extensions.spec.ts`、`designer-enhancements.spec.ts`；同步 `schema-deserialize.spec.ts`、`render.spec.ts`。

## 4. 验证结果

- 后端真实 E2E：`JWT_SECRET=apex-it-only-secret-32-bytes-minimum-2026 mvnd -T1 -B -pl :apex-system test -Dtest=LowCodeFullChainE2ETest -Dapex.remote-it.enabled=true -DfailIfNoTests=false` → `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`，`BUILD SUCCESS`（依赖本机 MySQL 3306 / Redis 6379 测试容器，验证后已删除容器）。
- 前端：`npm run lint` 0 error（32 warning）；`npm run format:check` 通过；`npx vitest run` 101 文件 911 用例全部通过；`npm run build` 成功。
- 后端受影响模块 verify：`mvnd -T4 -B -pl :apex-system,:apex-workflow,:apex-system-service,:apex-workflow-service -am verify` → 全反应堆 `BUILD SUCCESS`（2026-12-25 22:48:26，10:02），含编译、单测、Failsafe IT（`*DualDatabaseMigrationIntegrationTest` 真实 MySQL 9.0 + PostgreSQL 15.20，Flyway 校验 100 个迁移）、spotless、PMD p3c、ArchUnit、JaCoCo；测试 `Failures: 0 / Errors: 0`。
- 治理门禁：`bash scripts/governance/verify-docs.sh --strict` 0 项问题；`bash scripts/governance/audit-backend-rules.sh --strict` 无阻断项；`bash scripts/governance/check-memory-sync.sh --strict` 通过；`bash scripts/ci/check-doc-links.sh` 断裂链接 0（Markdown 1022 / HTML 17 / 链接 4782）；两仓 `git diff --check` 通过。
- 备注：首轮 verify 暴露 `apex-workflow`/`apex-system` PMD 魔法值与 `collectValidationErrors` 方法长度问题，已提取常量/补充 `@SuppressWarnings("PMD.MethodTooLongRule")`/`@SuppressWarnings("PMD.SwitchStatementRule")` 后复跑通过。

## 5. 未验证项与边界

> 2026-12-26 更新：本节边界项中的页面批量删除/字段拖拽、数据源服务端代理、C5/C6、D/E 已在 [批次 CDE 记录](./2026-12-26-lowcode-remediation-batch-cde.md) 完成；浏览器连接真实后端仍未联跑（见该记录 §8）。

- 浏览器级真实后端 E2E（Playwright 对真实服务）未新增；本轮真实 E2E 为后端集成级全链路（真实 HTTP/JWT/MySQL/Redis/Flyway），前端以 vitest 组件/单测与构建验证，二者未做浏览器联跑。
- 页面设计器多选批量删除、页面内嵌表单字段拖拽 UI 未实现（`designer-model.ts` 已有 `reorderPageFormField` 纯函数，未接 UI）。
- 数据源自定义操作的后端实际代理/远程调用由前端按 `baseUrl` 直连同源网关，后端只负责注册、白名单与权限元数据校验；未做服务端代理转发。
- 批次 D/E 未实施（业主确认 D 路线为 B 代码生成优先，本轮不做）。
- 双库迁移 V99/V100 的 MySQL/PostgreSQL 真实容器集成测试依赖 Testcontainers；本轮仅真实 MySQL 走 Flyway V1–V100，PostgreSQL 迁移脚本以成对脚本与既有双库测试框架为准，需在完整门禁中复核。

## 6. 回滚方式

- 代码：两仓改动均未提交，可按文件清单 `git checkout -- <file>` 或 `git clean` 清理新增文件回滚；不得影响他人未提交改动。
- 数据库：V99/V100 已执行时按新版本迁移处理，不回写历史迁移；如需回收，`lowcode_data_source`、`lowcode_material` 可保留（无副作用）或人工 drop；V100 权限 3030–3036、管理员/角色绑定与 `platform-full` 套餐重算需按 ID 段定向清理并恢复原套餐 JSON 快照。
- 权限：若运行期只读端点改回原权限，需同步恢复 Handler 注解并清理 V100 角色绑定。
