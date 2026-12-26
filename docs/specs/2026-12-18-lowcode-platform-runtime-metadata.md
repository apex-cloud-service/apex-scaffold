# 低代码平台运行期元数据（表单/页面 Schema）与工作流表单绑定

- 关联任务：BE-114（P1）
- 日期：2026-12-18
- 范围：后端 `apex-components-parent/apex-system`（低代码域）、`apex-components-parent/apex-workflow` 与 `apex-services-bom/apex-workflow-service`（表单编码绑定）

## 1. 背景

中台后台已完成动态菜单路由、权限码、构建期 TS schema 渲染器与离线代码生成器（`apex-generator`），但缺少**运行期**表单/页面元数据能力：前端无法在运行期消费后端下发的 JSON schema 渲染表单与列表页，工作流定义也无法声明其绑定表单。本轮补齐低代码平台的后端运行期元数据闭环，作为前端可视化设计器与运行期渲染器的服务端能力。

## 2. 目标

1. 在 `apex-system` 业务库内以 DDD 四层新增低代码元数据域（不新建 Maven 模块、不改根 POM）：表单 Schema 与页面 Schema 的增删改查、发布/下线、按编码查询、已发布页面清单。
2. Schema JSON 保存前通过白名单结构校验（`SchemaJsonValidator`），拒绝非可序列化结构、非法 `visibleWhen`/控件类型/规则形状等，返回明确字段路径。
3. 提供 10 个细粒度权限码与 5 个管理菜单（目录 + 4 个页面），由 Flyway 迁移注册并按角色绑定管理员。
4. 工作流定义新增可空 `formCode` 字段（弱校验：仅存字符串并限制长度，不跨库强校验存在性），配套双库迁移。
5. 补齐单元测试、Handler 测试、迁移回归调整与全量 verify 门禁证据。

## 3. 影响面（模块 + 接口 + 数据）

### 3.1 模块

| 模块 | 变更 |
| --- | --- |
| `apex-components-parent/apex-system` | 新增 `domain/model/lowcode`、`domain/model/exception/SchemaValidationException`、`domain/repository/{FormSchemaRepository,PageSchemaRepository}`、`infrastructure/persistence/{po,mapper,converter,repository}`（低代码相关类）、`application/{dto,assembler,service}/lowcode`、`interfaces/handler/{FormSchemaHandler,PageSchemaHandler}`、`interfaces/router/LowCodeRouter`；迁移 V93/V94（MySQL + PostgreSQL 成对） |
| `apex-components-parent/apex-workflow` | `WorkflowDefinition` 及 PO/DTO/Query/Handler 增加 `formCode`；`WorkflowService` 增加 `normalizeFormCode` 与长度上限 100 校验 |
| `apex-services-bom/apex-workflow-service` | 迁移 `V7__add_workflow_definition_form_code.sql`（MySQL + PostgreSQL 成对） |

不新增 Maven 模块，不改根 POM、父 POM、网关路由与运行拓扑。

### 3.2 接口（前缀 `/admin-api/v1/lowcode`，RouterFunction + Handler）

| 方法与路径 | 权限码 | 说明 |
| --- | --- | --- |
| `GET /forms` | `lowcode:form:read` | 分页（page/size/keyword/status） |
| `POST /forms` | `lowcode:form:create` | 新建表单 |
| `GET /forms/{id}` | `lowcode:form:read` | 详情 |
| `GET /forms/by-code/{code}` | `lowcode:form:read` | 运行期按编码读取已发布表单 |
| `PUT /forms/{id}` | `lowcode:form:update` | 更新（乐观锁 version） |
| `DELETE /forms/{id}` | `lowcode:form:delete` | 删除（逻辑删除；已发布须先下线） |
| `POST /forms/{id}/publish` | `lowcode:form:publish` | 发布 |
| `POST /forms/{id}/unpublish` | `lowcode:form:publish` | 下线 |
| `GET /pages` | `lowcode:page:read` | 分页（page/size/keyword/status） |
| `POST /pages` | `lowcode:page:create` | 新建页面 |
| `GET /pages/published` | `lowcode:page:read` | 已发布页面清单（code/name/routePath/icon/perms） |
| `GET /pages/by-code/{code}` | `lowcode:page:read` | 运行期按编码读取已发布页面 |
| `GET /pages/{id}` | `lowcode:page:read` | 详情 |
| `PUT /pages/{id}` | `lowcode:page:update` | 更新（乐观锁 version） |
| `DELETE /pages/{id}` | `lowcode:page:delete` | 删除（逻辑删除；已发布须先下线） |
| `POST /pages/{id}/publish` | `lowcode:page:publish` | 发布 |
| `POST /pages/{id}/unpublish` | `lowcode:page:publish` | 下线 |

- 业务响应沿用 `Result<T>`，分页用 `PageResponse`。
- Handler 带 `@Tag`/`@Operation`，DTO 字段带 `@Schema`；Router 以 `@RouterOperations` 全覆盖，纳入既有 OpenAPI 覆盖测试。
- 运行期只读端点（`/by-code/**`、`/pages/published`）仅返回已发布数据（草稿返回不存在）。

### 3.3 数据

| 库/域 | 迁移 | 内容 |
| --- | --- | --- |
| system（`apex_system`） | `V93__create_lowcode_form_and_page_schema.sql` | 新建 `lowcode_form_schema`、`lowcode_page_schema`：`tenant_id`、`code`、`name`、`version`（乐观锁）、`deleted`（逻辑删除）、唯一索引 `(tenant_id, code, deleted)`；MySQL `DATETIME`、PostgreSQL `TIMESTAMP` |
| system（`apex_system`） | `V94__register_lowcode_menus_and_permissions.sql` | `sys_permission` 新增 10 个 `lowcode:*` 权限码；`sys_menu` 新增目录 7225「低代码平台」及 7226–7229 四个菜单（组件 `lowcode/form/index`、`lowcode/page/index`、`lowcode/form-designer/index`、`lowcode/page-designer/index`）；管理员角色绑定；同步 `platform-full` 套餐权限清单 |
| workflow | `V7__add_workflow_definition_form_code.sql` | `wf_definition` 新增可空 `form_code` 列 |

- 历史迁移文件不改写；V93/V94 与 workflow V7 均为追加版本，MySQL/PostgreSQL 语义一致。
- 多租户行级隔离沿用既有拦截器，唯一约束按 `(tenant_id, code, deleted)` 设计。

## 4. 兼容性

- 既有接口、模块坐标、parent 继承、运行模块清单与网关路由零变更。
- 新增迁移向后兼容：仅新增表、菜单、权限与可空列，不修改既有表结构与既有数据语义；已执行过的历史迁移字节不变（无 checksum 漂移）。
- 工作流 `formCode` 为可选字段（可空），不传时保持既有创建/更新/详情行为不变；请求 DTO 新增字段不影响既有调用方。
- 既有 V92 收敛集成测试通过 `.target("92")` 固定其验证范围，后续迁移由空库全链与双库迁移用例覆盖。
- 前端消费方以只读方式按 `code` 获取已发布 schema，未发布变更不会影响线上页面。

## 5. 回滚方案

- 代码：以 `git revert <commit>` 回退本轮功能提交与文档提交；不执行 `reset --hard` 或强制推送。
- 数据：V93 新增表可保留（无副作用）或人工 drop；V94 新增的权限/菜单/角色绑定按 ID 段（权限 3020–3029、菜单 7225–7229）定向清理并恢复套餐 JSON 快照；workflow V7 的 `form_code` 可空列保留兼容，如需回收再走新版本迁移。
- 已执行迁移文件视为只读，回滚不以改写已发布 SQL 的方式进行。

## 6. 验收标准

1. `mvnd -T4 -B -pl :apex-system,:apex-workflow verify` 通过（编译、单测、failsafe、spotless、PMD p3c、JaCoCo 门槛全过）。
2. 全量 `mvnd -T4 -B clean verify` 反应堆 `BUILD SUCCESS`、测试 `Failures: 0 / Errors: 0`。
3. 新增单测覆盖 `SchemaJsonValidator`（合法/非法、各校验分支）、`FormSchemaService`/`PageSchemaService`（CRUD、发布/下线、按 code、已发布清单）、两 Handler（成功与校验失败路径）、`WorkflowService` formCode 规范化与长度校验。
4. 迁移：MySQL/PostgreSQL 版本集合一致；V94 权限/菜单幂等可重入；双库迁移集成测试通过。
5. 治理门禁：`scripts/governance/verify-docs.sh`、`scripts/governance/audit-backend-rules.sh`、`scripts/governance/check-memory-sync.sh` 无阻断项；任务盘与记忆台账已登记。
6. 未验证项（运行期全栈联调、真实容器端到端）在交付记录中明确标注，不宣称已通过。

## 7. 2026-12-25 评审整改补充（批次 A/B）

> 依据：[2026-12-25 低代码平台标准符合性评审报告](../reviews/2026-12-25-lowcode-platform-review.md) 与 [整改方案](../plans/2026-12-25-lowcode-platform-remediation-plan.md)。本节为增量契约，不改变上文已生效的既有路径与响应语义。

### 7.1 安全边界（A2）

- 数据源地址白名单：`apex.lowcode.datasource.allowed-prefixes`（默认空，**fail-closed**，未配置时拒绝所有 `dataSource`）；`apex.lowcode.datasource.forbidden-prefixes` 固定禁止 `/internal/`、`/auth/`、`/actuator/`、`/admin-api/v1/lowcode/`、`/admin-api/v1/system/`，即使误加入白名单也会被拒绝。
- 运行配置：`apex-system-service` 的 `application.yml` 已提供 `apex.lowcode.datasource.allowed-prefixes: ${APEX_LOWCODE_DATASOURCE_ALLOWED_PREFIXES:}`，部署时按业务接口前缀注入逗号分隔值；未注入时保持 fail-closed。
- `dataSource.operations.*` 新增可选 `permission` 字段；前端运行期校验当前用户权限，无 `permission` 时仅允许 `GET`（写操作直接拒绝）。
- URL 占位符仅允许 `{id}` 与 `{<idField>}`；schema 最大 256KB。

### 7.2 校验与引用完整性（A4/A5/B2）

- `PageSchemaRequest.routePath` 必填、最长 200、格式 `^/[A-Za-z0-9_\-/]*$` 且禁止 `//` 与 `..`；`perms` 最长 100（与库列对齐）；`schemaJson` 最大 262144。
- 保存与发布均校验：`routePath` 租户内唯一（DB 唯一索引 `uk_lowcode_page_schema_tenant_route`）；页面 `formCode` 必须存在且已发布（存在 ACTIVE 快照）；非占位 `perms` 必须存在于 `sys_permission`。
- 语义校验：`prop`/`key`/选项与状态值唯一、`min <= max`、`pattern` 可编译、`defaultValue` 类型匹配、数组/选项层级上限、URL 占位符白名单；前后端共享夹具 `lowcode-schema-cases.json`。
- 新增校验端点：`POST /admin-api/v1/lowcode/forms/{id}/validate`、`POST /admin-api/v1/lowcode/pages/{id}/validate`，返回 `{valid, errors:[{path,message}]}`。
- 发布时若 `perms` 为空自动登记 `lowcode:page:{code}:view`，占位符（含 `{code}`/`{pageCode}`）自动解析并登记；幂等绑定管理员角色（id=1 且 code=ADMIN）。

### 7.3 发布快照、历史、差异与回滚（B1）

- 新增表 `lowcode_schema_release`（V96，MySQL + PostgreSQL）：`tenant_id/schema_type/schema_code/release_version/schema_json/meta_json/status/published_by/published_time/create_time`，唯一索引 `(tenant_id, schema_type, schema_code, release_version)`。
- 工作副本与线上快照分离：已发布页面/表单允许直接编辑工作副本（不再要求先下线）；`by-code` 与 `/pages/published` 只读取 ACTIVE 快照；`releaseVersion` 为新增响应字段（兼容旧客户端）。
- 发布写入新 ACTIVE 快照并将旧 ACTIVE 置为 INACTIVE；下线将 ACTIVE 置为 INACTIVE；回滚以历史快照生成新版本（append-only）。
- 新增端点（`{forms|pages}` 同构）：
  - `GET /{forms|pages}/{id}/releases`：版本历史摘要
  - `GET /{forms|pages}/{id}/releases/{version}`：指定版本快照
  - `GET /{forms|pages}/{id}/releases/diff?from=&to=`：JSON 路径差异（`ADDED/REMOVED/CHANGED`）
  - `POST /{forms|pages}/{id}/rollback/{version}`：回滚生成新版本
  - `POST /{forms|pages}/{id}/clone`：克隆为草稿
  - `GET /forms/published`：已发布表单摘要（供设计器与工作流选择）
- 存量已发布数据由 V96 回填 ACTIVE 快照（幂等）；页面表新增 `schema_version` 列。

### 7.4 运行期缓存与迁移（B4/B5/A7）

- `GET /forms/by-code/{code}`、`GET /pages/by-code/{code}`、`GET /pages/published` 返回 `ETag` 与 `Cache-Control: no-cache`，`If-None-Match` 命中返回 304；前端按 `releaseVersion` 复用客户端 schema 缓存。
- 新增 `GET /admin-api/v1/lowcode/export`、`POST /admin-api/v1/lowcode/import`（模式 `NEW`/`OVERWRITE_DRAFT`）、`GET /admin-api/v1/lowcode/templates`（内置表单/页面模板）；前端新增 `/lowcode/package` 导入导出管理页（导出预览/复制/下载、导入与冲突/告警展示、模板查看），V98 登记菜单（id=7230，component `lowcode/package/index`）。
- 工作流启动/任务完成请求支持可选 `formData`（JSON 对象字符串，最大 262144），写入/更新流程实例 `form_data`；实例详情与任务 DTO 新增可空 `formCode` 与 `formData`。
- 前端工作流闭环：新增 `FormRuntime.vue` 按 `formCode` 加载已发布表单并校验/同步数据；待办任务办理对话框按任务 `formCode` 渲染表单并回填 `formData`、提交时回传；发起流程对话框按流程编码查询定义，若定义绑定 `formCode` 则渲染表单并随启动请求提交 `formData`。
- 迁移：V95（逻辑删除归一 `deleted=id` + 页面路由唯一索引）、V96（发布快照表 + 页面版本列 + 回填）、V97（页面菜单绑定列）、V98（导入导出菜单），均 MySQL/PostgreSQL 成对。

### 7.5 页面菜单整合（B3）

- 页面元数据新增菜单登记配置：请求字段 `registerMenu`、`menuParentId`、`menuSort`、`menuVisible`；V97 在 `lowcode_page_schema` 增加 `menu_id`、`menu_enabled`、`menu_parent_id`、`menu_sort`、`menu_visible`；`PageSchemaDTO` 返回 `menuId`/`registerMenu`/`menuParentId`/`menuSort`/`menuVisible`。
- 发布页面时若 `registerMenu=true`：校验名称不超过 50 字符、`menuVisible` 为 0/1、父菜单存在且非按钮类型；随后幂等新增或更新 `sys_menu` 菜单（`menu_type=1`、`component=lowcode/render`、`path=routePath`、`perms` 取页面权限码首项、`icon/sort/visible` 取页面配置），回写 `menu_id`。若 `registerMenu=false` 且已有 `menuId`，发布时停用并隐藏该菜单。
- 下线页面时停用并隐藏关联菜单；删除页面（仅草稿可删）时逻辑删除关联菜单；回滚页面时按登记配置同步菜单名称、路径、图标与权限。
- 前端动态路由：`sys_menu` 中 `component=lowcode/render` 的菜单按 `routePath` 与已发布页面清单匹配，匹配后绑定 `pageCode`/`lowcodePage`/页面 `perms`，不再重复注册页面路由；未匹配（如已下线）的低代码菜单路由被移除；非低代码菜单与已发布页面的真实路径冲突仍保留告警。
- 菜单权限与租户套餐：自动登记的菜单沿用 `sys_menu` 全局菜单体系，受租户套餐 `menu_ids` 约束；`platform-full` 套餐在 V94/V98 中重算，其他套餐需在菜单管理中按需授权。

## 8. 2026-12-25 批次 C-MVP 与真实 E2E 补充

> 依据：[整改方案](../plans/2026-12-25-lowcode-platform-remediation-plan.md) §5 批次 C（C1–C4）与评审 LC-17。本节为增量契约，不改变第 7 节既有路径与语义。

### 8.1 动作与事件编排（C1）

- 行操作/工具栏 `action` 白名单：`type` ∈ `api|navigate|openForm|startWorkflow|message`；允许字段 `type,permission,confirm,successMessage,operation,path,formCode,mode,workflowCode,level,text`。
- `api` 通过页面数据源 `operation` 执行（内置 `list/get/create/update/delete` 或 `custom:<name>`）；`navigate` 仅允许站内路径；`openForm` 的 `mode` ∈ `create|edit|view`；`message` 的 `level` ∈ `success|warning|info|error`；`startWorkflow` 按 `workflowCode` 发起并携带 `businessKey=lowcode-{id}` 与 `formData`。
- 字段事件：`events.onChange` / `events.onBlur` 为动作数组，每个字段每种事件最多 20 条；前端 `ProForm` 触发并交由 `SchemaPage` 注入的 `runFieldEvent` 执行。

### 8.2 数据源注册、字典与远程选项（C2）

- 新增表 `lowcode_data_source`（V99，MySQL + PostgreSQL）：`tenant_id/code/name/base_url/operations_json/status/description/...`，租户内 `code` 唯一；`status=1` 为已发布。
- 端点（权限 `lowcode:datasource:read|create|update|delete|publish`）：
  - `GET/POST /admin-api/v1/lowcode/data-sources`、`GET/PUT/DELETE /admin-api/v1/lowcode/data-sources/{id}`、`POST /{id}/publish`、`POST /{id}/unpublish`
  - `GET /admin-api/v1/lowcode/data-sources/by-code/{code}`（权限 `lowcode:runtime:read`，只返回已发布）
- 数据源配置校验：`operationsJson` 为对象；每个操作 `method` 与 `path` 合法，非 GET 操作必须声明 `permission`；`baseUrl` 沿用第 7.1 节白名单 fail-closed；schema 中页面 `dataSource` 支持 `code`（引用已发布数据源，发布时校验）或内联 `baseUrl` 二选一，并支持 `resultPath`/`totalPath`/`paramMap` 映射。
- 字段选项来源：`optionsSource` ∈ `static|dict|api`；`dict` 请求 `/admin-api/v1/dict/data?dictType=`；`api` 仅允许 GET 且走安全 URL 与 `permission` 校验；前端 `lowcodeOptions` 缓存字典与接口选项。
- 前端 `lowcodeDataSource.ts` 按 `code` 懒解析注册表并缓存，执行操作时统一映射参数、提取 `resultPath`/`totalPath`，权限缺失 fail-closed。

### 8.3 表单运行期与节点表单（C3）

- 工作流定义 DAG 节点新增可选 `formCode`（≤100，`^[A-Za-z0-9_:-]+$`）；任务查询回填 `formCode` 时优先取当前节点配置，缺省回退流程定义级 `formCode`。
- 页面 schema 支持 `formCode` 关联表单：页面设计器可从关联表单同步字段；运行期 `SchemaPage` 在 `form` 为空且存在 `formCode` 时加载已发布表单字段。
- 运行期只读端点权限统一为 `lowcode:runtime:read`（V100 授予全部未删除角色）：`GET /forms/by-code/**`、`GET /forms/published`、`GET /pages/by-code/**`、`GET /pages/published`、`GET /data-sources/by-code/**`。
- 网关确认：`apex-gateway` 的 `application.yml` 已有 `/admin-api/v1/**` 与 `/api/v1/**` 回退至 `apex-system-service`，低代码新增路径无需修改网关路由。

### 8.4 物料注册中心与设计器增强（C4）

- 新增表 `lowcode_material`（V100，MySQL + PostgreSQL）；内置 12 个物料（`input/textarea/number/nullable-number/select/switch/date/datetime/tree-select/file-upload/tags/custom`）与租户已发布自定义物料合并，`GET /admin-api/v1/lowcode/materials`（权限 `lowcode:material:read`）。
- 表单/页面发布校验 `customRender` 引用的物料必须为内置或已发布自定义物料，否则返回路径 `form.customRender` 的校验错误。
- 表单设计器新增撤销/重做（历史上限 50）、复制/粘贴/克隆字段、拖拽重排与快捷键（输入框内跳过）；属性面板新增选项来源（静态/字典/接口）与正则 `pattern` 规则；页面设计器新增关联表单字段同步、行操作/工具栏动作类型与字段编辑、数据源编码/结果路径/总数路径配置；物料面板优先读取物料接口，失败回退内置列表。

### 8.5 真实全链路 E2E（LC-17）

- 新增 `LowCodeFullChainE2ETest`（`@EnabledIfSystemProperty(named="apex.remote-it.enabled", matches="true")`），使用真实 Spring WebFlux 应用 + MySQL（Flyway V1–V100）+ Redis + 真实 JWT 签发，覆盖：禁止前缀数据源拒绝 → 数据源创建/发布 → 表单创建/发布/运行期读取 → 页面创建/校验/发布/运行期读取与已发布清单 → 更新发布 v2 → 回滚 v1 生成 v3。
- 测试通过 `@ActiveProfiles({"it-local","it"})` 使用 `ItProfileSecurityConfiguration`（固定租户 `default` 与 `AuthenticatedUser(1, openId, default)`），并在测试准备中授予 `lowcode:*` 权限、绑定平台套餐、清理低代码测试数据保证幂等；`@TestPropertySource` 关闭 `apex.features.auth-center-permission` 并注入测试加密密钥与数据源白名单前缀。

## 9. 2026-12-26 批次 C 边界、C5 表达式与 C6 流程设计器

### 9.1 数据源服务端代理与页面批量操作

- 新增 `POST /admin-api/v1/lowcode/data-sources/by-code/{code}/proxy/{operation}`（权限 `lowcode:runtime:read`）：请求体 `{pathParams, queryParams, body}`；服务端校验已发布数据源、操作配置、路径占位符与操作声明的 `permission`，透传 Authorization 头，经 `apex.lowcode.datasource.proxy-base-url`（默认 `http://127.0.0.1:8082`）调用同源目标；目标 `Result` 成功包装自动解包 data。前端注册表 code 数据源统一走代理，内联 `baseUrl` 保持直连。
- 页面 schema 增加 `selectable`；页面列表开启多选并支持草稿行批量删除（权限 `lowcode:page:delete`）；页面设计器内嵌表单字段支持拖拽重排（`reorderPageFormField`）。

### 9.2 C5 表达式、i18n 与栅格

- 表单字段新增：`visibleWhen/disabledWhen/requiredWhen/compute`（结构化 AST）、`span`（1–24）、`labelKey/titleKey/placeholderKey/messagesKey`；根级新增 `titleKey`、`layout.columns`（1–4）。
- 表达式操作符白名单：`eq/ne/gt/gte/lt/lte/in/contains/and/or/not`；函数白名单：`concat/upper/lower/sum/avg/dateAdd/formatDate`；嵌套深度 ≤10、args ≤20、值数组 ≤100、字符串值 ≤1000；i18n 键正则 `^[A-Za-z0-9_.:-]{1,100}$`；Schema 单字符串上限 20000。
- 运行期：`visibleWhen` 隐藏、`disabledWhen` 禁用、`requiredWhen` 动态必填、`compute` 深度监听写回；`el-col` 按 span/columns 布局，宽度 <768px 强制单列；`*Key` 缺失翻译时回退原文。

### 9.3 C6 可视化流程设计器

- 前端路由 `/workflow/designer?id={id}`（亦支持 `?code=`）：画布节点/连线可视化编辑、节点属性（含 `formCode` 从已发布表单选择）、高级 JSON 兜底、校验/保存/发布；节点坐标仅保存在前端 layout，不写入 definitionJson。
- 后端 DAG 校验沿用 `WorkflowDefinitionGraph`（节点类型、审批人、边引用、节点 `formCode`）。

## 10. 2026-12-26 批次 D 数据模型与代码生成（B 代码生成优先）

### 10.1 数据模型元数据（V101）

- 表：`lowcode_data_model`、`lowcode_data_field`、`lowcode_data_relation`（均含 `tenant_id`、审计字段与逻辑删除）；权限 3050–3054（`lowcode:model:read/create/update/delete/publish`）；菜单 7231「数据模型」。
- 端点：`GET/POST /admin-api/v1/lowcode/data-models`、`GET /data-models/export`、`GET/PUT/DELETE /data-models/{id}`、`POST /{id}/publish`、`POST /{id}/ddl-preview`。
- DTO/请求字段：`code,name,physicalTable,description,fields[{fieldCode,label,type,length,precision,nullable,defaultValue,enumOptions,indexed,sort}],relations[{fieldCode,targetModelCode,relationType}],version(lockVersion)`；字段类型 `string/text/number/decimal/boolean/date/datetime/json/enum`；关系类型 `many-to-one/one-to-many`；字段编码/模型编码/表名小写标识符，系统保留字段禁止占用。
- DDL 预览成对返回 MySQL（反引号、DATETIME、TINYINT(1)、JSON）与 PostgreSQL（TIMESTAMP、BOOLEAN、JSONB）；导出包 `{models:[...]}` 供生成器消费。
- 应用模板：`GET /admin-api/v1/lowcode/app-templates` 返回 `customer-app`、`approval-app` 资产包（models + forms + pages）。

### 10.2 生成器 `--from-lowcode`

- `apex-generator --from-lowcode <json> -o <dir> [-v <version>] [-f <frontendDir>] [--write]`；默认 dry-run，`--write` 写入，已存在文件跳过不覆盖并输出冲突摘要；`-i` 与 `--from-lowcode` 互斥，`-i` 顶层含 `models` 自动识别低代码包。
- 每模型生成独立目录：MySQL/PostgreSQL 迁移 + Entity/DTO/Repository/PO/Mapper/Handler/Router 骨架；`-f` 时为 pages 生成 `src/views/lowcode/generated/<pageCode>/index.vue` 与 `schema.json`。

## 11. 2026-12-26 批次 E 可观测与基线

- 指标前缀 `apex.lowcode.`：`publish{type}`、`rollback{type}`、`runtime.load{type,result}`、`datasource.proxy{result}`、`validation.failure{type}`（Micrometer）。
- 安全基线：畸形/超深/超大/路径穿越/控制字符/随机变体输入稳定抛 `SchemaValidationException`；性能基线：20 字段含表达式表单校验平均约 0.418ms（阈值 20ms）。
- 真实全链路 E2E 覆盖数据模型创建/DDL/发布/导出与应用模板目录。

## 12. 2026-12-26 边界收口（真实浏览器联跑、生成器编译与模板实例化）

### 12.1 真实后端浏览器 E2E

- 新增 gated 用例 `apex-admin-web/e2e/lowcode-real-backend.spec.ts`：设置 `REAL_BACKEND_E2E=1`、`REAL_BACKEND_JWT_SECRET`，Vite 通过 `VITE_API_PROXY_TARGET=http://127.0.0.1:18082` 代理到真实 `apex-system-service`；用例使用真实 HS256 认证中心形态 access token 与真实 MySQL/Flyway 数据。
- 覆盖：真实登录态菜单/身份加载、页面运行期 `visibleWhen` + `compute` 表达式、页面列表批量下线/批量发布、数据模型列表与 MySQL/PostgreSQL DDL 预览；2026-12-26 实测 1 passed（6.0s）。

### 12.2 页面生命周期批量操作

- 页面列表新增「批量发布」「批量下线」按钮（权限 `lowcode:page:publish`）；批量删除对已发布页面先调用下线再删除（失败汇总并跳过该行删除），草稿直接删除。

### 12.3 应用模板一键实例化

- 新增 `POST /admin-api/v1/lowcode/app-templates/{key}/instantiate`（权限 `lowcode:form:create`，`@OperationLog`），返回 `LowCodeAppInstantiateResultDTO{templateKey,models,forms,pages}`；按模板 `schemaJson` 依次调用数据模型/表单/页面应用服务创建草稿。
- 前端数据模型页新增「应用模板」弹窗：加载 `GET /app-templates`，选择模板后调用实例化接口并刷新列表。

### 12.4 生成器边界收口

- `apex-generator --from-lowcode`：
  - 同包目标模型的 `many-to-one` 关系生成 `*Ref` 联表展示字段（Entity/DTO/PO `@TableField(exist=false)`）与 Mapper `@Select` 方法 `selectWithRelationsById`（LEFT JOIN 目标表取首个 string 字段/`id`）。
  - `-f` 时为 forms 生成 `src/views/lowcode/generated/<formCode>/Form.vue` 与 `schema.json`。
  - 新增 `LowCodeGeneratedCodeCompileTest`（`apex-system` test 作用域引用 generator）用真实 `javac -proc:full` 编译生成的全部 Java 文件（含联表字段/查询）。
  - `scripts/dev/codegen/generate.sh` 支持 `--from-lowcode` 并与 `-i` 互斥，参数经数组透传。
- 数据源服务端代理配置 `apex.lowcode.datasource.proxy-base-url` 增加 `APEX_LOWCODE_DATASOURCE_PROXY_BASE_URL` 环境变量占位与配置文档、`.env.example` 条目。

### 12.5 真实联跑发现并修复的缺陷

- V102（MySQL/PostgreSQL 成对）：`lowcode_form_schema` / `lowcode_page_schema` 的 `deleted` 由 INT/INTEGER 扩宽为 BIGINT，修复雪花主键逻辑删除 `deleted=id` 溢出导致删除 409 的问题。
- 低代码 DTO 的 Long 主键统一 `@JsonSerialize(using = ToStringSerializer.class)` 序列化为字符串；前端 `LowcodeId = number | string`，列表/设计器/版本抽屉/批量操作不再 `Number(id)` 转换，避免 JS 精度丢失。
- `application-dev.yml` 的 `cors.allowed-origins` 增加 `http://127.0.0.1:5173`–`5175`，修复 Vite 绑定 `127.0.0.1` 时浏览器写请求被 CORS 403 拒绝的问题。

### 12.6 仍保留边界（2026-12-26 二次收口后）

- 无：`one-to-many` 与跨包 `many-to-one` 联表代码、真实后端浏览器 E2E 一键运行脚本已补齐，详见 §13。
- 说明：真实后端浏览器 E2E 因需 Docker 启动临时 MySQL/Redis 与打包真实服务，仍以 `REAL_BACKEND_E2E=1` gated 用例保留在默认 Playwright 之外，通过 `npm run test:e2e:real` 一键执行。

## 13. 2026-12-26 二次边界收口

### 13.1 关系元数据扩展（V103）

- `lowcode_data_relation` 新增可选列 `target_table`、`target_display_field`（V103 MySQL/PostgreSQL 成对）；`LowCodeDataRelationEntity/PO/Request/DTO` 与前端 `LowcodeDataModelRelationDTO`/数据模型关系表格同步支持。
- 校验：`many-to-one` 的 `fieldCode` 必须存在于本模型字段；`one-to-many` 的 `fieldCode` 为子表外键列名（不要求出现在本模型字段）；`targetTable`/`targetDisplayField` 非空时须为合法标识符。

### 13.2 生成器关系代码

- `many-to-one`：同包目标取目标模型物理表与首个 string 字段；跨包目标优先 `targetTable`/`targetDisplayField`，缺省推导 `lc_<targetModelCode>` 与 `name`；生成 `*Ref` 字段与 Mapper `selectWithRelationsById`。
- `one-to-many`：生成子表集合字段（PO `@TableField(exist=false)`）与 Mapper `select<FieldPascal>List`（`SELECT r.* FROM <targetTable> r WHERE r.<fieldCode> = #{id}`）；同包目标使用目标 `PO/DTO/Entity` 类型，跨包目标使用 `Map<String, Object>`。
- `LowCodeGeneratedCodeCompileTest` 覆盖同包 one-to-many 与跨包 many-to-one/one-to-many 的 javac 编译。

### 13.3 真实后端浏览器 E2E 自包含运行

- 新增 `scripts/dev/run-real-browser-e2e.sh`：自动启动临时 MySQL 9 + Redis 容器（随机宿主端口）、固定 JDK/mvnd 打包并启动真实 `apex-system-service`、等待 captcha 端点就绪、以 `VITE_API_PROXY_TARGET` 执行 gated Playwright 用例，退出时清理进程与容器；前端 `package.json` 提供 `npm run test:e2e:real`。
- 新增 CI 工作流 `.github/workflows/lowcode-real-e2e.yml`：push/PR（master/test/dev）与手动触发时检出双仓、安装固定 JDK/mvnd 与 Node/Playwright Chromium，执行同一脚本，将真实后端浏览器 E2E 纳入 CI 门禁（本地默认 `npx playwright test` 仍保持 gated 跳过，需 Docker 时使用 `npm run test:e2e:real`）。
- 脚本兼容 Linux CI：用 `python3` 检测 5173 端口占用并显式检查 `zsh` 依赖。
- 实测 `npm run test:e2e:real` 1 passed（13.5s）；工作流经 actionlint 校验通过。

### 13.4 全量 Playwright 历史失败修复

- `e2e/helpers.ts` 的 `mockBackend` 权限夹具补齐各页面菜单权限码（`system:config:list`、`kb:space:list`、`monitor:*`、`iot:rule:list`、`office:approval:list` 等），修复权限守卫加固后 `pro-page`/`tenant`/`office` 等 403 失败。
- 同步修正 `lowcode.spec.ts` 运行期 dataSource 写操作权限码夹具与表单设计器工作副本文案断言；全量 Playwright 38 passed / 1 skipped（gated 真实后端用例）。
