# 低代码平台能力补齐与 DDD 中台收口实施计划

## 一、结论摘要（现状评估）

| 维度 | 现状 | 判定 |
| --- | --- | --- |
| 后端中台架构 | 7 个业务库 + 8 个标准运行模块 + 可选模块，网关路由、Nacos、多租户行级隔离、能力目录/套餐/开放应用 | 已达标 |
| 后端 DDD 架构 | ADR-002 方案乙完成：六域协议层迁入业务库 `interfaces`，四层结构 + ArchUnit（`LayeringArchTest`、`ContextBoundaryArchTest`、`NoAutowiredArchTest`） | 基本达标；`knowledge` 缺 `interfaces-enabled` 开关与组件入口（登记差异，非本轮重点） |
| 后端代码生成 | 生成器 v2.0.0 为**离线 CLI**（`apex-generator`）+ system 管理域（GenConfig/GenTask/GenArtifact），产物为源码文件 | 未形成运行期低代码闭环 |
| 后端低代码运行期元数据 | 无表单元数据、无页面元数据、无动态 schema 下发；工作流定义仅有 `dagJson`，无表单绑定 | **缺口** |
| 前端 `apex-admin-web` | 中台后台骨架完整（动态菜单路由、权限码、ProPage/ProForm/ProTable/ProSearch 构建期 TS schema 渲染器、生成器向导） | 未形成低代码平台 |
| 前端低代码设计器 | 无可视化表单设计器/页面设计器，无可消费后端 JSON schema 的运行期渲染器；`ProPage.vue` 注释已预留"后续 W6 由生成器产出" | **缺口** |
| 配套文档/脚本/测试 | 已有治理脚本、基线、任务大盘、记忆台账体系 | 需随新能力同步 |

本轮按业主裁决落地：**运行期表单/页面元数据 + 可视化设计器**，前端**自研扩建 ProPage/SchemaRenderer（不引入 @form-create）**。

## 二、总体设计

### 2.1 后端（apex-scaffold / `apex-components-parent/apex-system`）

低代码元数据归属 system 限界上下文（与菜单/权限/生成器同域，租户隔离与 RBAC 复用现有设施），严格 DDD 四层：

- **Domain**：`com.apex.scaffold.domain.model.lowcode`
  - `FormSchemaEntity extends BaseEntity`：`code`（全局唯一，租户内）、`name`、`schemaJson`、`version`（不可变递增）、`status`（0 草稿 / 1 已发布）、`description`。
  - `PageSchemaEntity extends BaseEntity`：`code`、`name`、`routePath`、`icon`、`perms`、`schemaJson`（引用 `formCode`、columns/search/rowActions/toolbar）、`status`、`description`。
  - 领域端口：`FormSchemaRepository`、`PageSchemaRepository`（`findByCode`、`findPublished`、分页、保存、删除、发布状态流转）。
  - 领域规则：schema JSON 必须合法且通过结构校验（仅允许可序列化子集：不允许函数，`visibleWhen` 值限定 `always|status-on|status-off`；`control` 限定现有 `FieldControl` 枚举）；已发布 schema 不可物理删除，只能下线（status=0）。
- **Infrastructure**：`...infrastructure.persistence.{po,mapper,repository}`
  - `FormSchemaPO`/`PageSchemaPO`（MyBatis-Plus 注解，字段含 `tenant_id` 走既有租户拦截器）、`FormSchemaMapper`/`PageSchemaMapper extends BaseMapper`、`FormSchemaRepositoryImpl`/`PageSchemaRepositoryImpl`。沿用 `GenConfigPO/Mapper/Impl` 现有写法。
- **Application**：`...application.service.lowcode`
  - `FormSchemaService`、`PageSchemaService`（CRUD、发布/下线、按 code 查询、已发布清单）；DTO 用 Lombok + `@Schema`；MapStruct Assembler 做 Entity↔VO/DTO（禁 `BeanUtils`）。
  - 保存前调用 schema 校验器（`SchemaJsonValidator`，Jackson 解析 + 白名单结构校验），非法返回 `BusinessException`。
- **Interfaces**：`...interfaces.router.LowCodeRouter` + `...interfaces.handler.{FormSchemaHandler,PageSchemaHandler}`
  - `@Configuration` + `@RouterOperations`（`SpringdocRouteBuilder.route()`），Handler 带 `@Tag`/`@Operation`/`@RequirePermission`，路径前缀 `/admin-api/v1/lowcode`：
    - `GET/POST /forms`、`GET/PUT/DELETE /forms/{id}`、`POST /forms/{id}/publish`、`POST /forms/{id}/unpublish`
    - `GET/POST /pages`、`GET/PUT/DELETE /pages/{id}`、`POST /pages/{id}/publish`、`POST /pages/{id}/unpublish`
    - 运行期只读：`GET /forms/by-code/{code}`、`GET /pages/by-code/{code}`、`GET /pages/published`（返回已发布页面清单：code/name/routePath/icon/perms）
  - 权限码：`lowcode:form:{read,create,update,delete,publish}`、`lowcode:page:{read,create,update,delete,publish}`。
  - 路由列表自动纳入现有 OpenAPI 覆盖测试（`RouterOpenApiCoverageTest` 等），不新增例外。
- **Flyway**（MySQL + PostgreSQL 成对）：
  - `apex-components-parent/apex-system/src/main/resources/db/migration/{mysql,postgresql}/V93__create_lowcode_form_and_page_schema.sql`：建 `lowcode_form_schema`、`lowcode_page_schema` 两表（含 `tenant_id`、`version` 乐观锁、`deleted` 逻辑删除、唯一索引 `(tenant_id, code, deleted)`；PG 用 `TIMESTAMP`、MySQL 用 `DATETIME`）。
  - `V94__register_lowcode_menus_and_permissions.sql`：参照 `V91__register_knowledge_menus.sql` 模板——`sys_permission` 按 code 防重插入 10 个权限码；`sys_menu` 新增「低代码平台」目录 + 表单管理 / 页面管理 / 表单设计器 / 页面设计器菜单；`sys_role_permission` 绑定管理员角色；按 V91 做法同步租户套餐/能力特性登记；菜单 ID 取当前空闲段（实施时先核对两库最大 ID 与 `贪免冲突`，预留注释写入脚本头）。MySQL 使用 `ON DUPLICATE KEY UPDATE`，PG 使用 `ON CONFLICT`。
- **工作流表单绑定**（`apex-components-parent/apex-workflow` + `apex-services-bom/apex-workflow-service` 迁移）：
  - `WorkflowDefinition` 增加 `formCode`（可空）；对应 PO/JdbcTemplate 映射、创建/更新/详情 DTO、`@Schema`、校验（创建时若提供 `formCode` 需存在且已发布——通过应用层端口调用 system？跨库禁止直接依赖：改为弱校验，仅存字符串，由前端/合同保持，避免跨域耦合）。迁移 `apex-services-bom/apex-workflow-service/src/main/resources/db/migration/{mysql,postgresql}/V7__add_workflow_definition_form_code.sql`。
  - 审批/流程启动载荷可带 `formData`，不改既有合约。

### 2.2 前端（apex-admin-web，自研扩建）

- **类型与序列化层** `src/components/pro/schema.ts` 增补：
  - `FormSchemaJson` / `PageSchemaJson`（与后端 JSON 一一对应的纯数据契约）及 `deserializeFormSchema(json)`、`deserializePageSchema(json)`，把字符串型 `visibleWhen`/`validator` 映射回 `RenderableSchema`；非法结构 fail-loud 抛出并附字段路径。保持现有 `PageSchema` 构建期用法零破坏。
- **运行期渲染器**：
  - 复用 `ProPage`/`ProForm`/`ProTable`/`ProSearch` + `useCrudPage`，新增薄封装 `src/components/pro/SchemaPage.vue`：接收 `PageSchemaJson`，反序列化后渲染，并支持 `preview` 模式（不下发请求）。
- **API 层** `src/api/lowcode.ts`：表单/页面 CRUD、发布/下线、`getFormByCode`、`getPageByCode`、`listPublishedPages`，类型完整、JSDoc 与现有 `src/api/generator.ts` 风格一致。
- **动态路由** `src/router/dynamic.ts`：
  - `buildDynamicRoutes` 并行拉取菜单树与已发布低代码页面清单，为每个页面按 `routePath` 注册路由（component 统一指向 `src/views/lowcode/render.vue`，通过 route meta 带 `pageCode`），权限 meta 用页面 `perms`；失败不阻断菜单路由。
  - `VIEW_REGISTRY` 补 `lowcode/form/index`、`lowcode/page/index`、`lowcode/form-designer/index`、`lowcode/page-designer/index`，并运行 `node scripts/build/gen-view-registry.mjs` 同步脚本产物与 `check:registry`。
- **页面**：
  - `src/views/lowcode/form/index.vue`：表单 schema 列表（ProPage：新增/编辑/发布/下线/删除/进入设计器）。
  - `src/views/lowcode/page/index.vue`：页面 schema 列表（同上，可进入页面设计器）。
  - `src/views/lowcode/form-designer/index.vue`：表单设计器（左侧控件物料：input/textarea/number/select/switch/date/datetime/tree-select；中间字段属性面板：prop/label/control/required/rules/options/defaultValue；右侧实时预览 ProForm；保存/发布调用 API）。
  - `src/views/lowcode/page-designer/index.vue`：页面设计器（列定义、搜索项、表单字段、行操作、工具栏按钮、关联表单 code 的选择；右侧实时预览 `SchemaPage`）。
  - `src/views/lowcode/render.vue`：运行期页面容器（按 route meta `pageCode` 拉取并渲染 `SchemaPage`，加载失败展示错误态）。
- **配置与常量**：`src/constants/permissions.ts` 增补 `lowcode:*` 权限码；`config/architecture-baseline.json` 增加低代码路由/视图基线并以 `scripts/governance/check-arch-baseline.sh` 校验通过。
- **脚本**：若 `gen-schema-sample.mjs` 需扩展则同步；否则仅追加低代码检查到既有前端治理脚本（不新增无关脚本）。

### 2.3 文档、任务盘、记忆台账

后端 `docs/`：
- 新增 `docs/specs/2026-12-18-lowcode-platform-runtime-metadata.md`：评估结论 + 运行期元数据/设计器方案、接口契约、DDD 分层与租户/权限说明。
- 新增 `docs/records/2026-12-18-lowcode-platform-delivery.md`：改动清单、提交、验证命令与原始结果、测试报告摘要、回滚方式。
- 新增 `docs/reviews/2026-12-18-lowcode-platform-r5-review.md`：按 R5 角色复核（自查声明为待独立复核项，不伪造独立复核）。
- 更新 `docs/tasks/project-tasks.md`：登记 BE-114（P1 低代码运行期元数据 + 设计器后端）与评估结论；更新 `docs/README.md`、`docs/specs/README.md`、`docs/records/README.md`、`docs/reviews/README.md` 索引。
- 追加 `docs/reference/ai-knowledge/07-change-memory.md` 条目。
- 不新增图表，规避图表基线（SVG 271 / MMD 92）变更。

前端 `docs/`：
- 新增 `docs/specs/2026-12-18-lowcode-designer-and-renderer.md`、`docs/records/2026-12-18-lowcode-designer-delivery.md`（含测试报告摘要），更新 `docs/README.md` 与 `docs/tasks/project-tasks.md`（FE-038）。

### 2.4 测试与测试报告

后端（新建测试，遵循无 `@Autowired`、Lombok、Javadoc 规范）：
- `apex-components-parent/apex-system/src/test/java/.../domain/model/lowcode/SchemaJsonValidatorTest.java`：合法/非法 schema、函数注入拒绝、枚举校验。
- `.../application/service/lowcode/FormSchemaServiceTest.java`、`PageSchemaServiceTest.java`：Mockito 单测（CRUD、发布状态流转、已发布清单过滤、租户不越权）。
- `.../interfaces/handler/FormSchemaHandlerTest.java`、`PageSchemaHandlerTest.java`（WebTestClient/StepVerifier 风格与现有 Handler 测试一致）。
- 迁移版本一致性测试自动覆盖 V93/V94 两库配对；运行 `mvnd -T4 -B -pl :apex-system -am test`，再运行受影响模块 `mvnd -T4 -B -pl :apex-system,:apex-workflow,:apex-system-service,:apex-workflow-service -am verify`（含 spotless/PMD/ArchUnit/JaCoCo），结果写入交付记录与记忆台账。
- 工作流 `formCode` 增补相应持久化/服务测试。

前端：
- Vitest：`src/components/pro/__tests__/schema-deserialize.spec.ts`、`src/api/lowcode.test.ts`、`src/views/lowcode/__tests__/form-designer.spec.ts`、`page-designer.spec.ts`、`render.spec.ts`、扩充 `src/router/__tests__/dynamic.spec.ts`（已发布页面路由注册）。
- Playwright：`e2e/lowcode.spec.ts`（设计器→保存→发布→渲染链路；若依赖后端栈不可用，改用 route mock，并在记录中标注真实栈未验证）。
- 执行 `npm run test:report`（产出 `reports/unit/*`）、`npm run build`（vue-tsc + vite）、`npm run check:registry`、相关治理脚本；结果写入前端交付记录并引用 `reports/unit/test-results.json`。

### 2.5 脚本与门禁

- 后端：`bash scripts/governance/verify-docs.sh`、`bash scripts/governance/audit-backend-rules.sh`、`bash scripts/governance/check-memory-sync.sh` 均需通过（按既定默认警告/`--strict` 口径记录）。
- 前端：`scripts/governance/verify-docs.sh`、`check-doc-layout.sh`、`check-arch-baseline.sh`、`audit-frontend-rules.sh`、`npm run check:comments` 通过；如新增检查项只扩展既有脚本。

## 三、执行顺序

1. 后端：V93/V94 迁移（MySQL+PG）→ domain → infrastructure → application → interfaces → workflow `formCode` → 单测/架构测试。
2. 后端构建：`source scripts/build/init-build-env.sh`（或 `sdk env`，JDK 21.0.13.0+9-tem + mvnd）→ 受影响模块 `test` → `verify`（含 spotless apply 检查、PMD、ArchUnit、JaCoCo）。
3. 后端文档/任务盘/记忆台账 + 治理脚本校验，输出评估与测试报告。
4. 前端：schema 序列化契约 → API → SchemaPage/render → 设计器四页 → 动态路由与 VIEW_REGISTRY → 权限常量/基线 → Vitest/Playwright → `test:report`/`build`/治理脚本。
5. 前端文档/任务盘/记录。
6. 双仓最终汇总：评估结论表、改动清单、真实命令输出、未验证项（真实容器全栈联调、Playwright 真实后端链路如环境不可用）与回滚方式。

## 四、假设与决策

- 低代码元数据归属 system 业务库（与菜单/权限/生成器一致），不新建模块、不改根 POM 模块清单。
- 前端不引入第三方低代码引擎，基于既有 Pro* 组件自研。
- 工作流仅新增可空 `formCode`，不做跨域强校验，避免 system/workflow 直接耦合。
- 不新增图表资产；不修改历史迁移；不做跨 AI 私有目录改动。
- 前后端各自在自己的仓库提交（不主动推送），提交信息带 `memory:` 标记并先登记任务与台账。
- 截止当前版本评估结论：中台与 DDD 骨架已达成；低代码平台运行期能力与设计器缺失，由本计划补齐。

## 五、验证清单

- [x] 后端 migration `{mysql,postgresql}` V93/V94 配对、`FlywayMigrationVersionTest` 通过（迁移清单见[交付记录](../records/2026-12-18-lowcode-platform-delivery.md) §2.1；全量 verify 见 §3.1）
- [x] 新增 Handler 纳入 OpenAPI 覆盖测试，`@RequirePermission` 权限码与 SQL 种子一致（`LowCodeRouter` `@RouterOperations` 17 端点全覆盖见交付记录 §2.1，权限码保护见 §4，R5 勾选 B8 见[复核记录](../reviews/2026-12-18-lowcode-platform-r5-review.md) §2.2）
- [x] `mvnd -T4 -B -pl :apex-system,:apex-workflow,:apex-system-service,:apex-workflow-service -am verify` BUILD SUCCESS，Failures 0 / Errors 0（含全量 `clean verify` 7049/0/0/34，见交付记录 §3.1）
- [x] `verify-docs.sh`、`audit-backend-rules.sh`、`check-memory-sync.sh` 通过并留痕（证据见交付记录 §3.2）
- [x] 前端 `npm run test:report` 全绿、`npm run build` 通过、`check:registry`/`check-arch-baseline.sh`/`verify-docs.sh` 通过（证据见 `apex-admin-web/docs/records/2026-12-18-lowcode-designer-delivery.md` §8：单测 86/776、E2E 29/29、治理脚本全 0）
- [x] 交付记录含真实命令、原始结果摘要、测试报告、未验证项与回滚方式（后端见[交付记录](../records/2026-12-18-lowcode-platform-delivery.md) §3/§5/§7；前端见 `apex-admin-web/docs/records/2026-12-18-lowcode-designer-delivery.md` §5/§7）

> 复核（2026-12-19）：以上 6 项已全部满足；BE-114 与 FE-038 均已由 R0 关闭（两仓均未 push）。
