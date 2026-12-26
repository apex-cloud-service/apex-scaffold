# 多租户中台、DDD、低代码与交付规范评审及整改计划

- 日期：2026-12-19
- 范围：后端 `apex-scaffold`（`dev`）、前端 `apex-admin-web`（`dev`）
- 性质：Plan Mode 只读评审结论 + 执行计划；执行前未改动任何业务代码或配置
- 评审依据：`AGENTS.md` 第 0 章、附录 A、`docs/specs/project-governance.md`、`docs/08-project-management/DOCS_STRUCTURE_STANDARD.md`、`docs/08-project-management/delivery*`、`apex-admin-web/docs/07-commercial/delivery*`、`apex-admin-web/reports/README.md`

## 1. 评审结论（现状）

| 维度 | 判定 | 已确认的结论与证据 | 未达标项 / 风险 |
| --- | --- | --- | --- |
| 多租户中台架构 | **基本实现，需收口默认值与一致性** | `TenantContext` 提供 ThreadLocal + Reactor Context + `Schedulers.onScheduleHook` 传播；`DefaultTenantLineHandler` 缺失租户时 fail-closed；`MybatisPlusConfig` 注册 `TenantLineInnerInterceptor`；`TenantGuard`、租户化缓存键/配额/套餐/RBAC 已落地；`TenantIsolationArchTest` 禁 `@InterceptorIgnore`；`DeviceCommandTimeoutScanner` 按租户逐个扫描并有租户测试；系统/文件/集成/知识库等配置多档启用 | 1）`MybatisPlusConfig` 的 `@Value("${apex.tenant.enabled:false}")` 是字段注入且回落为 `false`，漏配即静默关闭隔离，与 `AGENTS.md` “默认开启，basic 除外”不一致；2）`docs/reference/ai-knowledge/02-*.md` 与 `AGENTS.md`/`application.yml` 对缺省值表述矛盾；3）低代码 `FormSchemaService/PageSchemaService.list` 仍先查后按租户过滤并回算 total，分页总数在同页跨租户时可能错误；4）office 采用仓储显式租户条件而非共享拦截器，但 `application.yml` 与架构文档未清楚标注该例外 |
| DDD 设计与开发 | **战略/分层基本达标，护栏与局部实现待补** | 七个业务库有明确限界上下文与 `interfaces/application/domain/infrastructure` 四层；ADR-002 方案乙已将协议层迁入业务库；`LayeringArchTest`（system）、`KnowledgeLayeringArchTest`（knowledge）、`ContextBoundaryArchTest`（跨上下文 import）生效；生产代码无 `@Controller`、无真实 `@Autowired`、无 `BeanUtils`、无 `LoggerFactory` | 1）分层 ArchUnit 只覆盖 `apex-system` 与 `apex-knowledge`，auth/workflow/file/office/integration 缺少自身四层依赖守卫；2）`MybatisPlusConfig` 使用全限定 `@org.springframework...Value` 字段注入，绕过了 `NoAutowiredArchTest` 的 `@Value` 检查，违反红线 B3；3）`SystemMessageHandler`（interfaces 层）直接注入 `SystemMessageRepository` 并编排查询/未读处理，协议层越过应用服务；4）战术 DDD 仍以贫血实体/CRUD 服务为主（如 system 的 110 个 `*Entity` 中大量仅 `@Data`），不宣称全仓已达到富领域模型标准；5）`apex-system` 四层合一巨库属已裁决维持现状（C4/D07），本轮不改协议层归属 |
| 前端低代码能力 | **尚未达到低代码平台交付门槛** | 后端 BE-114 已有表单/页面 Schema 17 个端点、V93/V94、工作流 `formCode`；前端 FE-038 已有 17 个 API 函数、列表页、`SchemaPage`、动态路由注册和发布页面加载；单测 86 文件/776 用例、E2E 10 spec/29 用例 | 1）“设计器”实际是 `schemaJson` 多行文本框 + 预览，无物料面板、字段/列/搜索/操作可视化编排、属性面板与排序删除；2）`SchemaPage` 强制 `api = {}`，`render.vue` 固定 `preview`，运行期只能只读预览，无法加载真实业务数据或执行新增/编辑/删除；3）后端 `SchemaJsonValidator` 白名单不允许 `dataSource`，运行期无数据源契约；4）动态路由把 `perms` 写入 meta，但 `router.beforeEach` 未做路由级权限判定，直达 URL 可绕过菜单可见性；5）E2E 全部 mock，真实后端/租户/权限链路未验证 |
| 交付文档/脚本/配置/测试/报告 | **治理骨架完整，时效性与一致性不足** | `docs/` 六标准目录、治理脚本、任务盘、记录/评审/台账、交付文档九篇、发布校验脚本、`.env.example` 模板、前端 `reports/` 白名单与归一化脚本均已建立；工作区无真实 `.env`/私钥入库 | 1）后端 `docs/08-project-management/delivery*.md` 仍标注 2026-12-05、基线 `4469936e`、迁移 V92 等，未反映后续 V94/workflow V7、最新模块/测试数量与低代码能力；2）`docs/06-testing` 最新完整验证报告仍是 2026-12-03，缺少 2026-12-18/19 BE-114 全量 7049 用例与当前门禁的正式报告；3）前端 `docs/delivery/deliverables.md` 仍写 65 页面、71 测试文件/610 用例、9 spec/21 用例、1.3.0 基线，落后于 FE-038 的 70 页面、86 文件/776 用例、10 spec/29 用例；4）多租户默认值、office 租户例外、DDD 护栏覆盖范围在 AGENTS/配置/运维文档间口径不统一；5）部分治理脚本未覆盖 `@Value` 字段注入旁路；6）工作区已有未提交改动（后端日报/ai-knowledge 快照、前端 MEMORY-CARD/ai-knowledge 快照）不得覆盖或混入本次提交 |

> 结论口径：多租户与 DDD 属于“骨架已成立、按标准补齐硬约束”；低代码属于“仅完成最小元数据闭环、需补齐平台级能力”；交付属于“规范已建、需按当前基线刷新证据与文档”。

## 2. 整改目标与验收标准

1. **多租户收口**：缺省未配置 `apex.tenant.enabled` 时按开启处理；basic 档保持显式关闭；standard/enterprise 的持久化服务实际开启；office 显式租户口径在配置/文档/测试中明确；低代码列表租户条件下推到查询，total 按租户结果返回；不再出现字段注入旁路。
2. **DDD 护栏**：七个业务库均受四层依赖守卫约束，违规为 0；协议层 Handler 不直接编排仓储/领域服务；既有查询服务只读例外与 `apex-system` 四层合一巨库维持登记、不扩大例外。
3. **低代码达标**：用户不使用手写 JSON 即可完成表单/页面设计、保存、发布；运行期页面可按白名单内 `dataSource` 加载真实数据并执行配置的 CRUD；页面权限在路由层生效；预览不发起请求；前端/后端契约、单测与 E2E 覆盖。
4. **交付达标**：前后端交付文档与当前基线/测试结果一致；新增当前全量验证报告；测试报告、治理脚本、配置模板与索引同步；`verify-docs.sh --strict` 等治理门禁 0 项；未验证的真实环境项如实登记，不虚关。
5. **过程达标**：先登记任务卡与租约；一类改动一次提交；提交带 `memory:` 标记并更新变更台账；不推送、不 `reset --hard`、不 `push -f`、不修改历史迁移/图表；完成后由独立 R5 复核并留痕。

## 3. 执行阶段与具体改动

### 阶段 0：基线复核与任务登记

- 在 `docs/tasks/project-tasks.md` 登记本次任务（建议拆分为后端 BE-115、前端 FE-039；如编号已被占用则按任务盘实际续号），记录执行者、写入范围、禁止触碰、验收命令与租约。
- 只读复核当前工作区 diff，确认以下未提交文件保持原样、不纳入本次提交：后端 `MEMORY-CARD.md`、`docs/08-project-management/periodic-reports/daily/README.md`、`docs/reference/ai-knowledge*`、未跟踪日报；前端 `MEMORY-CARD.md`、`docs/reference/ai-knowledge/01-current-state.md`、`03-contract-map.md`。
- 新建评审记录：
  - `docs/reviews/2026-12-19-platform-tenant-ddd-lowcode-delivery-review.md`（本文结论 + 实测命令证据 + 不整改项）
  - 前端 `docs/reviews/2026-12-19-delivery-and-lowcode-review.md`
- 执行阶段先跑基线门禁并保留输出：
  - 后端：`source scripts/build/init-build-env.sh && mvnd -T4 -B clean verify`、`bash scripts/governance/verify-docs.sh --strict`、`check-doc-layout.sh --strict`、`check-doc-refs.sh --strict`、`audit-backend-rules.sh --strict`、`git diff --check`
  - 前端：`npm run test:report`、`npm run build`、`npm run test:e2e`、`npm run check:registry`、`npm run check:comments`、`bash scripts/governance/verify-docs.sh --strict`、`check-doc-refs.sh --strict`、`check-arch-baseline.sh --strict`
- 将实际失败/差异并入对应阶段；不在阶段 0 修改业务代码。

### 阶段 1：后端多租户加固与 DDD 护栏（建议一个 `fix(system)` + 一个 `test(arch)`/`refactor(system)` 批次）

#### 1.1 多租户默认值、构造器注入与配置一致性

- 修改 `apex-shared-parent/apex-infrastructure-persistence/src/main/java/com/apex/scaffold/infrastructure/persistence/config/MybatisPlusConfig.java`：
  - 移除字段上的 `@Value` 与 `@RequiredArgsConstructor`；改为显式构造器注入：
    `MybatisPlusConfig(DatabaseProperties databaseProperties, @Value("${apex.tenant.enabled:true}") boolean tenantEnabled)`；
  - 未配置时默认 `true`（fail-closed 方向），basic 档必须继续在 `application-basic.yml` 显式 `apex.tenant.enabled: false`；
  - 更新类 Javadoc（不再写“仅 Enterprise 默认开启”）与启动日志，明确“开关关闭仅限显式配置”。
- 同步更新所有直接构造 `MybatisPlusConfig` 的测试与辅助代码：
  - `apex-shared-parent/apex-infrastructure-persistence/src/test/java/com/apex/scaffold/infrastructure/persistence/config/MybatisPlusConfigTest.java`（去掉反射写字段，直接构造 true/false）；
  - `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/infrastructure/persistence/repository/UserRepositoryTest.java`、`.../interfaces/aspect/DataScopeServiceTest.java`。
- 在持久化模块新增/扩展配置测试：断言未传属性时注册 `TenantLineInnerInterceptor`，显式 `false` 时不注册；保留 `DefaultTenantLineHandler` fail-closed 测试。
- 配置与文档口径统一：
  - `apex-components-parent/apex-system/src/main/resources/application-enterprise.yml` 注释改为“basic 显式关闭；standard/enterprise 默认开启”；
  - `apex-services-bom/apex-office-service/src/main/resources/application.yml` 增加注释：office 不注册共享租户拦截器，仓储存量查询以显式 `tenant_id/tenant_code` 条件隔离（见 `OfficeMybatisPlusConfig` 与 BE-104 规格）；
  - 更新 `docs/05-operations/configuration.md` 的 `apex.tenant.enabled` 行，列出 basic 例外与 office 显式租户例外；
  - 在 `AGENTS.md` §0.10（不修改冻结附录 A）或 `docs/02-architecture/context-map.md` 补充 office 例外说明；
  - `docs/reference/ai-knowledge/02-*.md` 当前存在他人未提交改动，**不直接覆写**；在评审记录中登记该口径差异，交由该文件维护任务/R0 后续同步。

#### 1.2 低代码列表租户条件下推

- 修改低代码仓储端口与实现，使分页查询在 SQL 层带 `tenant_id`，移除服务层“查后过滤 + 回算 total”：
  - `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/domain/repository/{FormSchemaRepository,PageSchemaRepository}.java`：`search` 增加显式 `tenantId` 参数（或新增 `searchByTenant`，保留旧签名仅内部使用则删除）；
  - `.../infrastructure/persistence/repository/{FormSchemaRepositoryImpl,PageSchemaRepositoryImpl}.java`：查询 wrapper 显式 `.eq(tenantId)`，分页 count 与列表使用同一租户条件；
  - `.../application/service/lowcode/{FormSchemaService,PageSchemaService}.java`：从 `TenantContext.currentTenantIdReactive()` 取租户后调用仓储，直接使用分页结果 total；
  - 更新 `FormSchemaServiceTest`、`PageSchemaServiceTest`（Mockito 断言传入租户、跨租户记录不会计入 total；现有 `list_*` 用例改成新契约）。
- 不改表结构、不新增 Flyway 迁移、不改 17 个低代码端点路径。

#### 1.3 编码红线与 DDD 守卫补齐

- 强化 `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/arch/NoAutowiredArchTest.java`：
  - 将全限定 `@org.springframework.beans.factory.annotation.Value` 与 `@Value` 一并纳入字段级 `@Value` 判定，阻止当前旁路；
  - 检查 `scripts/governance/audit-backend-rules.sh` 是否同步增加字段级 `@Value`/全限定 `@Autowired` 检查，若脚本缺项则补充并以 `--strict` 验证。
- 修复 `SystemMessageHandler` 的协议层越界：
  - 新增 `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/service/SystemMessageApplicationService.java`，承接当前用户校验、分页/未读数/已读/全部已读用例编排（调用 `SystemMessageRepository`、`UserService`、`MessageUtils`）；
  - `.../interfaces/handler/SystemMessageHandler.java` 只保留参数解析/认证上下文提取与响应映射，构造器改为注入应用服务；
  - 同步修改 `SystemMessageHandlerTest`、`OrgUserResolveAdapterTest` 等直接构造用例。
- 扩展所有业务库的 DDD 分层守卫：
  - 在 `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/arch/ContextBoundaryArchTest.java` 增加源码级分层检查，或在同包新增 `BusinessDddLayeringArchTest`，扫描 `system/auth/workflow/file/office/integration/knowledge` 七个业务库的 `src/main/java`；
  - 规则：`domain` 不得依赖 `application/interfaces/infrastructure` 或 MyBatis-Plus/JDBC/WebFlux 具体实现；`application` 不得依赖 `interfaces/infrastructure`（仅保留既有 QueryService/StatisticsService/LogService 只读例外并在测试注释和 `quality-plan.md` 明确列名）；`infrastructure` 不得依赖 `interfaces`；
  - 先跑全量扫描，逐个处理真实违规；确需保留的只读查询例外必须具体到类名并登记，不做整包豁免。
- 更新 `docs/08-project-management/delivery/quality-plan.md` §4 架构检查覆盖表（新增 DDD 守卫行，写明覆盖七个业务库与例外）。

### 阶段 2：低代码平台能力补齐（后端契约 + 前端设计器/运行期）

#### 2.1 后端：页面 Schema 增加安全 `dataSource` 契约

- 仅修改 `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/domain/model/lowcode/SchemaJsonValidator.java`（不新增表/不新增迁移；JSON 继续存 `lowcode_page_schema.schema_json`）：
  - `PAGE_SCHEMA_KEYS` 增加 `dataSource`；
  - 定义 `dataSource` 纯数据白名单（只允许同源相对路径，不允许函数/脚本）：
    - `baseUrl`（必填，必须以 `/api/` 或 `/admin-api/` 开头）；
    - `operations`（可选对象，key 仅 `list|page|create|update|remove|toggleStatus`，值 `{url, method}`，`method` 按操作限定；`url` 可含 `{id}` 占位）；
    - `idField`（可选字符串，缺省 `id`）、`pageParam`（缺省 `page`）、`sizeParam`（缺省 `size`）；
  - 拒绝含 `http://`、`https://`、`//`、`..`、`javascript:`、`/internal/` 的 URL，拒绝未知 key 和非法 method；错误信息带字段路径（与现有校验风格一致）；
  - 更新 `SchemaJsonValidatorTest`：合法 CRUD dataSource、缺省字段、每种非法 URL/协议/method/未知键均拒绝；保留“函数不可序列化”边界。
- 无需改 `LowCodeRouter`、DTO、Flyway；现有创建/更新校验自动覆盖新字段。

#### 2.2 前端：Schema 反序列化与真实数据源适配器

- 修改 `apex-admin-web/src/components/pro/schema.ts`：
  - `PageSchemaJson`/`deserializePageSchema` 增加 `dataSource` 白名单解析（与后端逐字段一致），非法输入抛出带路径错误；
  - 新增 `src/components/pro/lowcodeDataSource.ts`：将 `dataSource` 转为 `RenderableSchema['api']`：
    - `page`/`list` 复用 `src/utils/request.ts` 的 `get`，自动映射 `pageParam`/`sizeParam`，兼容后端 `PageResponse` 的 `list/records` 与 `total`；
    - `create/update/remove/toggleStatus` 按 `operations` 或 REST 缺省推导（`POST baseUrl`、`PUT baseUrl/{id}`、`DELETE baseUrl/{id}`），替换 `{id}`，复用统一错误处理；
    - 仅允许同源白名单路径，解析时再次拒绝外部 URL；不改变 `PageApi` 既有强类型签名。
- 修改 `src/components/pro/SchemaPage.vue`：
  - `preview=true` 或显式传入 `api` 时保持现有语义；非预览且未传 `api` 时，用 `lowcodeDataSource` 从 `dataSource` 构建适配器，默认错误提示文案覆盖加载/保存/删除失败；
  - 解析失败继续显示 `data-testid="schema-page-error"`，不渲染半成品。
- 修改 `src/views/lowcode/render.vue`：移除固定 `preview`，将已发布页面交给 `SchemaPage` 以真实数据源模式渲染；保留 loading/error/missing 状态；`detail.perms` 与路由 meta 权限保持一致。

#### 2.3 前端：可视化设计器（不再要求手写 JSON）

- 新增纯函数模型 `src/views/lowcode/designer-model.ts`（便于单测）：
  - 表单：`emptyFormSchema`、`addField`、`removeField`、`moveField`、`updateField`、`serializeFormSchema`；
  - 页面：`emptyPageSchema`、`addColumn/removeColumn/moveColumn/updateColumn`、搜索项/表单字段/行操作/工具栏的同类操作、`updateDataSource`、`serializePageSchema`；
  - 所有操作返回新对象，保留字段顺序，序列化使用稳定 2 空格 JSON。
- 新增共用组件：
  - `src/views/lowcode/components/FieldPalette.vue`：控件物料面板（input/textarea/number/select/switch/date/datetime/tree-select），点击/键盘添加字段；
  - `src/views/lowcode/components/FieldPropertyPanel.vue`：编辑 prop/label/control/placeholder/required/options（增删选项）/defaultValue/min/max/disabledOnEdit 等；校验必填与 `prop` 唯一。
- 改造设计器页面：
  - `src/views/lowcode/form-designer/index.vue`：左侧物料面板，中间字段列表（上移/下移/删除/选中），右侧属性面板与 `ProForm` 实时预览；顶部保留“高级 JSON”折叠编辑用于导入/排查，JSON 与可视化双向同步且非法时阻止保存；
  - `src/views/lowcode/page-designer/index.vue`：按分区编辑列（prop/label/format/width/unit/statusMap）、搜索项、表单字段、行操作、工具栏与 `dataSource`（baseUrl/operations/idField/pageParam/sizeParam）；右侧 `SchemaPage` 预览；不需要手写 JSON；
  - 保留列表页的 CRUD/发布/下线、乐观锁 `version` 回传与现有 `data-testid`，为新增交互补 `data-testid`。
- 新增/更新前端测试：
  - `src/views/lowcode/__tests__/designer-model.spec.ts`（纯函数增删改排序、选项/数据源校验）；
  - 扩充 `designers.spec.ts`（点击物料添加字段、属性修改、保存 payload 含 `schemaJson`/`version`、非法 dataSource 阻止保存）；
  - 扩充 `schema-deserialize.spec.ts`、新增 `lowcodeDataSource.spec.ts`（URL 白名单、分页参数映射、CRUD 路径替换、错误响应）；
  - 扩充 `SchemaPage.spec.ts`、`render.spec.ts`（非预览模式加载真实 mock 数据，预览不发请求）。

#### 2.4 前端：动态路由权限与 E2E

- 新增 `src/views/error/Forbidden.vue` 与静态路由 `/403`（`meta.hidden`、需登录但不 public），复用 `useUserStore`/`usePermissionStore().hasPermission`；
- 修改 `src/router/index.ts` 的 `router.beforeEach`：在动态路由生成并完成身份加载后，若 `to.meta.perms` 存在且当前用户不匹配（沿用现有 `hasPermission` 的逗号分隔码语义），阻止进入并跳转 `/403`；先仅对低代码发布页（`meta.lowcodePage === true`）或对所有带 `perms` 的动态页做兼容性核对：需逐项验证现有菜单权限码与用户权限集不会导致已上线页面误拦，若存在历史码不一致，先登记并在 `dynamic.ts` 统一权限映射后开启全局拦截；
- 更新 `src/router/__tests__/dynamic.spec.ts`，新增路由守卫测试（有权限放行、无权限跳 403、登录/初始化顺序正确）；
- 扩充 `apex-admin-web/e2e/lowcode.spec.ts`：
  - 可视化添加字段/修改属性 → 保存 → 发布 → 列表可见；
  - 页面设计器配置 mock `dataSource` → 保存发布 → 访问动态路由 → 表格加载 mock 数据并可新增/删除；
  - 无权限用户直达低代码路由显示 403；
  - 更新 `config/architecture-baseline.json` 的页面行数、视图注册表、测试文件/用例数、E2E 数（以脚本实际输出为准，不手写估算）。

### 阶段 3：交付文档、配置、脚本与测试报告同步

#### 3.1 后端交付文档与报告

- 刷新 `docs/08-project-management/delivery` 九篇（统一核对日期为实际完成日，基线提交以执行时 `git rev-parse --short HEAD` 为准）：
  - `delivery-scope.md`：迁移基线更新到当前实际版本（system V94、workflow V7 等，按目录实测生成）；模块 44/45 与七组口径复核；补低代码能力与租户隔离例外；
  - `deliverables.md`：核对发布包内容（`release.sh` 实跑）、交付文档与测试报告清单、低代码后端新增类/迁移；
  - `quality-plan.md`：同步最新测试数、最新全量验证报告链接、阶段 1 新增 DDD 守卫与覆盖例外；
  - `acceptance-plan.md` / `handover-checklist.md` / `requirements-traceability.md`：增加多租户默认隔离、DDD 守卫、低代码元数据/发布/权限的验收与追溯条目；
  - `risk-register.md` / `change-control.md` / `README.md`：更新已关闭风险、仍开放的外部环境项与最后核对日期；
  - 不修改历史归档正文、不重写历史迁移；不新增图表（保持 SVG 271 / MMD 92）。
- 新增 `docs/06-testing/2026-12-19-full-verify-report.md`（日期按实际执行日）：记录环境（JDK `21.0.13.0+9-tem` + mvnd `2.0.0-rc-3`）、命令、reactor 结果、测试计数（Failures/Errors/Skipped）、跳过项原因、治理脚本结果；在 `docs/06-testing/README.md` 登记；`docs/README.md` 增加入口（若需按现有格式）。
- 所有交付文档中的数字必须以当次命令/脚本输出为准；不沿用 12-05 的 771 类、V92 等旧数字。

#### 3.2 前端交付文档与报告

- 刷新 `apex-admin-web/docs/07-commercial/delivery` 八件套与 `README.md`：
  - `deliverables.md`：版本基线、页面数、API 模块数、单测文件/用例、E2E spec/用例、视图注册表/架构基线改为本次实测；补低代码设计器/运行期数据源/权限说明；保留客户包与内部包边界；
  - `delivery-scope.md`、`quality-plan.md`、`requirements-traceability.md`、`acceptance-plan.md`、`handover-checklist.md`、`risk-register.md`、`change-control.md`：同步 FE-038 + 本次低代码增强的证据、未验证项（真实后端联调、浏览器矩阵）与回滚方式；
  - 不擅自升级 `package.json` 版本或改写历史 `release-notes-1.3.0.md`；如业主需要发版，再单独 bump + tag。
- 重新生成并提交白名单报告：`npm run test:report` 生成 `reports/unit/test-results.{xml,json}`、`reports/coverage/coverage-summary.json`；`npm run test:e2e` 生成 `reports/e2e/e2e-results.xml`；确认 XML 归一化后无 `<system-out>/<system-err>`、计数与 JSON 一致；`reports/lighthouse|stress|audit` 保持不入库。
- 更新前端交付记录与任务盘/台账：
  - 新增 `docs/records/2026-12-19-lowcode-visual-designer-delivery.md`（改动、命令、证据、未验证项、回滚）；
  - `docs/tasks/project-tasks.md` 更新 FE-039 状态；`docs/records/README.md`、`docs/reviews/README.md`、`docs/README.md` 登记；追加 `docs/reference/ai-knowledge/04-change-memory.md` 条目。

#### 3.3 脚本、配置与治理同步

- `scripts/governance/verify-docs.sh` / `check-doc-layout.sh` / `check-doc-refs.sh` 重新实跑并修复新增告警；`verify-docs.sh --strict` 的文档/图表门槛保持现状（不删除、不移动图表）。
- 检查 `docs/05-operations/configuration.md`、`AGENTS.md`（仅非冻结章节）、代码注释中的 `apex.tenant.enabled` 描述与阶段 1 实现一致；`docs/reference/ai-knowledge` 脏文件保持不动并登记待同步项。
- 检查交付包脚本：`scripts/release/release.sh`、`verify-distribution.sh` 在本次无打包内容变化时不改逻辑；如阶段 3 文档/配置变更影响交付包，补跑三档打包校验（至少 `standard`）并记录结果。
- 所有提交按类别拆分（`fix(system)`、`refactor(system)`、`test(arch)`、`feat(lowcode)`、`docs(delivery)` 等），提交信息带 `memory: docs/reference/ai-knowledge/07-change-memory.md#<编号>`（前端对应 `04-change-memory.md`），并先更新台账；禁止混提文档治理与功能代码。

### 阶段 4：全量验证、独立 R5 与关闭

- 后端：
  ```bash
  source scripts/build/init-build-env.sh
  mvnd -T4 -B clean verify
  bash scripts/governance/verify-docs.sh --strict
  bash scripts/governance/check-doc-layout.sh --strict
  bash scripts/governance/check-doc-refs.sh --strict
  bash scripts/governance/audit-backend-rules.sh --strict
  bash scripts/governance/check-memory-sync.sh --strict --msg "..."
  git diff --check
  ```
- 前端：
  ```bash
  npm run test:report
  npm run build
  npm run test:e2e
  npm run check:registry
  npm run check:comments
  bash scripts/governance/verify-docs.sh --strict
  bash scripts/governance/check-doc-refs.sh --strict
  bash scripts/governance/check-arch-baseline.sh --strict
  git diff --check
  ```
- 由未参与执行的独立上下文 R5 只读复核，结论写入 `docs/reviews` 与前端对应评审记录；必须修项清零后由 R0 更新任务盘状态、记录与交付文档，不自行宣布通过。
- 保留未验证项（不伪造）：真实全栈容器联调（低代码经网关 → 后端 17 端点 + 真实权限种子）、真实 MySQL/PostgreSQL 升级链、Safari/Firefox E2E、真实外部消费者与 SLO 运营（BE-079 口径）等。

## 4. 假设与决策

1. **低代码验收口径**：以“无需手写 JSON 的可视化配置 + 运行期真实数据加载/CRUD + 权限校验 + 设计/发布/渲染闭环”为平台门槛；不引入 `@form-create` 等第三方低代码引擎，不新增外部依赖，可视化编排采用物料点击添加、字段/列/操作列表上移下移/删除与属性面板（可选原生拖拽），保留高级 JSON 作为兜底。
2. **dataSource 存储与安全**：复用现有 `schema_json` 文本，不新增表/迁移；仅允许同源 `/api/`、`/admin-api/` 路径与白名单方法，后端校验器与前端反序列化双重拒绝外部 URL、`/internal/`、路径穿越与 `javascript:`；页面调用的业务接口仍受各自 `@RequirePermission` 与租户隔离约束。
3. **DDD 范围**：不进行全仓实体富化/大规模重写，维持 `apex-system` 四层合一现状（C4/D07 已裁决）；按“限界上下文 + 四层依赖规则 + 端口适配器 + 新代码战术基线”判定，修复本计划确认的硬违规（字段注入旁路、协议层直连仓储）并补齐守卫。Query/Statistics/Log 只读查询例外只在测试中具体列名登记。
4. **多租户范围**：basic 档保持显式关闭（D09 离线最小档设计），不强行开启；office/workflow/auth 的显式租户口径保留并在文档/测试中登记，不在本轮改为共享拦截器；`apex.tenant.enabled` 只对共享拦截器控制的服务解释，避免误导。
5. **工作区边界**：不覆盖、不回退、不提交当前已有未提交改动；不触碰图表（SVG/MMD）、历史 Flyway、他人私有目录、`target/`、`logs/`、`dist/`；前后端均不 push/不强制推送，回滚用 `git revert`。
6. **版本与发布**：不擅自修改前端 `package.json` 版本或后端根 POM 版本；不创建 Git tag/Release；交付文档以当前 `dev` 基线和本次提交为准，发版由业主另行决定。

## 5. 验证与回滚汇总

| 项 | 期望 | 证据落点 |
| --- | --- | --- |
| 多租户默认开关 | 未配置时为 true；basic 显式 false；office 例外有文档与测试 | `MybatisPlusConfigTest`、配置测试、交付文档/配置文档 |
| 低代码分页租户隔离 | 租户条件下推到 SQL，跨租户记录不影响 total | `FormSchemaServiceTest` / `PageSchemaServiceTest` / 仓储测试 |
| 编码红线 | `NoAutowiredArchTest` 覆盖全限定 `@Value`，0 违规 | 全量 verify、`audit-backend-rules.sh --strict` |
| DDD 护栏 | 七个业务库四层依赖检查 0 违规；Handler 只调应用服务 | 新增分层守卫测试、`quality-plan.md` §4 |
| 低代码平台 | 可视化设计保存/发布/运行期数据加载 CRUD/权限拦截；后端 dataSource 校验拒绝非法 URL | 前端 Vitest + Playwright、后端 `SchemaJsonValidatorTest`、`docs/records` |
| 交付文档 | 前后端交付文档与实测一致；新增 2026-12-19 全量验证报告；报告归一化 | `docs/08-project-management/delivery*`、`docs/06-testing/2026-12-19-full-verify-report.md`、前端 `docs/delivery*`、`reports/*` |
| 治理门禁 | `verify-docs.sh --strict` 等全部 0 项；`git diff --check` 干净 | 命令原始输出摘要写入记录/报告 |
| 回滚 | 每批可独立 `git revert`；数据无回滚迁移；文档可回退 | `docs/records` 与任务卡回滚说明 |

> 本计划不将“文档复核”写成“运行验证通过”；阶段 0/4 的实际命令结果、失败与跳过项必须在评审记录与交付记录中如实保留。
