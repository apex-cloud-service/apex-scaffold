# 2026-12-25 低代码平台评审整改方案（待业主确认）

> **状态**：业主已确认；批次 A+B（BE-119）、批次 C-MVP + 真实 E2E（BE-120）、C 边界 + C5/C6 + D + E（BE-121，D 按「B 代码生成优先」）均已实施，并完成 2026-12-26 边界收口与二次收口（真实后端浏览器 E2E 一键脚本、生成器 javac 编译/one-to-many/跨包联表/表单/脚本、V103 关系目标元数据、应用模板实例化、批量发布/下线、V102 与字符串主键、代理配置、全量 Playwright 历史失败修复、真实后端浏览器 E2E 纳入 CI 工作流 `lowcode-real-e2e.yml`）；详见记录 §10/§11 与规格 §12/§13。本方案是 [2026-12-25 低代码平台标准符合性评审报告](../reviews/2026-12-25-lowcode-platform-review.md) 的执行清单；问题编号（LC-xx / LC-Mx）与证据以评审报告为准，同一结论不重复维护。
> **适用仓库**：后端 `apex-scaffold`、前端 `apex-admin-web`。两仓分别建分支、分别提交、分别回滚，不混提。
> **执行原则**：先修缺陷与安全（A），再补生命周期治理（B），再补运行期与流程/扩展能力（C），最后做数据建模与生成闭环（D）；每批次独立可验证、可回滚、不破坏既有接口契约。

## 1. 目标与范围

| 目标 | 验收口径 |
| --- | --- |
| 消除已实现部分的 P1 缺陷与安全风险 | 评审报告 LC-01、LC-02、LC-03、LC-04、LC-06 全部关闭，有单测/契约测试证据 |
| 达到低代码平台生命周期基本要求 | 草稿/发布分离、发布快照、历史/差异/回滚、权限与菜单统一、版本头/缓存 |
| 补齐运行期核心能力 | 独立表单运行期、动作编排、表达式/联动、数据源注册与字典、流程设计器与任务表单闭环 |
| 形成可扩展生态与数据建模能力 | 物料注册中心、模板库、导入导出/跨环境迁移；数据建模与代码生成闭环（按产品定位分期） |
| 质量门禁 | 后端受影响模块 `mvnd verify` 通过；前端 `lint`/`format:check`/`vitest`/`build` 通过；新增迁移 MySQL/PostgreSQL 成对；文档与索引同步 |

**不在本期范围**：非低代码主题的架构整改（见 2026-12-24 评审）；不引入第三方低代码引擎（维持自研 `Pro*` + Schema 路线）。

## 2. 批次总览

| 批次 | 主题 | 对应问题 | 建议优先级 | 交付形态 |
| --- | --- | --- | --- | --- |
| **A** | 缺陷与安全修复、契约对齐 | LC-01、02、03（最小）、04（打通）、06、07、08、10（物料/`formCode`）、17（夹具） | P0（立即） | 后端 `apex-system`/`apex-workflow` + 前端设计器/渲染器 + 迁移 V95 |
| **B** | 生命周期与治理 | LC-05、06 余项、11、12、14、15、LC-M7 | P1（短期） | 迁移 V96+、发布快照/历史/回滚接口与页面、菜单/权限整合、缓存版本头 |
| **C** | 运行期引擎、流程与扩展 | LC-03 完整、LC-04 完整、LC-09、LC-10 余项、LC-13、LC-M2~M6、LC-M10 | P1–P2（中期） | 动作/表达式引擎、数据源注册、独立表单运行期、流程设计器、物料中心、i18n |
| **D** | 数据建模与代码生成闭环 | LC-M1、LC-M8、LC-M9 | P2（中长期） | 数据模型设计器 + 通用数据 API/生成器联动 + 模板资产库 |
| **E** | 持续质量与运营 | LC-M11、LC-M12、真实全栈 E2E、安全/性能基线 | P2–P3（持续） | 指标、E2E、压测/安全基线、可选 AI 辅助 |

> 说明：批次 A/B 建议本期必做；批次 C 按产品定位做「MVP（C1/C2/C3/C4）」与「完整（C5/C6）」两档；批次 D/E 由业主确认是否立项。

## 3. 批次 A：缺陷与安全修复（立即）

### A1 逻辑删除唯一键修复（LC-01）

**问题**：`deleted` 为 `0/1`，唯一索引 `(tenant_id, code, deleted)`，同编码第二次删除冲突。

**方案（选定：逻辑删除值改为记录主键）**
1. 后端 `FormSchemaMapper` / `PageSchemaMapper` 增加自定义软删方法（`@Update("UPDATE lowcode_form_schema SET deleted = id, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND deleted = 0")`，页面表同理；MySQL/PostgreSQL 通用）。
2. `FormSchemaRepositoryImpl.deleteById`、`PageSchemaRepositoryImpl.deleteById` 改调自定义软删方法，不再走 MyBatis-Plus 默认逻辑删除（避免 `deleted=1`）。
3. 查询仍由 `@TableLogic` 生成 `deleted = 0` 过滤（`deleted=id` 非 0 即已删除），无需改查询条件。
4. 新增双库迁移（system 域 `V95__normalize_lowcode_logical_delete.sql`，MySQL + PostgreSQL 成对）：
   - `UPDATE lowcode_form_schema SET deleted = id WHERE deleted = 1 AND id <> 1;`（`id=1` 的已删行保持 `1` 仍非 0，不冲突）；
   - `UPDATE lowcode_page_schema SET deleted = id WHERE deleted = 1 AND id <> 1;`。
5. 新增回归测试：`FormSchemaServiceTest`/`PageSchemaServiceTest` 增加「删除→同编码重建→再删除」；仓储/迁移集成测试验证唯一索引不冲突。

**验收**：同一编码可重复删除重建；`selectById` 对已删记录返回空；MySQL/PostgreSQL 版本集合一致测试通过。

### A2 数据源接口白名单与权限绑定（LC-02）

**方案（最小安全闭环，批次 C2 再升级为注册表）**
1. 后端新增配置 `apex.lowcode.datasource.allowed-prefixes`（默认仅允许显式配置的前缀列表，如 `/admin-api/v1/customers/` 等业务前缀；未配置时**拒绝所有** `dataSource`，fail-closed）与固定禁止前缀 `/internal/`、`/auth/`、`/actuator/`、`/admin-api/v1/lowcode/`、`/admin-api/v1/system/` 等敏感路径。
2. `SchemaJsonValidator` 注入该配置（或 `LowCodeSchemaPolicy` 领域服务），`validateDataSource` 除同源白名单外增加「命中允许前缀且不命中禁止前缀」校验；保存与发布均执行。
3. 每个 `dataSource.operations.*` 增加可选 `permission` 字段（白名单键更新，前后端同步），运行期 `lowcodeDataSource.send` 前通过现有权限指令/权限集合校验；无 `permission` 时仅允许 `GET`。
4. 前端 `schemaParser.ts` 同步解析 `permission` 字段；`lowcodeDataSource.ts` 在请求前校验当前用户权限（从用户 store 读取），不满足直接报错并提示。
5. 文档：`docs/specs/2026-12-18-lowcode-platform-runtime-metadata.md` 补充安全边界说明（或新增 ADR）。

**验收**：未登记前缀的 `dataSource` 保存/发布返回参数错误；命中禁止前缀拒绝；带 `permission` 的操作在无权限用户下运行期拒绝。

### A3 自定义动作最小修复（LC-03 最小闭环）

**方案**
1. `SchemaPage.vue` 透传 `@toolbar` 与 `@row-action` 事件（`defineEmits` 新增同名事件），`views/lowcode/render.vue` 监听后：
   - 对未配置动作处理的 `key`，给出 `ElMessage.warning('动作「xxx」尚未配置执行器')`，不再静默；
   - 内置 `edit/delete/toggle/create/refresh` 保持 `ProPage` 行为不变。
2. Schema 校验：页面 `rowActions[].key` / `toolbar[].key` 若不在内置集合，先允许保存但前端设计器/发布预览给出提示（批次 C1 再改为动作配置强校验）。
3. 单测：`SchemaPage.spec.ts`、`render.spec.ts` 覆盖事件透传与未配置动作提示。

**验收**：点击自定义动作有明确反馈；既有内置动作无回归。

### A4 输入边界与发布校验（LC-06、LC-07）

**后端**
1. `PageSchemaRequest`：`routePath` 加 `@NotBlank` + `@Size(max=200)` + 格式 `^/[A-Za-z0-9_\-/]*$`（禁止 `..`、`//`、`?`、`#`）；`perms` 上限与库对齐（改为 `@Size(max=100)`，或迁移扩列至 200，二选一并写入迁移注释）；`schemaJson` 增加 `@Size(max=262144)`（256KB）并在 `SchemaJsonValidator` 校验序列化后长度。
2. `PageSchemaService`：保存/发布校验 `routePath` 租户内唯一（新增仓储 `existsByRoutePath(tenantId, routePath, excludeId)`）；新增双库唯一索引（V95 或 V96：`uk_lowcode_page_schema_tenant_route (tenant_id, route_path, deleted)`；注意与 A1 的 `deleted=id` 方案配套）。
3. 发布前校验（保存时同样执行）：
   - 页面 `formCode` 非空时，必须在同租户 `lowcode_form_schema` 存在且 `status=1`（同库强校验，system 域内）；
   - `perms` 非空时按逗号拆分，每个权限码必须存在于 `sys_permission`（新增查询端口/适配器，或发布时自动登记，见 B2；A 阶段先校验存在，空则允许但设计器提示）。
4. 新增发布前校验端点 `POST /admin-api/v1/lowcode/pages/{id}/validate` 与 `POST /admin-api/v1/lowcode/forms/{id}/validate`（权限复用 `lowcode:page:update` / `lowcode:form:update`），返回 `{valid, errors:[{path, message}]}`；前端设计器/列表页发布前调用并展示。
5. 迁移 `V95`（或独立 `V96`）增加页面路由唯一索引；MySQL/PostgreSQL 成对；检查存量数据冲突（迁移脚本先查重，冲突则中止并输出提示，不静默覆盖）。

**前端**
1. 页面设计器：`routePath` 必填校验与格式提示；`perms` 改为权限码下拉/多选（数据来源权限列表接口），允许手输但发布前校验提示。
2. 表单/页面列表与设计器：发布前调用 `validate` 接口，展示错误列表；错误时阻止发布。

**验收**：不传 `routePath` 返回 400 而非 500；超长 `perms`/`schemaJson` 返回 400；重复 `routePath` 保存/发布被拒；页面绑定不存在/未发布表单发布被拒；`perms` 不存在被拒。

### A5 Schema 语义校验与双端契约夹具（LC-08、LC-17 部分）

**后端 `SchemaJsonValidator` 增补**
- `prop`/`key` 唯一性（表单字段、列、搜索项、行操作、工具栏、状态映射 value）；
- `min <= max`（字段与规则）；`defaultValue` 与控件类型基本匹配（number→数字、switch→布尔/标量、tags→数组）；
- `pattern` 必须能编译为正则（`Pattern.compile`，失败返回路径错误）；
- 数组长度上限（如 `form/columns/search/rowActions/toolbar` 各 ≤ 200，`options` 递归深度 ≤ 3、每层 ≤ 500），防大对象；
- `dataSource` 操作名与 `operations` 键一致性（已有）与 URL 占位仅允许 `{id}` / `{<idField>}`。

**前端 `schemaParser.ts`** 同步实现相同规则（错误路径格式一致）。

**契约夹具**
- 新增共享用例文件 `docs/specs/fixtures/lowcode-schema-cases.json`（或两仓各自 `test/resources` 同步副本，附校验脚本保证一致），包含合法/非法用例与期望路径；
- 后端 `SchemaJsonValidatorTest` 与前端 `schema-deserialize.spec.ts` 读取同一夹具（后端读 `src/test/resources`，前端读 `src/components/pro/__tests__/fixtures`，由脚本校验两份 SHA-256 一致并接入 CI）。

**验收**：非法用例双端均拒绝且路径一致；合法用例双端均通过。

### A6 设计器物料补齐与 `formCode` 选择（LC-10 部分）

**前端**
1. `designer-model.ts` `FIELD_PALETTE` 补 `nullable-number`、`file-upload`、`custom`（`custom` 添加时要求填写 `customRender` 键，属性面板提供输入与已注册键提示）。
2. `page-designer/index.vue` 顶部表单增加「关联表单」选择器：加载已发布表单列表（新增 `GET /admin-api/v1/lowcode/forms/published` 或复用列表 `status=1` + `size` 分页拉全量；建议后端新增轻量摘要端点 `GET /forms/published`），写入 `draft.formCode`，并支持清除。
3. 表单设计器/页面设计器：保存前本地校验 + 调用 A4 的 `validate` 端点；发布按钮前展示校验错误。
4. 单测：`designers.spec.ts`/`designer-model.spec.ts` 补物料与 `formCode` 选择用例。

**后端**：新增 `GET /admin-api/v1/lowcode/forms/published`（返回 `code/name/version` 摘要，权限 `lowcode:form:read` 或运行期只读权限，见 C3），登记 `LowCodeRouter` 与 OpenAPI。

### A7 工作流 `formCode` 前后端打通（LC-04 接口层）

**后端（已有字段，补运行期接口）**
1. `WorkflowDefinitionDTO`/详情查询确认返回 `formCode`（`WorkflowQueryService.java:368` 已设置）。
2. 工作流实例/任务详情接口补充返回定义 `formCode`（`WorkflowInstanceDetail`/任务视图增加字段；不改既有字段语义，仅新增可空字段）。
3. 工作流启动/任务完成请求支持 `formData`（已有 `ProcessInstancePO.formData`/`contextJson`，确认请求 DTO 与校验：JSON 对象、大小上限），保持向后兼容。

**前端**
1. `src/types/workflow.ts` 创建/更新载荷与实体类型增加 `formCode?: string`；`api/workflow.ts` 无需改路径。
2. `views/workflow/definition/index.vue` 表单增加「关联表单」下拉（已发布表单列表，可清空），创建/更新提交 `formCode`，列表/详情展示。
3. 单测：`views/workflow/__tests__` 或既有测试补 `formCode` 提交与回显。

**验收**：工作流定义可在界面绑定/解绑表单，保存后详情回显；后端弱校验保持（不跨服务强校验，C3 再补节点级与运行期强校验）。

### A8 批次 A 验证

- 后端：`source scripts/build/init-build-env.sh && mvnd -T4 -B -pl :apex-system,:apex-workflow,:apex-system-service,:apex-workflow-service -am verify`（含 spotless、PMD、ArchUnit、JaCoCo、双库迁移测试）。
- 前端：`cd /Users/work/apex-admin-web && npm run lint && npm run format:check && npx vitest run && npm run build`。
- 文档：`bash scripts/governance/verify-docs.sh --strict`、`audit-backend-rules.sh --strict`、`check-doc-links.sh`。
- 迁移：MySQL/PostgreSQL 版本集合一致；`FlywayMigrationVersionTest` 通过；空库全链与双库迁移用例通过。

## 4. 批次 B：生命周期与治理（短期）

### B1 发布快照、版本历史、差异与回滚（LC-05、LC-15、LC-M7 核心）

**数据模型（system 域，新增双库迁移 V96，MySQL/PostgreSQL 成对）**

| 表 | 关键列 | 说明 |
| --- | --- | --- |
| `lowcode_schema_release` | `id`, `tenant_id`, `schema_type`（FORM/PAGE）, `schema_code`, `release_version`（租户+类型+编码内递增）, `schema_json`（快照）, `meta_json`（name/routePath/icon/perms/description 快照）, `status`（ACTIVE/INACTIVE/ROLLED_BACK）, `published_by`, `published_time`, `create_time` | 每次发布写入不可变快照；唯一索引 `(tenant_id, schema_type, schema_code, release_version)`；`(tenant_id, schema_type, schema_code, status)` 索引 |
| `lowcode_form_schema` / `lowcode_page_schema` | 保留为工作副本；`status` 保留兼容（0 草稿 / 1 已发布 = 存在 ACTIVE 快照） | 不破坏既有查询 |

**领域与接口**
1. 发布：`publish` 在事务内校验工作副本 → 生成新 `release_version`（表单沿用现有 `version+1` 语义；页面新增版本号）→ 写入 `lowcode_schema_release(ACTIVE)` → 旧 ACTIVE 置 `INACTIVE` → 工作副本 `status=1`。发布不再要求先下线；已发布状态允许直接编辑工作副本（草稿与线上分离），编辑不改线上快照。
2. 下线：`unpublish` 将 ACTIVE 快照置 `INACTIVE`、工作副本 `status=0`，运行期 `by-code` 返回不存在。
3. 新增接口（前缀 `/admin-api/v1/lowcode`）：
   - `GET /{forms|pages}/{id}/releases`：版本历史列表（版本号、发布时间、发布人、状态）；
   - `GET /{forms|pages}/{id}/releases/{version}`：指定版本快照；
   - `GET /{forms|pages}/{id}/releases/diff?from=&to=`：返回结构差异（字段/列/操作增删改，按 JSON path 输出）；
   - `POST /{forms|pages}/{id}/rollback/{version}`：以历史快照生成新版本（append-only，不覆盖历史）；
   - 发布接口返回 `releaseVersion`；`GET /pages/published`、`GET /forms/by-code/{code}`、`GET /pages/by-code/{code}` 返回 `releaseVersion`（新增字段，兼容旧客户端）。
4. 运行期读取改为读取 ACTIVE 快照（`lowcode_schema_release`），而非工作副本；工作副本仅管理端可见。
5. 兼容迁移：存量 `status=1` 的记录在 V96 中回填为 `release_version=1`（表单取当前 `schema_version`，页面取 `1`）的 ACTIVE 快照；迁移脚本幂等。
6. 并发：发布/下线/回滚使用乐观锁 + 事务；同编码并发发布以 `release_version` 唯一索引兜底，冲突返回「请重试」。

**前端**
- 表单/页面列表与设计器增加「版本历史」抽屉：列表、查看快照（只读预览）、差异对比、回滚确认；
- 设计器顶部状态改为「工作副本（草稿/已发布）+ 线上版本 vN」，已发布也可直接保存草稿；
- 单测与 E2E（route mock）覆盖发布→编辑→历史→回滚。

**验收**：发布后可直接编辑并保存工作副本，线上 `by-code` 仍返回上一快照；发布新版本后运行期返回新快照；回滚生成新版本且历史不丢失；下线后运行期不可见。

### B2 权限码治理（LC-06 余项、LC-11 部分）

1. 发布校验页面 `perms` 存在性（A4 已做）；新增「页面专属权限」自动登记选项：发布时若 `perms` 为空或含占位 `lowcode:page:{code}:view`，自动向 `sys_permission` 插入（幂等）并绑定到管理员角色；文档写明与租户套餐的同步规则。
2. 设计器权限码选择改为从 `sys_permission` 列表检索（支持多选生成逗号串），不再自由手输。
3. 权限变更审计：发布/回滚记录 `published_by` 与操作日志（已有 `@OperationLog`，补齐发布/回滚/下线日志动作类型）。

### B3 低代码页面纳入菜单体系（LC-11）

1. 发布页面时可选择「登记为菜单」：写入 `sys_menu`（目录/菜单、父级、排序、图标、可见性、`perms`），并在页面元数据保存 `menu_id` 关联；取消发布/删除时同步停用/移除菜单（逻辑删除）。
2. 或（MVP）扩展 `PublishedPageDTO` 增加 `parentCode`/`sort`/`visible` 字段，前端按目录分组渲染侧边栏；推荐优先做 `sys_menu` 整合以复用现有菜单权限与租户菜单配置。
3. 前端 `dynamic.ts`：菜单树与低代码页面清单合并时按 `sys_menu` 条目去重，保留路由冲突保护并输出告警（不再静默跳过）。

### B4 缓存、版本头与查询下推（LC-12、LC-14）

1. `by-code` 与 `pages/published` 响应增加 `releaseVersion`、`ETag`/`Cache-Control: private, max-age=60`；客户端按 `releaseVersion` 判断变更，未变可复用本地缓存（localStorage/sessionStorage，带租户与用户维度键）。
2. 仓储 `findPublishedList` / `findPublished` 增加显式 `tenantId` 条件，移除内存过滤；`PageSchemaService.publishedList`、`FormSchemaService.publishedForms` 直接使用仓储结果。
3. 发布后主动失效：同 JVM 本地缓存按 `(tenant, type, code)` 失效；多实例通过版本号轮询/短 TTL 容忍（不引入新中间件）。

### B5 导入导出、克隆与模板（LC-M8 最小）

1. `GET /admin-api/v1/lowcode/export?codes=form:a,page:b`：导出 JSON 包（含依赖表单/页面、版本、元数据），`POST /import` 支持「新建/覆盖草稿」两种模式与冲突报告；导入不直接发布。
2. `POST /{forms|pages}/{id}/clone`：复制为草稿（编码加后缀，名称加「副本」），复制权限/路由为空避免冲突。
3. 模板库：预置若干表单/页面模板（JSON 资源随 system 迁移种子或静态资源），设计器「从模板创建」入口；模板仅作为初始草稿，不引入独立市场。

### B6 批次 B 验证

- 后端：新增迁移 V96 双库；受影响模块 `mvnd verify`；`FlywayMigrationVersionTest`；快照/回滚/差异/并发单测与集成测试（H2/Testcontainers 双库）。
- 前端：版本历史/差异/回滚组件单测；`vitest`/`build`。
- 文档：新增规格 `docs/specs/2026-12-25-lowcode-release-lifecycle.md`、记录 `docs/records/`；索引与任务盘登记。

## 5. 批次 C：运行期引擎、流程与扩展（中期）

> 建议分两档执行：**C-MVP（C1–C4）** 必做；**C-Full（C5–C6）** 按需。以下为完整设计。

### C1 动作/事件编排（LC-03 完整）

**Schema 扩展（前后端同步白名单）**
- `rowActions[]` / `toolbar[]` 增加 `action` 对象：
  - `{ "type": "api", "operation": "remove|update|custom:<name>", "confirm": "...", "successMessage": "..." }`：调用 `dataSource.operations` 中对应操作或 `dataSource.actions.<name>`；
  - `{ "type": "navigate", "path": "/lowcode/render/{code}" }`：路由跳转（仅站内路径，禁外链）；
  - `{ "type": "openForm", "formCode": "customer_form", "mode": "create|edit|view" }`：打开独立表单弹窗；
  - `{ "type": "startWorkflow", "workflowCode": "..." }`：启动流程（带当前行/表单数据）；
  - `{ "type": "message", "level": "info|success|warning|error", "text": "..." }`。
- 字段级事件 `events`（`onChange`/`onBlur`）支持同样的 `action` 数组（可选，用于级联加载/计算）。

**运行期**
- `ProPage` 内置 `edit/delete/toggle/create/refresh` 继续默认；自定义 key 从 `schema.rowActions[].action` 取执行器，由 `SchemaPage`/`render.vue` 统一执行；无 `action` 的 key 给出明确提示（A3 已实现）。
- 动作执行统一做权限（`permission` 字段）、二次确认、错误提示与 loading；`api` 动作复用 `lowcodeDataSource` 的同源白名单与 `permission` 校验。

**验收**：配置 5 类动作均可在运行期执行；无权限/未配置动作有明确反馈；单测覆盖每类动作。

### C2 数据源注册、字典与远程选项（LC-M5、LC-02 升级）

1. 新增 `lowcode_data_source` 元数据表（租户级）：`code`、`name`、`baseUrl`、`operations`（JSON：url/method/permission/params 映射）、`status`；管理端 CRUD + 发布；`SchemaJsonValidator` 校验 `dataSource.code` 引用已发布数据源，运行期由后端返回解析后的操作定义（或前端按 code 拉取）。
2. 接口目录/白名单：数据源操作目标接口必须命中配置的允许前缀，并在发布时校验方法/路径（禁止敏感前缀）；每个操作声明 `permission`，运行期校验用户权限（同 A2）。
3. 选项数据源：`optionsSource` 支持 `{ "type": "static" | "dict" | "api", "dictCode": "...", "api": {...} }`；字典服务复用 system 既有字典表/接口（如无则新增 `lowcode_dict` 或复用 `sys_dict`）；运行期按 `dictCode` 加载并缓存。
4. 响应映射：`dataSource` 增加 `resultPath`（列表路径）、`totalPath`、`idField`、`pageParam`/`sizeParam`（已有）；查询参数映射支持 `search` 字段到接口参数名（`paramMap`）。
5. 认证与密钥：数据源仅允许同源调用（复用用户会话），不保存外部密钥；如需外部接口，走后端代理连接器（另立项，不在本期）。

### C3 独立表单运行期与流程任务表单闭环（LC-09、LC-04 完整）

1. 前端新增 `FormRuntime.vue`（`src/components/pro/FormRuntime.vue`）：入参 `formCode`、`modelValue`、`mode`、`readonly`；按 `GET /admin-api/v1/lowcode/forms/by-code/{code}` 拉取已发布表单 Schema，`deserializeFormSchema` 后复用 `ProForm` 渲染、校验、提交；支持插槽覆盖自定义字段。
2. 页面 Schema `formCode` 生效：页面 `form` 为空且声明 `formCode` 时，`SchemaPage` 加载该表单 Schema 作为新增/编辑表单字段；设计器提供「从关联表单同步字段」按钮。
3. 流程任务表单：
   - 后端工作流任务/实例详情返回 `formCode`（A7 已做）与 `formData`；启动流程、完成任务请求接收 `formData`（JSON，大小上限 256KB），按租户/流程校验后持久化到实例 `form_data`/`context_json`；
   - 前端任务办理页/流程启动页按 `formCode` 加载 `FormRuntime`，以 `formData` 回填，提交时随任务完成/启动请求提交；
   - 节点级表单（可选）：DAG 节点定义支持 `formCode`（节点表单覆盖流程默认表单），后端 DAG 校验允许该字段，任务详情返回节点 `formCode`。
4. 运行期只读权限：`GET /forms/by-code/{code}`、`GET /pages/by-code/{code}`、`GET /pages/published` 调整为「已登录即可读」或新增运行期权限码 `lowcode:runtime:read`（默认授予所有登录角色），管理端 `lowcode:form:read` 仅用于列表/草稿读取；变更需同步前端权限常量与 V94 后续迁移。
5. 跨服务读取：前端直接按编码调用 system 管理端运行期只读接口（经网关 `/admin-api/v1/lowcode/**` 路由到 system-service，确认网关路由已覆盖）；如需服务端聚合，可新增 system 内部签名接口供 workflow-service 调用，避免跨库直连。

**验收**：独立表单可按编码渲染/校验/提交；工作流定义绑定表单后，任务页展示并可回填提交 `formData`；节点表单覆盖生效；越权读取草稿仍为 404。

### C4 设计器增强与物料注册中心（LC-10 余项、LC-M6、LC-16）

1. 物料注册中心：后端新增 `lowcode_material` 元数据（租户/平台级：`key`、`name`、`category`、`control`、`propsSchema`（属性定义 JSON）、`version`、`status`），管理端查询接口 `GET /admin-api/v1/lowcode/materials`；前端 `FieldPalette` 从接口加载物料（内置物料默认兜底）；`SchemaJsonValidator` 校验 `customRender` 命中已发布物料键；发布前校验未注册物料直接阻断。
2. 设计器交互：拖拽排序（HTML5 DnD 或现有依赖，不新增重依赖）、撤销/重做（历史栈，快捷键）、复制/粘贴字段、字段分组与栅格布局（`layout` 扩展需双端白名单）、多选删除；页面设计器列/搜索/行操作/工具栏支持拖拽排序。
3. 属性面板补全：`custom` 控件的 `customRender` 选择、`options` 可视化编辑（含远程选项配置）、`rules` 可视化编辑（required/pattern/validator/min/max）、`visibleWhen` 条件配置（C5 表达式）。
4. 设计器内「预览运行期」：调用 `FormRuntime`/`SchemaPage` 非预览模式加载真实数据（需权限）或继续 mock 数据双模式。

### C5 表达式/联动与国际化、响应式（LC-M4、LC-13、LC-M10）

1. **结构化条件表达式（不使用 `eval`/`new Function`）**：定义 JSON AST 白名单，例如 `{ "op": "eq|ne|gt|gte|lt|lte|in|contains|and|or|not", "left": {"field":"status"}, "right": {"value":1} }`；支持字段级 `visibleWhen`/`disabledWhen`/`requiredWhen`、计算字段 `compute`（白名单函数：`concat/upper/lower/sum/avg/dateAdd/formatDate` 等）与校验规则扩展；后端 `SchemaJsonValidator` 按 AST 白名单校验，前端 `expression.ts` 纯函数求值；设计器提供条件/公式可视化编辑。
2. **i18n**：Schema 文案字段支持 `*Key` 形式（`titleKey`/`labelKey`/`placeholderKey`/`messagesKey`/`options[].labelKey`），运行期按当前语言从 i18n 资源解析，缺失回退原文；设计器提供「文案/键」切换；后端校验 `*Key` 长度与字符集。
3. **响应式/主题**：Schema 支持栅格宽度（`span`）与断点布局（`layout`）；运行时在窄屏折叠为单列；主题 token 复用现有 Element Plus 变量，不新增主题系统。

### C6 可视化流程设计器（LC-M2）

1. 前端新增 `views/workflow/designer/index.vue`（或改造定义页）：基于 DAG JSON 的可视化编辑——节点列表/画布（可先用 SVG/绝对定位实现拖拽连线，不引入重型流程引擎）、节点属性面板（类型、名称、审批人、条件、`formCode`）、连线条件、校验（调用后端 `POST /api/v2/workflow-definitions/{id}/validate`）、保存/发布；保留「高级 JSON」兜底。
2. 后端工作流 DAG 校验补充节点字段校验（节点 `formCode` 长度/字符集、节点类型白名单、连线引用存在性），返回结构化错误列表。
3. 任务办理页集成 `FormRuntime`（C3）。
4. 单测 + E2E（route mock）：创建流程→拖拽/配置节点→绑定表单→校验→发布→发起任务→填写表单→完成。

### C7 批次 C 验证

- 后端：受影响模块 `mvnd verify`；新增迁移双库；动作/表达式/物料/流程 DAG 校验单测。
- 前端：新增组件与引擎单测（`expression.spec.ts`、`FormRuntime.spec.ts`、`workflow-designer.spec.ts` 等）；`lint`/`format:check`/`vitest`/`build`。
- 文档：规格与记录落位 `docs/specs/`、`docs/records/`，索引同步。

## 6. 批次 D：数据建模与代码生成闭环（中长期）

### D1 数据模型设计器与通用数据能力（LC-M1）

1. **元数据模型**（system 域，新增迁移）：
   - `lowcode_data_model`：`code`、`name`、`physical_table`、`status`、`version`、`tenant_id`；
   - `lowcode_data_field`：`model_id`、`field_code`、`label`、`type`（string/text/number/decimal/boolean/date/datetime/json/enum）、`length`、`precision`、`nullable`、`default_value`、`enum_options`、`indexed`、`sort`；
   - `lowcode_data_relation`：`model_id`、`field_code`、`target_model_code`、`relation_type`（many-to-one/one-to-many）。
2. **DDL 生成与变更**：设计器保存元数据 → 生成 MySQL/PostgreSQL DDL（含 `tenant_id`、`deleted`、乐观锁 `version`、审计时间）→ 以 Flyway 迁移文件形式产出到「低代码数据域」或由受控执行器建表；变更采用增量 ALTER（只加列/索引，不删列，删除走逻辑停用），生成前做 dry-run 与冲突检查。
3. **通用数据 API**（二选一，建议先做 A）：
   - **A（推荐，安全可控）**：通用数据 API 仅操作「低代码数据模型」登记的表，按模型元数据动态生成 CRUD（`/admin-api/v1/lowcode/data/{modelCode}`），使用独立服务/仓储层 + 参数白名单校验 + 租户拦截 + 权限码 `lowcode:data:{modelCode}:{read|create|update|delete}`；禁止任意 SQL/表名。
   - **B（代码生成优先）**：从模型元数据调用 `apex-generator` 生成独立 DDD 模块代码与迁移，走正常构建发布；不提供运行期动态表操作。
   - 决策建议：若目标是「业务人员可自建数据表」，选 A 并严格白名单；若目标是「开发提效」，选 B 并打通生成器。
4. 表单/页面设计器可从数据模型导入字段（生成 `form`/`columns` 初始配置），`dataSource` 自动指向通用数据 API。

### D2 代码生成闭环（LC-M9）

1. 扩展 `apex-generator`：新增输入模式 `--from-lowcode`，读取低代码导出包（表单/页面/数据模型）生成后端 DDD 代码、双库迁移、前端页面 schema 与注册；输出预览（dry-run diff）与写入清单。
2. 生成结果遵循仓库编码红线（RouterFunction/Handler、构造器注入、MapStruct、Lombok、Javadoc、OpenAPI 注解），生成后自动跑 Spotless 校验。
3. 管理端「生成任务」记录（复用 system 既有 `GenConfig/GenTask/GenArtifact`），产物可下载、可回滚（仅生成新文件，不覆盖用户已改文件，冲突列清单）。

### D3 模板/应用资产库（LC-M8 扩展）

1. 应用模板：页面 + 表单 + 数据模型 + 菜单权限的组合包；「从模板创建应用」一键实例化到当前租户（编码加前缀、权限自动登记）。
2. 资产市场最小版：平台级模板列表（内置 + 租户发布），支持复制到租户。

### D4 批次 D 验证

- 迁移双库、DDL 生成快照测试（MySQL/PostgreSQL）、通用数据 API 租户/权限/注入防护测试；生成器单测与端到端生成编译测试。
- 前端设计器与数据模型页面单测/E2E（route mock）。

## 7. 批次 E：持续质量与运营

1. **指标与可观测（LC-M11）**：低代码发布/回滚次数、运行期 Schema 加载失败率、数据源调用成功率/耗时、表单提交失败率；接入现有 Micrometer/Actuator 与 Prometheus 告警规则。
2. **真实全栈 E2E（LC-17）**：在既有 Compose/集成测试环境增加低代码全链路用例（创建→设计→发布→动态路由→数据源 CRUD→权限 403→回滚），不再仅 route mock；至少纳入 nightly/发布前验证。
3. **安全基线**：对 `schemaJson` 做 fuzz/超大对象/编码绕过测试；数据源白名单与权限绑定回归；CSP 与前端 XSS 检查。
4. **性能基线**：Schema 加载与渲染耗时、发布清单大小、缓存命中率；压测报告归档 `docs/06-testing/`。
5. **AI 辅助（可选，LC-M12）**：自然语言生成表单/页面/流程草案并落入设计器草稿（不自动发布），需单独评审模型调用与数据安全。

## 8. 契约与迁移清单（跨批次汇总）

| 类型 | 变更 | 兼容性 |
| --- | --- | --- |
| DB 迁移 | system `V95`（逻辑删除归一 + 页面路由唯一索引）、`V96`（发布快照表 + 存量回填）；后续按批次递增，MySQL/PostgreSQL 成对 | 只增表/列/索引与数据归一，不改历史迁移字节 |
| 接口新增 | `POST /{forms|pages}/{id}/validate`、`GET /forms/published`、版本历史/差异/回滚、导入导出、clone、物料、数据源等 | 新增端点，不影响既有 17 端点 |
| 接口字段新增 | 发布响应 `releaseVersion`、`by-code`/`published` 返回 `releaseVersion`、工作流详情 `formCode`、任务/实例 `formData` | 新增可空/附加字段，向后兼容 |
| 权限码 | 运行期只读权限 `lowcode:runtime:read`（或已登录可读）；页面专属权限自动登记；数据模型权限 `lowcode:data:*` | 同步 `sys_permission` 种子与前端权限常量 |
| Schema 白名单 | `dataSource.operations.*.permission`、`actions`、`optionsSource`、`visibleWhen`/`compute` 表达式 AST、`*Key`、`layout` | 双端同步升级；旧 Schema 无需迁移（缺省语义不变） |

## 9. 假设与待确认决策

1. **范围档位**：建议本期执行 **A + B**；C 做 **C-MVP（C1–C4）**；C5–C6、D、E 按需立项。请业主确认档位。
2. **数据建模路线（D1）**：通用动态数据 API（A，风险高但体验完整）还是代码生成（B，安全但与低代码运行期弱相关），需产品定位确认；默认推荐先 B 后 A。
3. **运行期只读权限**：`by-code` / `published` 是否放开为「已登录即可读」，或保留 `lowcode:*:read` 并由管理员授予所有角色；默认按「已登录可读已发布 Schema，草稿仍受管理端权限保护」设计。
4. **发布与菜单**：低代码页面是否强制登记 `sys_menu`，或允许仅路由不入菜单；默认提供可选登记。
5. **工作流表单跨服务**：默认由前端经网关调用 system 运行期只读接口获取表单 Schema；若要求服务端聚合，则新增 system 内部签名接口（工作量增加）。
6. **不引入新依赖**：设计器拖拽/撤销重做、流程画布优先用现有 Vue/Element Plus 能力实现；如确需新依赖，单独评审并记录。
7. 所有批次按仓库治理执行：先登记任务盘（建议 `BE-119+` / `FE-041+`）、建分支、独立 R5 复核、`verify` 门禁、文档索引与记忆台账；未获授权不提交/推送。

## 10. 验证命令与门禁

```bash
# 后端（在 /Users/work/apex-scaffold）
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-system,:apex-workflow,:apex-system-service,:apex-workflow-service -am verify
# 全量门禁
mvnd -T4 -B clean verify
bash scripts/governance/verify-docs.sh --strict
bash scripts/governance/audit-backend-rules.sh --strict

# 前端（在 /Users/work/apex-admin-web）
npm run lint
npm run format:check
npx vitest run
npm run test:e2e
npm run build
```

**通过标准**：后端受影响模块与全量 `verify` BUILD SUCCESS、Failures 0 / Errors 0；前端 lint/format/vitest/build 通过；新增迁移双库版本集合一致；文档门禁与链接检查通过；每批次独立 R5 复核 `APPROVE` 或 `APPROVE_WITH_NITS` 且必须修清零。

## 11. 回滚方案

- **代码**：按批次 `git revert <commit>`（禁止 `reset --hard`/`push -f`）；后端与前端各自回滚。
- **数据**：新增表/索引/快照表保留无副作用；如需回收走新版本迁移，不改已执行迁移；`V95` 逻辑删除归一不可逆但等价（已删记录 `deleted=id` 仍为已删），回滚代码后需保留 `deleted=id` 语义（兼容 `@TableLogic` 非 0 即删），无需回退数据。
- **配置**：A2 数据源前缀白名单新增配置项默认 fail-closed，上线前需按租户业务接口清单配置；回滚时保留配置项并回退代码。
- **契约**：新增字段/端点为向后兼容增量；回滚后旧前端忽略新增字段即可。

## 12. 执行顺序与任务拆分建议

| 批次 | 后端任务 | 前端任务 | 依赖 |
| --- | --- | --- | --- |
| A | BE-119 逻辑删除/路由唯一/输入边界/发布校验/语义校验/物料校验/工作流接口 | FE-041 事件透传与提示、物料补齐、`formCode` 选择、发布前校验、工作流 `formCode` | 无 |
| B | BE-120 发布快照/历史/差异/回滚/权限自动登记/菜单整合/缓存下推/导入导出 | FE-042 版本历史/差异/回滚 UI、菜单整合适配、权限码选择、缓存 | A |
| C-MVP | BE-121 动作模型/数据源注册/字典/独立表单运行期/流程任务表单/物料中心/节点表单 | FE-043 动作执行、数据源/字典配置、FormRuntime、流程任务表单、物料面板、拖拽/撤销 | A、B |
| C-Full | BE-122 表达式 AST/流程 DAG 节点校验/主题字段 | FE-044 表达式/联动编辑器、i18n、响应式、流程可视化设计器 | C-MVP |
| D | BE-123 数据模型元数据/通用数据 API 或生成器联动/模板资产 | FE-045 数据模型设计器/模板创建 | C |
| E | BE-124 指标/真实 E2E/安全与性能基线 | FE-046 E2E 与体验 | 持续 |

> 每批次启动前：在 `docs/tasks/project-tasks.md` 登记任务卡（含写入范围、禁止触碰、验收命令、租约），并在 `docs/records/` 留执行记录；本方案本身仅待确认，不视为已执行。
