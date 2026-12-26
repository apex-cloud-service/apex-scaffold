# 2026-12-25 低代码平台标准符合性评审报告（待业主确认）

> **状态**：待业主确认；仅完成只读静态评审，未修改任何业务代码，未执行后端构建/测试或前端单测/E2E。
> **配套整改方案**：[2026-12-25 低代码平台评审整改方案](../plans/2026-12-25-lowcode-platform-remediation-plan.md)（待确认后按批次执行）。
> **评审对象**：后端 `apex-scaffold`（`dev` @ `a87233e0`，版本 `1.3.1`，工作区干净）；前端 `apex-admin-web`（`dev` @ `79075ad`，版本 `1.3.0`，工作区干净）。
> **范围**：以低代码平台通用能力标准为基线，评审两仓与低代码相关的实现（元数据、设计器、渲染器、数据源、流程表单、权限、生命周期、测试与文档）；不重复评审 2026-12-24 架构评审已覆盖的非低代码主题。

## 1. 评审依据与能力标准

本报告采用「低代码平台能力模型」作为评审基线，覆盖 10 个能力域；每个域按 **L0 缺失 / L1 原型 / L2 可用 / L3 生产级 / L4 平台级生态** 评级。

| 域 | 标准要求（评审要点） | 本仓库对应实现 |
| --- | --- | --- |
| D1 可视化设计 | 表单/页面/流程设计器：拖拽与布局、属性面板、事件绑定、撤销重做、预览、版本对比 | 前端表单/页面设计器；工作流仅 DAG JSON 文本框 |
| D2 数据建模与存储 | 业务对象/字段/关系/字典建模、DDL 生成与变更、动态数据存储或代码生成闭环 | 无数据模型设计器；`apex-generator` 为离线 CLI |
| D3 元数据与 Schema 契约 | Schema 白名单校验、格式版本、引用完整性、大小限制、双端一致 | `SchemaJsonValidator` + 前端 `schemaParser` |
| D4 运行期引擎 | 独立表单/页面渲染、CRUD 与自定义动作执行、数据源适配、表达式与联动 | `SchemaPage`/`ProPage`/`lowcodeDataSource` |
| D5 流程编排 | 可视化流程设计、节点表单绑定、任务表单渲染与数据回填、校验与发布 | 工作流引擎 + 定义 `formCode`（弱校验） |
| D6 集成与扩展 | 数据源/连接器注册、API 编排、字典/远程选项、物料市场、自定义组件 SDK | 同源 REST 6 操作 + 前端自定义控件注册表 |
| D7 生命周期与治理 | 草稿/发布隔离、发布快照与版本历史、差异/回滚、灰度/定时、导入导出、跨环境迁移、模板库 | 单表 `status` 草稿/发布；无快照/历史/导入导出 |
| D8 安全、权限与多租户 | 租户隔离、RBAC、数据源白名单与最小权限、发布权限校验、输入边界 | 租户拦截器、权限码、同源白名单、操作日志 |
| D9 运维与体验 | 发布缓存/版本头、可观测指标、国际化、响应式/多端 | 无缓存/版本头/指标/i18n/响应式 |
| D10 测试与交付 | 单测/契约/组件/E2E（真实栈或明确 mock 边界）、迁移双库验证、门禁 | 后端 104 个低代码单测；前端单测 + 路由 mock E2E |

## 2. 总体结论

| 维度 | 评级 | 结论 |
| --- | --- | --- |
| D1 可视化设计 | **L1–L2** | 具备表单/页面设计器雏形（物料点击添加、上移下移、属性面板、实时预览、高级 JSON），但无拖拽/布局/撤销重做/版本对比；工作流无设计器 |
| D2 数据建模与存储 | **L0–L1** | 无业务对象/数据模型设计，无动态数据存储或通用数据 API；表单只描述 UI，数据仍依赖手写业务接口 |
| D3 元数据与 Schema | **L2** | 白名单校验、乐观锁、租户隔离可用；缺语义校验、格式版本、引用完整性、大小上限、双端契约夹具 |
| D4 运行期引擎 | **L1–L2** | 声明式 CRUD 列表页可运行；无独立表单运行期、自定义动作无执行语义、无表达式/联动、数据源仅同源 REST 6 操作 |
| D5 流程编排 | **L1** | 工作流引擎与 DAG 校验存在；定义仅 DAG JSON 编辑，`formCode` 后端存储但前端不可配、运行期不消费 |
| D6 集成与扩展 | **L1** | 前端有 `registerCustomField` 注册表；后端无物料注册中心，无字典/远程选项，无连接器/API 编排 |
| D7 生命周期与治理 | **L1** | 仅单记录状态位；已发布必须下线才能改；无发布快照/历史/回滚/导入导出/跨环境迁移/模板库；存在逻辑删除唯一键缺陷 |
| D8 安全、权限与多租户 | **L2** | 租户隔离、操作日志、同源白名单是亮点；但数据源可指向任意同源管理接口（越权风险）、页面 `perms` 未注册校验、输入边界与库约束不一致 |
| D9 运维与体验 | **L1** | 无发布缓存/版本头、无低代码指标、无 i18n、无响应式 |
| D10 测试与交付 | **L2** | 后端低代码单测覆盖较完整（5 个测试类 104 个 `@Test`）；前端 E2E 全部 route mock，缺真实全栈链路与双端校验一致性测试 |

**核心判断**：当前实现是一个**可用的「低代码元数据登记 + 声明式 CRUD 页面渲染器」雏形（工具级 / 低代码 1.0）**，在租户隔离、Schema 白名单、乐观锁与基础设计器上已有良好基础；但距离「生产级低代码平台」仍存在**结构性能力缺口**：数据建模与存储、流程/表单闭环、动作与表达式引擎、发布版本治理、数据源与扩展生态。已实现部分也存在若干**声明了但运行期不生效/不安全的缺陷**，须优先整改。

## 3. 已具备能力（确认达标项）

| 能力 | 证据 | 评价 |
| --- | --- | --- |
| 低代码元数据四层 DDD 落地（system 域） | `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/{domain,application,infrastructure,interfaces}/**/lowcode` | 分层规范，构造器注入、MapStruct、Lombok、`@RequirePermission`/`@OperationLog` 齐全 |
| 17 个管理端点 + OpenAPI 元数据 | `LowCodeRouter.java`（`@RouterOperations` 17 项，含 method）、`FormSchemaHandler.java`、`PageSchemaHandler.java` | 符合 B1/B8，纳入既有 OpenAPI 覆盖测试 |
| Schema 白名单校验（拒函数/未知键/非法枚举） | `SchemaJsonValidator.java:38-210, 315-362, 507-543` | 安全方向正确；缺语义校验（见 LC-08） |
| 乐观锁 + 草稿状态流转 + 已发布禁删 | `FormSchemaService.java:100-149, 328-339`；`PageSchemaService.java:100-149, 330-341` | 基础并发控制有效；但发布态与草稿同记录（见 LC-05） |
| 租户隔离 + 写操作日志 | `FormSchemaService.java:359-380`；`PageSchemaService.java:361-382`；Handler `@OperationLog` | 查询/写入均校验租户归属，跨租户返回 403 |
| 表单/页面设计器基础能力 | `apex-admin-web/src/views/lowcode/form-designer/index.vue`、`page-designer/index.vue`、`components/FieldPalette.vue`、`FieldPropertyPanel.vue` | 可完成简单 CRUD 页面配置、预览、保存、发布 |
| 运行期声明式 CRUD 渲染 | `apex-admin-web/src/components/pro/SchemaPage.vue`、`ProPage.vue`、`useCrudPage.ts`、`lowcodeDataSource.ts` | 支持分页/搜索/新增/编辑/删除/启停/状态标签 |
| 同源数据源白名单（前后端双校验） | `SchemaJsonValidator.java:202, 891-912`；`schemaParser.ts:535-562`；`lowcodeDataSource.ts:87-120` | 拒绝外链、`//`、`..`、`/internal/`、编码穿越 |
| 动态路由与权限 fail-closed | `apex-admin-web/src/router/dynamic.ts:117-183`；`router/index.ts:187-201`；`permissionGuard.ts:17-42` | 已发布页面按 `routePath` 注册，无权限跳 403 |
| 权限码与菜单种子 | `V94__register_lowcode_menus_and_permissions.sql`（10 个 `lowcode:*` 权限 + 4 个菜单 + 管理员绑定） | 管理员菜单可用 |
| 测试基础 | 后端 `SchemaJsonValidatorTest`(28)/`FormSchemaServiceTest`(27)/`PageSchemaServiceTest`(26)/`FormSchemaHandlerTest`(12)/`PageSchemaHandlerTest`(11)；前端 `schema-deserialize`/`lowcodeDataSource`/`designers`/`render`/`low-code lists` 等 | 核心逻辑有单测覆盖；运行期真实栈与前端 E2E 仍为 mock（见 LC-17） |

## 4. 不符合标准项（缺陷清单）

> 严重度：**P1** 高概率安全/功能缺陷或核心闭环断裂；**P2** 标准符合性缺口或可维护性风险；**P3** 改进项。

### LC-01 [P1] 逻辑删除与唯一索引冲突：同编码「删除→重建→再删除」必然报唯一键冲突

- **标准**：D7 生命周期治理 / 元数据完整性与可重复删除。
- **证据**：
  - `V93__create_lowcode_form_and_page_schema.sql`（MySQL `:31,:33,:51,:53`；PostgreSQL `:35,:72`）`deleted` 取值为 `0/1`，唯一索引为 `(tenant_id, code, deleted)`。
  - `BasePO.java:75-77` 使用 `@TableLogic` 默认逻辑删除值 `1`；各服务配置 `logic-delete-value: 1`（如 `apex-services-bom/apex-workflow-service/src/main/resources/application.yml:89-91`，system 使用 MyBatis-Plus 默认值同口径）。
  - `FormSchemaRepositoryImpl.deleteById` / `PageSchemaRepositoryImpl.deleteById` 走 MyBatis-Plus 逻辑删除，将 `deleted` 置为 `1`。
- **影响**：同一租户同一编码被删除后重建、再次删除时，第二条已删除记录 `(tenant, code, 1)` 与第一条冲突，接口返回数据库唯一键错误（500），删除操作不可重复执行；表结构与「逻辑删除可多次发生」的标准模型不匹配。
- **整改方向**：见整改方案批次 A（A1）：将逻辑删除值改为记录主键（`deleted = id`）并迁移存量已删记录，保持唯一索引语义；补「删除→重建→再删除」回归测试。

### LC-02 [P1] 数据源可驱动浏览器调用任意同源管理接口，存在越权/混淆代理风险

- **标准**：D8 安全与权限 / 数据源最小权限与审批。
- **证据**：
  - `SchemaJsonValidator.java:202, 891-912` 仅要求 `dataSource.baseUrl` 与操作 `url` 以 `/api/` 或 `/admin-api/` 开头，未限定具体接口或所需权限。
  - `apex-admin-web/src/components/pro/lowcodeDataSource.ts:87-99` 使用当前登录用户令牌发起请求；`update`/`remove` 支持 `PUT/PATCH/DELETE`。
  - 页面元数据可由具备 `lowcode:page:create/update/publish` 的用户创建/发布，无需具备目标业务接口权限。
- **影响**：低权限页面作者可把页面 `dataSource` 指向任意同源管理接口（例如用户管理、角色授权、配置修改等写接口），诱导具备高权限的查看者打开页面后以查看者身份执行操作，形成「低权限作者借高权限查看者之手」的混淆代理越权；同源白名单无法阻止此类风险。
- **整改方向**：见批次 A（A2）与批次 C（C2）：引入数据源/接口白名单注册表（后端配置或元数据表），每个操作声明所需权限并校验；默认仅允许显式登记的接口前缀；禁止指向 `/internal/`、`/auth/`、`/actuator/` 等敏感路径。

### LC-03 [P1] 自定义行操作/工具栏动作在运行期静默无效果（声明存在但不执行）

- **标准**：D4 运行期引擎 / 事件与动作编排。
- **证据**：
  - `ProPage.vue:211-234` 仅内置处理 `create/refresh/edit/delete/toggle`，其余 key 通过 `emit('toolbar' | 'row-action')` 交给父级。
  - `SchemaPage.vue:30` 渲染 `ProPage` 时未监听 `@toolbar` / `@row-action`；`views/lowcode/render.vue:37` 亦未监听。
  - Schema 白名单允许任意 `key`（`SchemaJsonValidator.java:159-170`；`schemaParser.ts:332-388`）。
- **影响**：设计器中配置的自定义行操作/工具栏按钮在运行期点击后无任何行为，且无提示；用户会认为配置生效，属于「声明存在但被静默吞掉」的缺陷，也使低代码页面无法承载导出、跳转、审批等常见动作。
- **整改方向**：见批次 A（A3 最小修复：透传事件并给出明确未实现提示）与批次 C（C1 动作编排模型：API/跳转/打开表单/启动流程/消息提示等可配置动作）。

### LC-04 [P1] 工作流表单绑定未闭环：后端存 `formCode`，前端不可配置，运行期不消费

- **标准**：D5 流程编排 / 节点表单绑定与任务表单渲染。
- **证据**：
  - 后端 `apex-components-parent/apex-workflow/src/main/java/com/apex/scaffold/workflow/domain/model/WorkflowDefinition.java:56` 有 `formCode`；`CreateWorkflowDefinitionRequest.java:43`、`UpdateWorkflowDefinitionRequest.java:32` 接收该字段；`WorkflowService.java:155-170, 192-206` 仅做去空白与长度校验（弱校验）。
  - 前端 `apex-admin-web/src/types/workflow.ts:456-471` 的创建/更新载荷不含 `formCode`；`views/workflow/definition/index.vue:82-107` 只有「DAG JSON」文本框，无表单选择/绑定。
  - 运行期：`ProcessInstancePO.java:58` 有 `formData`（`contextJson`），但工作流启动/任务办理链路未按 `formCode` 加载已发布表单 Schema，前端亦无按 `formCode` 渲染任务表单的页面。
  - 表单运行期只读端点 `GET /admin-api/v1/lowcode/forms/by-code/{code}` 仅被表单设计器按 `?code=` 加载使用（`form-designer/index.vue:401`），业务运行期未消费。
- **影响**：`formCode` 只是存了一个字符串，既不能在工作流定义界面绑定，也不能在审批/办理任务时渲染与提交表单；工作流与低代码表单的「流程 + 表单」核心闭环断裂。
- **整改方向**：见批次 C（C3）：工作流定义前端增加已发布表单选择；任务/实例接口返回节点表单编码；前端任务表单按编码加载 Schema 并回填 `formData`；后端增加节点级表单绑定与校验；明确跨服务读取方式（system 运行期只读接口或内部签名接口）。

### LC-05 [P1] 草稿与已发布同记录：已发布不可编辑、必须下线，无发布快照/历史/回滚

- **标准**：D7 生命周期治理 / 草稿发布隔离、版本历史、回滚。
- **证据**：
  - `FormSchemaService.java:328-339` 与 `PageSchemaService.java:330-341`：`requireDraftAndVersion` 在 `isPublished()` 时直接拒绝更新，提示「请先下线」。
  - `FormSchemaEntity.java:67-71` 发布仅在同一行递增 `version`；`PageSchemaEntity.java:73-76` 发布无版本号字段。
  - 表结构只有当前态（`V93`），无发布快照/版本历史表；`PublishedPageDTO.java` 无版本字段。
- **影响**：
  1. 线上页面/表单需要修改时必须先下线，期间线上不可用（无法热更新）；
  2. 发布后旧版本 Schema 被覆盖，无法查看历史、无法对比差异、无法回滚到上一版本；
  3. 发布失败或误发布无法快速恢复，不满足低代码平台生产发布的基本要求。
- **整改方向**：见批次 B（B1）：新增发布快照/版本表（`lowcode_schema_release`），工作副本与已发布版本分离；发布写入不可变快照；提供历史列表、差异、回滚（以旧快照发布新版本）；运行期按最新有效快照读取。

### LC-06 [P1] 发布缺少引用完整性、权限码与路由唯一性校验

- **标准**：D3 元数据契约 / D7 发布前校验 / D8 权限一致性。
- **证据**：
  - `SchemaJsonValidator.java:333` 对页面 `formCode` 仅做字符串类型校验，不校验表单是否存在、是否已发布。
  - `PageSchemaRequest.java:47-49` 的 `perms` 为自由字符串（`@Size(max = 200)`）；`V94` 仅注册 10 个管理端 `lowcode:*` 权限码；发布时不校验 `perms` 是否存在于 `sys_permission`。
  - `PageSchemaRequest.java:39-41` 的 `routePath` 可空且无格式校验；`V93` `route_path` 为 `NOT NULL`；`PageSchemaService` 无 `routePath` 唯一性/冲突校验。
  - 前端 `dynamic.ts:117-149` 在路径冲突时直接跳过后者（`if (existingPaths.has(path)) continue`），无告警。
- **影响**：
  1. 页面可绑定不存在的 `formCode` 或未发布表单，直到运行期才暴露；
  2. `perms` 写成不存在的权限码时页面永远无人可访问（或误用既有高权限码扩大可见范围）；权限治理与菜单/权限体系脱节；
  3. 两个已发布页面可配置相同 `routePath`，后发布者静默不可达；`routePath` 为空时插入触发数据库非空约束（500）。
- **整改方向**：见批次 A（A4）与批次 B（B2）：保存/发布时校验 `formCode` 存在且已发布（同库强校验）；发布时校验 `perms` 在 `sys_permission` 中存在或自动登记页面专属权限码；`routePath` 必填、格式校验、租户内唯一（DB 唯一索引 + 服务校验），发布前冲突校验。

### LC-07 [P2] 请求边界与数据库约束不一致，合法请求可能触发 500

- **标准**：D3 元数据契约 / D8 输入边界。
- **证据**：
  - `PageSchemaRequest.java:39-41` `routePath` 无 `@NotBlank`，但 MySQL `V93:42` 与 PostgreSQL `V93:62` 为 `NOT NULL`。
  - `PageSchemaRequest.java:47-49` `perms` `@Size(max = 200)`，但 `V93:44` 为 `VARCHAR(100)`。
  - `schemaJson`（`FormSchemaRequest.java:43-44`、`PageSchemaRequest.java:55-56`）无长度上限，数据库为 `LONGTEXT`（`V93:24,45`）。
- **影响**：创建页面不传 `routePath` 或 `perms` 超过 100 字符时通过 Bean Validation 后在数据库报错，返回 500 而非 400；超大 `schemaJson` 可造成保存/下发/渲染的内存与带宽风险。
- **整改方向**：见批次 A（A4）：对齐 DTO 校验与库结构（`routePath` 必填且格式校验、`perms` 上限 100 或扩列、`schemaJson` 增加大小上限并统一提示）。

### LC-08 [P2] Schema 语义校验不足，错误配置到运行期才暴露

- **标准**：D3 元数据契约 / 保存前校验。
- **证据**：`SchemaJsonValidator.java:507-543` 校验字段键与类型，但未校验：
  - 表单/页面内 `prop`、列 `prop`、搜索 `prop`、行操作 `key`、工具栏 `key` 的唯一性；
  - `min <= max`、`rules` 中 `pattern` 是否为合法正则（前端 `schemaParser.ts:184-206` 原样透传，运行期 `useCrudPage.ts:108-116` 使用）；
  - 选项 `value` 重复、`defaultValue` 与控件类型匹配；
  - `dataSource` 操作引用与 `columns` 字段是否匹配（不可静态判定时至少做结构约束）。
- **影响**：重复 `prop` 会导致表单绑定覆盖/渲染错乱；非法 `pattern` 在表单校验时抛异常；`min>max` 导致输入永远不合法；问题只能在浏览器运行期发现。
- **整改方向**：见批次 A（A5）：扩展 `SchemaJsonValidator` 与 `schemaParser` 同步语义校验，并新增前后端共享的 JSON 夹具契约测试。

### LC-09 [P2] 无独立表单运行期渲染与数据提交能力

- **标准**：D4 运行期引擎 / 表单独立运行。
- **证据**：`deserializeFormSchema` 仅在 `form-designer/index.vue:216,239` 使用；运行期 `render.vue` 只渲染 `PageSchema`（`SchemaPage.vue` → `ProPage`，表单来自页面内嵌 `form`）；`GET /forms/by-code/{code}` 运行期无业务调用方。
- **影响**：低代码表单无法脱离列表页独立使用（如弹窗表单、流程任务表单、自定义门户表单）；表单与页面元数据两套能力割裂，表单发布后除设计器外无消费方。
- **整改方向**：见批次 C（C3）：新增 `FormRuntime`（按 `formCode` 加载已发布表单 Schema 渲染、校验、提交），供页面/流程/外部嵌入复用。

### LC-10 [P2] 设计器覆盖不足：物料不全、无拖拽/撤销重做、页面设计器缺 `formCode` 选择

- **标准**：D1 可视化设计 / 易用性与完整性。
- **证据**：
  - `designer-model.ts:22-32` `FIELD_PALETTE` 仅 9 个控件；`FieldControl` 共 12 个（`schema.ts:17-29`），缺 `nullable-number`、`file-upload`、`custom`。
  - 表单设计器字段仅支持「上移/下移/删除」（`form-designer/index.vue:87-91`），无拖拽、撤销/重做、复制粘贴、栅格/分栏布局、字段分组。
  - 页面设计器顶部表单（`page-designer/index.vue:49-68`）无 `formCode` 选择控件；仅能在高级 JSON 中手写并原样保留（`:379`）。
  - 页面设计器无列/搜索/行操作/工具栏的拖拽排序（仅上移下移/删除）。
- **影响**：复杂表单/页面只能退回手写 JSON；`nullable-number`、`file-upload`、自定义控件无法在设计器中创建；页面无法关联已发布表单，削弱「表单复用」这一低代码核心价值。
- **整改方向**：见批次 A（A6 补物料与 `formCode` 选择）与批次 C（C4 拖拽、撤销重做、布局与分组）。

### LC-11 [P2] 已发布页面与菜单/权限体系割裂

- **标准**：D7/D8 菜单、权限与导航统一治理。
- **证据**：已发布页面通过 `GET /pages/published` 由前端动态追加路由（`dynamic.ts:117-149, 158-183`），`PublishedPageDTO.java` 仅 `code/name/routePath/icon/perms`，无排序、目录、可见性、类型；不走 `sys_menu`，无租户菜单配置；`perms` 不是 `sys_permission` 注册码（见 LC-06）。
- **影响**：低代码页面无法纳入现有菜单树做目录分组、排序、显隐控制与按角色授权；与「菜单驱动 + 权限码」的后台体系形成两套导航，运营配置能力缺失。
- **整改方向**：见批次 B（B3）：发布页面可登记为 `sys_menu` 条目（类型/父级/排序/可见/权限码），或扩展 `PublishedPageDTO` 支持分组/排序；前端菜单与低代码路由统一生成。

### LC-12 [P2] 无发布缓存/版本头与低代码运行指标

- **标准**：D9 运维与体验 / 性能与可观测。
- **证据**：`render.vue:72-88` 每次进入按 `code` 请求完整 Schema；`PublishedPageDTO` 无版本号；无 ETag/Last-Modified/客户端缓存；无低代码发布次数、渲染失败、数据源调用耗时等指标。
- **影响**：高并发下每次页面进入都回源；发布后无法基于版本判断客户端缓存失效；平台运营缺少可观测数据。
- **整改方向**：见批次 B（B4）与批次 E（E1）：发布版本号/ETag、短期缓存；发布与运行指标接入现有监控。

### LC-13 [P2] 不支持国际化（i18n）

- **标准**：D9 体验 / 多语言（面向多租户/多地区后台的基本能力）。
- **证据**：Schema 中 `title`/`label`/`placeholder`/`messages`/`options.label` 均为单语字符串（`SchemaJsonValidator.java:115-180`；`schemaParser.ts` 同）；前后端无 `labelKey`/多语言映射解析。
- **影响**：多语言租户无法复用同一页面/表单 Schema，只能复制多份，违背低代码「一次配置多端复用」。
- **整改方向**：见批次 C（C5）：支持 `labelKey`/`titleKey` 等 i18n 键（可选回退原文），运行期按当前语言解析；设计器提供键/文案双模式。

### LC-14 [P3] 已发布清单先全量查询再内存租户过滤

- **证据**：`PageSchemaRepositoryImpl.java:92-98` 仅按 `status=1` 查询；`PageSchemaService.java:277-285` 再在内存 `filter(tenant)`；`FormSchemaService.java:275-283` 同模式。
- **影响**：依赖内存过滤兜底，数据量大时全表扫描与内存占用上升，与「租户条件尽量下推数据库」的口径不一致。
- **整改方向**：见批次 B（B4）：仓储查询增加显式租户条件。

### LC-15 [P3] 页面无业务版本号，发布摘要无版本/排序字段

- **证据**：`PageSchemaEntity.java:30-95` 无 `version`；`FormSchemaEntity.java:53-54` 有 `version`；`PublishedPageDTO.java` 仅 5 个字段。
- **影响**：页面发布版本不可见，无法支撑缓存失效、灰度与回滚标识。
- **整改方向**：见批次 B（B1）：发布快照统一携带递增版本号，摘要返回版本。

### LC-16 [P3] 自定义控件未注册时仅在渲染期告警，缺少设计期/发布期校验

- **证据**：`ProForm.vue:60-76` 未注册 `customRender` 渲染告警；`SchemaJsonValidator.java:521-525` 只校验 `customRender` 为非空字符串；无后端物料注册表，前端 `custom-fields.ts` 注册表为运行期内存态。
- **影响**：发布前无法发现引用了未注册物料，发布后才在页面显示「未注册」告警。
- **整改方向**：见批次 C（C4）：物料注册中心 + 发布前校验物料键存在。

### LC-17 [P3] 测试边界：E2E 全部 route mock，双端 Schema 校验器无共享契约夹具

- **证据**：`apex-admin-web/e2e/lowcode.spec.ts:176-206` 等使用 `page.route` 拦截低代码接口；后端 `SchemaJsonValidator` 与前端 `schemaParser` 各自实现一套白名单（`SchemaJsonValidator.java:38-210` vs `schemaParser.ts:124-210`），无共享用例集。
- **影响**：真实后端联调链路（发布→动态路由→数据源 CRUD→权限）未被自动化验证；双端校验规则可能漂移，出现「后端能保存、前端解析失败」或反之。
- **整改方向**：见批次 A（A5）与批次 E（E2）：共享 Schema 契约夹具；真实后端低代码全栈 E2E 纳入发布前验证。

## 5. 能力欠缺项（低代码平台缺失功能）

> 下列为「尚未建设」的平台能力，按对生产级低代码平台的重要性排序；具体设计与实施步骤见整改方案对应批次。

| 编号 | 欠缺能力 | 现状证据 | 标准要求 | 优先级 |
| --- | --- | --- | --- | --- |
| LC-M1 | **数据建模与动态数据**：业务对象/字段/关系/字典设计器，DDL 生成与变更，通用数据 CRUD API 或代码生成闭环 | 仅有表单/页面 UI Schema；`apex-generator` 为离线 CLI（`apex-tools-parent/apex-generator/.../GeneratorCli.java`，读取 JSON 定义输出源码），未与低代码元数据打通；无数据模型表与接口 | D2 数据建模与存储 | P1（完整平台）/ P2（MVP） |
| LC-M2 | **可视化流程编排设计器**：节点/连线拖拽、节点配置、条件分支、审批人配置、表单绑定、校验发布 | 工作流定义页仅「DAG JSON」文本框（`views/workflow/definition/index.vue:97-105`）；后端已有 DAG 校验接口 | D5 流程编排 | P1 |
| LC-M3 | **事件/动作编排引擎**：页面/字段/按钮事件 → 调用 API、打开表单/弹窗、跳转路由、启动流程、消息提示、二次确认 | 仅内置 CRUD；自定义动作运行期无效（LC-03） | D4 运行期引擎 | P1 |
| LC-M4 | **表达式/公式/联动引擎**：字段显隐/必填/禁用/默认值联动、计算字段、跨字段校验、安全表达式沙箱 | `visibleWhen` 仅 `always/status-on/status-off`（`SchemaJsonValidator.java:85`）；无字段级联动与公式 | D4 运行期引擎 | P1 |
| LC-M5 | **数据源与连接器体系**：数据源注册、接口目录与权限、字典/远程选项、响应字段映射、分页/查询参数映射、认证与密钥托管 | `dataSource` 仅同源 REST 6 操作（`PageDataSource`/`SchemaJsonValidator.java:185-197`）；`options` 仅静态数组；无字典服务 | D6 集成与扩展 | P1 |
| LC-M6 | **物料/组件市场与扩展 SDK**：物料注册中心（分类、属性 Schema、图标、版本）、自定义组件接入规范、模板库、主题 | 前端 `custom-fields.ts` 仅内存注册表；后端白名单硬编码；无物料元数据与市场 | D6 集成与扩展 | P2 |
| LC-M7 | **生命周期治理套件**：发布快照/版本历史、差异对比、回滚、灰度/定时发布、导入导出、跨环境迁移（dev→test→prod）、发布审批 | 单记录 `status` 位（LC-05）；无相关表/接口/页面 | D7 生命周期与治理 | P1 |
| LC-M8 | **模板/应用资产库与克隆**：页面/表单模板、应用模板、复制为新页面/表单 | 无；仅有构建期 TS 示例 `src/components/pro/samples/*.schema.ts` | D7 资产复用 | P2 |
| LC-M9 | **离线/在线代码生成闭环**：从表单/页面/数据模型元数据生成后端 DDD 代码与前端页面，支持预览、增量合并 | `apex-generator` 需手写 JSON 定义，独立运行，未消费低代码元数据 | D2 代码生成 | P2 |
| LC-M10 | **多端/响应式与国际化**：移动端/窄屏布局、主题、i18n | 仅 PC 管理端；单语文案（LC-13） | D9 体验 | P2 |
| LC-M11 | **运行期可观测与治理指标**：发布/下线统计、渲染错误率、数据源调用成功率/耗时、Schema 使用排行 | 无 | D9 运维 | P2 |
| LC-M12 | **AI 辅助生成（可选）**：自然语言生成表单/页面/流程草案并进入设计器 | 无 | 差异化能力 | P3 |

## 6. 优先级汇总与建议路线

| 优先级 | 项 | 说明 |
| --- | --- | --- |
| **立即（批次 A）** | LC-01、LC-02、LC-03、LC-04（后端/前端接口打通）、LC-06、LC-07、LC-08、LC-10（物料/`formCode` 选择）、LC-17（契约夹具） | 修复已实现部分的缺陷与安全风险，成本低、收益高 |
| **短期（批次 B）** | LC-05、LC-06 余项、LC-11、LC-12、LC-14、LC-15、LC-M7 | 发布快照/版本/回滚、权限与菜单统一、缓存与版本头 |
| **中期（批次 C）** | LC-03 完整动作编排、LC-04 完整流程表单、LC-09、LC-13、LC-M2、LC-M3、LC-M4、LC-M5、LC-M6、LC-M10 | 补齐运行期引擎、流程设计器与扩展体系 |
| **中长期（批次 D）** | LC-M1、LC-M8、LC-M9 | 数据建模、动态数据/代码生成闭环、资产库 |
| **持续（批次 E）** | LC-M11、LC-M12、真实全栈 E2E、性能与安全基线 | 运营与质量提升 |

## 7. 验证与未验证项

- **已验证**：本报告全部结论来自对两仓源码、配置、迁移脚本、测试与文档的静态阅读与检索（含精确文件路径与行号）。
- **未验证**：未运行后端 `mvnd verify`、前端 `vitest`/`playwright`/`build`，未启动真实服务栈验证发布→动态路由→数据源 CRUD 全链路；运行期行为结论基于代码路径分析。
- **待确认事项**：
  1. 是否按整改方案批次 A→E 顺序执行，或优先其中某些批次（如仅做 A+B 缺陷与治理，数据建模/流程设计器另行立项）；
  2. 数据建模（LC-M1）与流程设计器（LC-M2）的投入较大，需确认产品定位（「低代码 1.0 页面/表单平台」还是「完整低代码平台」）；
  3. 批次 D/E 是否纳入本期。

## 8. 结论

- 当前两仓已具备低代码平台**最小闭环**：元数据管理、可视化表单/页面设计器、发布/下线、动态路由与声明式 CRUD 渲染，工程规范与租户安全基础较好。
- 但按低代码平台标准衡量，**不符合项 17 项（P1 6 项、P2 7 项、P3 4 项）**、**能力欠缺 12 项**，其中 P1 缺陷会导致越权风险、运行期动作失效、流程表单闭环断裂与发布不可回滚，建议**优先完成批次 A 与批次 B**，再按产品定位推进批次 C/D。
- 所有整改动作以 [2026-12-25 低代码平台评审整改方案](../plans/2026-12-25-lowcode-platform-remediation-plan.md) 为准，**待业主确认后执行**。
