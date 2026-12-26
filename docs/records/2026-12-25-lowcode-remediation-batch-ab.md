# 2026-12-25 低代码平台评审整改记录（批次 A + B）

> **对应评审**：[2026-12-25 低代码平台标准符合性评审报告](../reviews/2026-12-25-lowcode-platform-review.md)
> **对应方案**：[2026-12-25 低代码平台评审整改方案](../plans/2026-12-25-lowcode-platform-remediation-plan.md)
> **执行范围**：业主确认「按 A+B 批次开始整改」；后端 `apex-scaffold` + 前端 `apex-admin-web`；未提交、未推送。
> **关联任务**：BE-119（见 [任务大盘](../tasks/project-tasks.md)）。

## 1. 批次 A（缺陷与安全修复、契约对齐）

| 项 | 问题 | 落地内容 | 主要文件 |
| --- | --- | --- | --- |
| A1 | LC-01 逻辑删除唯一键冲突 | `FormSchemaMapper`/`PageSchemaMapper` 新增 `softDeleteById`（`deleted = id`）；仓储 `deleteById` 改调自定义软删；V95 双库归一存量 `deleted=1` 为 `id` | `infrastructure/persistence/mapper/{Form,Page}SchemaMapper.java`、`repository/{Form,Page}SchemaRepositoryImpl.java`、`V95__lowcode_logical_delete_and_route_unique.sql`（MySQL/PG） |
| A2 | LC-02 数据源越权风险 | 新增 `apex.lowcode.datasource.allowed-prefixes`（默认空 fail-closed）与固定禁止前缀；`SchemaJsonValidator` 校验允许/禁止前缀；`dataSource.operations.*` 支持 `permission`；前端运行期校验用户权限、无 `permission` 仅允许 GET | `domain/model/lowcode/LowCodeDataSourceProperties.java`、`SchemaJsonValidator.java`、前端 `schema.ts`/`schemaParser.ts`/`lowcodeDataSource.ts` |
| A3 | LC-03 自定义动作静默无效 | `SchemaPage.vue` 透传 `@toolbar`/`@row-action`；`render.vue` 对未配置执行器的 key 弹出 `ElMessage.warning` | 前端 `SchemaPage.vue`、`views/lowcode/render.vue` |
| A4 | LC-06/LC-07 输入边界与发布校验 | `PageSchemaRequest`：`routePath` 必填/格式/200、`perms` ≤100、`schemaJson` ≤262144；页面路由租户内唯一（V95 唯一索引 + 服务校验）；页面 `formCode` 必须存在且已发布；非占位 `perms` 必须存在于 `sys_permission`；新增 `POST /{forms|pages}/{id}/validate` | `PageSchemaRequest.java`、`FormSchemaRequest.java`、`{Form,Page}SchemaService.java`、`{Form,Page}SchemaHandler.java`、`LowCodeRouter.java` |
| A5 | LC-08/LC-17 Schema 语义校验与双端契约 | 唯一 `prop`/`key`/选项与状态值、`min<=max`、`pattern` 可编译、`defaultValue` 类型匹配、数组/选项层级上限、URL 占位符仅 `{id}`/`{<idField>}`；前后端共享夹具 `lowcode-schema-cases.json` 与契约测试 | `SchemaJsonValidator.java`、前端 `schemaParser.ts`、`src/test/resources/lowcode-schema-cases.json`、前端 `__tests__/fixtures/lowcode-schema-cases.json`、`SchemaJsonValidatorContractTest.java`、前端 `schema-contract.spec.ts` |
| A6 | LC-10 设计器物料与 `formCode` 选择 | 物料新增 `nullable-number`/`file-upload`/`custom`（`customRender` 必填提示）；页面设计器关联表单选择器（`GET /forms/published`）；发布前校验 UI 展示错误并阻止发布；权限码选择器 | 前端 `designer-model.ts`、`FieldPropertyPanel.vue`、`page-designer/index.vue`、`form-designer/index.vue`、后端 `FormSchemaHandler.published` |
| A7 | LC-04 工作流 `formCode` 接口层 | 前端工作流定义载荷/实体增加 `formCode` 并在定义页提供已发布表单选择；后端启动/任务完成请求支持 `formData`（JSON 对象，≤262144）写入流程实例 `form_data`；实例详情/任务 DTO 增加可空 `formCode`/`formData` | 前端 `types/workflow.ts`、`views/workflow/definition/index.vue`；后端 `WorkflowInstanceDetailDTO`/`WorkflowTaskDTO`、`WorkflowInstanceView`/`WorkflowQueryAdapter`/`WorkflowQueryService`、`StartProcessInstanceRequest`/`CompleteTaskRequest`、`WorkflowHandler`/`WorkflowService` |

## 2. 批次 B（生命周期与治理）

| 项 | 问题 | 落地内容 | 主要文件 |
| --- | --- | --- | --- |
| B1 | LC-05/LC-15/LC-M7 发布快照与历史 | 新增 `lowcode_schema_release`（V96 双库）与页面 `schema_version` 列；发布写 ACTIVE 快照、旧 ACTIVE 置 INACTIVE；下线置 INACTIVE；运行期 `by-code`/`/pages/published` 只读 ACTIVE 快照；已发布允许直接编辑工作副本；新增 releases/release/diff/rollback 端点与 `releaseVersion` 字段；前端版本历史抽屉、只读快照、差异列表、回滚确认 | `SchemaReleaseEntity/PO/Mapper/Converter/Repository`、`LowCodeReleaseService`、`{Form,Page}SchemaService`、`LowCodeRouter`、`V96__create_lowcode_schema_release.sql`（MySQL/PG）；前端 `ReleaseHistoryDrawer.vue`、`api/lowcode.ts`、列表与设计器 |
| B2 | LC-06/LC-11 权限码治理 | 发布校验 `perms` 存在性；空 `perms` 或占位 `lowcode:page:{code}:view` 自动幂等登记 `sys_permission` 并绑定管理员角色（id=1 且 code=ADMIN）；前端权限码检索多选 | `LowCodeGovernanceRepository`/`Impl`、`PageSchemaService`；前端设计器权限选择器 |
| B3 | 页面菜单与路由冲突 | 页面元数据新增菜单登记配置（`registerMenu`/`menuParentId`/`menuSort`/`menuVisible`，V97 增加 `menu_id` 等 5 列）；发布时幂等写入/更新 `sys_menu`（`component=lowcode/render`、`path=routePath`、`perms` 取页面权限首项）并回写 `menuId`，下线停用隐藏、删除逻辑删除、回滚同步；前端动态路由按 `routePath` 将低代码菜单绑定 `pageCode`/`lowcodePage`/页面权限，未发布菜单路由移除，非低代码菜单冲突仍告警 | 后端 `LowCodeGovernanceRepository`/`Impl`、`PageSchemaService`、`PageSchemaPO/Entity/DTO/Request/Assembler`、V97；前端 `router/dynamic.ts`、`views/lowcode/page/index.vue`、`api/lowcode.ts` |
| B4 | 版本头/缓存与租户下推 | `by-code` 与 `/pages/published` 返回 `ETag` + `Cache-Control: no-cache`，`If-None-Match` 命中返回 304；前端按 `releaseVersion` 缓存已发布表单/页面 schema；`findPublished`/`findPublishedList` 租户条件下推到 SQL | `BaseHandler.buildSuccessWithEtag`、`{Form,Page}SchemaHandler`、`{Form,Page}SchemaRepositoryImpl`；前端 `api/lowcode.ts` 客户端缓存 |
| B5 | 导出/导入/克隆/模板 | 新增 `GET /export`、`POST /import`（`NEW`/`OVERWRITE_DRAFT`）、`GET /templates`、`POST /{forms|pages}/{id}/clone`；前端列表克隆操作与「从模板创建」入口；新增 `/lowcode/package` 导入导出管理页（导出多选/手工编码、JSON 预览/复制/下载；导入粘贴/上传 JSON、模式选择、结果计数与冲突/告警展示；模板列表与 JSON 预览），V98 登记菜单（id=7230） | `LowCodePackageService`、`LowCodePackageHandler`、`LowCodeRouter`、V98；前端 `views/lowcode/package/index.vue`、`router/dynamic.ts`、`api/lowcode.ts`、表单/页面列表 |
| B6 | 验证 | 见第 4 节 | — |

## 3. 新增/变更接口与迁移

### 3.1 新增接口（前缀 `/admin-api/v1/lowcode`）

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/forms/{id}/validate`、`/pages/{id}/validate` | `lowcode:form:update` / `lowcode:page:update` | 返回 `{valid, errors:[{path,message}]}` |
| GET | `/forms/published` | `lowcode:form:read` | 已发布表单摘要 `[{code,name,version,releaseVersion}]` |
| GET | `/{forms|pages}/{id}/releases` | `lowcode:*:read` | 版本历史摘要 |
| GET | `/{forms|pages}/{id}/releases/{version}` | `lowcode:*:read` | 指定版本快照 |
| GET | `/{forms|pages}/{id}/releases/diff?from=&to=` | `lowcode:*:read` | JSON 路径差异（`ADDED/REMOVED/CHANGED`） |
| POST | `/{forms|pages}/{id}/rollback/{version}` | `lowcode:*:publish` | 以历史快照生成新版本 |
| POST | `/{forms|pages}/{id}/clone` | `lowcode:*:create` | 克隆为草稿 |
| GET | `/export?codes=form:a,page:b` | `lowcode:form:read` | 导出工作副本包 |
| POST | `/import` | `lowcode:form:create` | 导入包（`NEW` / `OVERWRITE_DRAFT`） |
| GET | `/templates` | `lowcode:form:read` | 内置表单/页面模板 |

兼容性：既有 17 个端点路径与方法不变；`FormSchemaDTO`/`PageSchemaDTO` 新增 `releaseVersion`（页面新增 `version`），`PublishedPageDTO` 新增 `releaseVersion`/`formCode`，均为新增可空字段；`GET /forms/by-code/{code}`、`GET /pages/by-code/{code}` 语义改为读取 ACTIVE 快照。

### 3.2 迁移（MySQL / PostgreSQL 成对）

- `V95__lowcode_logical_delete_and_route_unique.sql`：存量已删记录 `deleted = id`；页面路由唯一索引 `uk_lowcode_page_schema_tenant_route (tenant_id, route_path, deleted)`（存在重复路由时迁移直接失败，不静默覆盖）。
- `V96__create_lowcode_schema_release.sql`：页面 `schema_version` 列；`lowcode_schema_release` 表与唯一/状态索引；存量已发布表单/页面回填 ACTIVE 快照（`NOT EXISTS` 幂等，回填 id 使用 `900000000/910000000 + 原 id`）。
- `V97__lowcode_page_menu_binding.sql`：`lowcode_page_schema` 新增 `menu_id`、`menu_enabled`、`menu_parent_id`、`menu_sort`、`menu_visible`。
- `V98__register_lowcode_package_menu.sql`：`sys_menu` 新增「导入导出」菜单（id=7230，父级 7225，`lowcode/package/index`，`lowcode:form:read`）并重算 `platform-full` 套餐 `menu_ids`。

## 4. 验证结果

| 范围 | 命令 | 结果 |
| --- | --- | --- |
| 后端受影响模块 | `source scripts/build/init-build-env.sh && mvnd -T4 -B -pl :apex-system,:apex-workflow -am verify`；`mvnd -T4 -B -pl :apex-system-service,:apex-workflow-service verify` | 两次均 `BUILD SUCCESS`；`apex-system` Failsafe 23 completed / 0 failures / 0 errors / 5 skipped（含 `SystemDualDatabaseMigrationIntegrationTest`，真实 MySQL 9 + PostgreSQL 15 执行 V1–V96）；`apex-workflow`、`apex-system-service`、`apex-workflow-service` 单测与 Failsafe 全部通过 |
| 后端专项（契约/语义） | `mvnd -T4 -B -pl :apex-system test -Dtest='SchemaJsonValidatorContractTest,SchemaJsonValidatorTest,FormSchemaServiceTest,PageSchemaServiceTest,FormSchemaHandlerTest,PageSchemaHandlerTest'` | 通过（含共享夹具 18 个用例：表单 9 + 页面 9） |
| 后端 PMD/Spotless | `mvnd -T4 -B -pl :apex-system,:apex-workflow test-compile pmd:check -DskipTests` | BUILD SUCCESS（0 违规）；`spotless:check` 通过 |
| 前端 | `cd /Users/work/apex-admin-web && npm run lint && npm run format:check && npx vitest run && npm run build` | lint 0 error（32 既有 warning）；format:check 通过；93 测试文件 / 850 用例通过；build 通过 |
| 文档治理 | `bash scripts/governance/verify-docs.sh --strict`、`bash scripts/governance/audit-backend-rules.sh --strict`、`bash scripts/ci/check-doc-links.sh`、`git diff --check` | `verify-docs --strict` 0 项问题；`audit-backend-rules --strict` 无阻断；`check-doc-links` 4773 链接 0 断裂；`git diff --check` 无空白错误 |

### 执行结果

- 后端 `verify`：首次组合执行时 `apex-system`（08:31）与 `apex-workflow` 均 `SUCCESS`，`apex-workflow-service` 的 `WorkflowOperationLogAspectTest` 因新增 5 参 `completeTask` 重载导致旧 4 参 Mockito stub 未命中（NPE）失败；已改为 `formData` 为空时继续调用 4 参重载以保持既有行为，复跑 `WorkflowOperationLogAspectTest`（6/6 通过）与 `:apex-system-service,:apex-workflow-service verify` 均 `BUILD SUCCESS`。
- 前端：最终复跑 lint / format:check / vitest（93 文件 850 用例）/ build 全通过。
- 文档治理：最终复跑全部通过（0 项问题 / 0 阻断 / 0 断链 / 无空白错误）。

## 5. 未验证项与已知边界

1. **B3 菜单**：已实现页面发布登记 `sys_menu`、下线/删除同步停用或逻辑删除、回滚同步及前端低代码菜单路由绑定去重；自动登记的菜单仍受全局 `sys_menu` 与租户套餐 `menu_ids` 约束，非 `platform-full` 套餐需在菜单管理中按需授权。另：`sys_menu.perms` 单列仅存页面权限码首项，页面多权限的完整校验仍以页面快照 `perms` 与路由 `meta.perms` 为准。
2. **真实全栈 E2E**：未启动 MySQL/PostgreSQL/Redis 全栈验证浏览器端页面渲染与工作流表单办理闭环；前端组件/页面行为由 Vitest 覆盖，后端迁移与接口由单测/Failsafe 覆盖，真实容器与浏览器端到端仍需后续环境验证。
3. **A2 白名单运行配置**：`apex.lowcode.datasource.allowed-prefixes` 默认空（fail-closed），已在 `apex-system-service/application.yml` 提供 `APEX_LOWCODE_DATASOURCE_ALLOWED_PREFIXES` 占位并在配置文档说明；部署环境须按业务前缀显式注入后页面 `dataSource` 才可用。
4. **A7/C3 表单运行期渲染**：已新增 `FormRuntime.vue`，待办任务办理按任务 `formCode` 加载已发布表单并回填/提交 `formData`，发起流程按流程编码查询定义后按 `formCode` 渲染并提交 `formData`；节点级表单覆盖与流程设计器仍属批次 C 其余项，未实施。
5. **B1 并发与锁**：发布以 `release_version` 唯一索引兜底并映射为「发布冲突，请重试」；未引入额外分布式锁。
6. **B5 导入冲突策略**：`NEW` 模式冲突项跳过并记录在 `conflicts`，`OVERWRITE_DRAFT` 仅覆盖工作副本，不自动发布；导入导出页遵循同一语义。
7. **前端模板/导出导入 UI**：已提供完整导入导出管理页（`/lowcode/package`，V98 菜单）与列表「从模板创建」、克隆入口；导入导出页不包含发布操作。
8. **未提交**：两仓改动均未 `git commit` / `git push`，回滚可按文件 `git checkout`/`git revert` 或单独还原迁移与代码批次。

## 7. 收口补充（2026-12-25 续作）

在批次 A+B 基础上补齐前次未完成项：

| 项 | 补充内容 | 主要文件 |
| --- | --- | --- |
| B3 菜单整合 | 页面菜单登记配置 + 发布幂等写 `sys_menu` / 下线停用 / 删除逻辑删除 / 回滚同步；前端低代码菜单绑定 `pageCode`、去重、未发布菜单移除；页面管理表单增加登记配置与菜单 ID 列 | V97、`LowCodeGovernanceRepository`/`Impl`、`PageSchemaService`、页面 PO/Entity/DTO/Request/Assembler、`router/dynamic.ts`、`views/lowcode/page/index.vue` |
| B5 导入导出页面 | 新增 `/lowcode/package` 页面（导出/导入/模板三页签）与 V98 菜单；补充组件单测 | `views/lowcode/package/index.vue`、`__tests__/package.spec.ts`、V98 |
| 工作流表单闭环 | 新增 `FormRuntime.vue`；待办办理按任务 `formCode` 渲染并提交 `formData`；发起流程按编码查询定义并渲染表单提交 `formData`；API 支持 `formData` 透传 | `components/pro/FormRuntime.vue`、`views/workflow/monitor/PendingTasks.vue`、`views/workflow/monitor/index.vue`、`api/workflow.ts` 及新增测试 |
| A2 运行配置 | `apex-system-service/application.yml` 增加 `APEX_LOWCODE_DATASOURCE_ALLOWED_PREFIXES` 占位（默认空 fail-closed），配置文档补充说明 | `application.yml`、`docs/05-operations/configuration.md` |

### 7.1 验证结果

| 范围 | 命令 | 结果 |
| --- | --- | --- |
| 后端全仓 | `source scripts/build/init-build-env.sh && mvnd -T4 -B clean verify` | `BUILD SUCCESS`（45 个反应堆项目全部 SUCCESS，总耗时 21:33；含 V95–V98 双库迁移、Spotless、PMD、ArchUnit、JaCoCo） |
| 前端 | `npm run lint && npm run format:check && npx vitest run && npm run build` | lint 0 error（32 既有 warning）；format:check 通过；97 测试文件 / 887 用例通过；build 通过 |
| 后端定向 | `mvnd -T4 -B -pl :apex-system test -Dtest='PageSchemaServiceTest,PageSchemaHandlerTest,FormSchemaServiceTest,SchemaJsonValidatorContractTest,SchemaJsonValidatorTest'`；`-Dtest='*ArchTest,*ArchGuardTest'`；`spotless:apply`、`pmd:check` | 103 用例通过；11 项架构测试通过；Spotless 与 PMD 通过 |
| 文档治理 | `verify-docs.sh --strict`、`audit-backend-rules.sh --strict`、`check-doc-links.sh`、`git diff --check` | `verify-docs --strict` 0 项问题；`audit-backend-rules --strict` 无阻断；`check-doc-links` 4774 链接 0 断裂；两仓 `git diff --check` 无空白错误 |

## 6. 回滚方式

- 后端：按提交回滚（建议拆为「批次 A 安全/校验」「批次 B 快照/生命周期」「文档」三类）；迁移 V95/V96 为向前迁移，已执行环境回滚需按数据库备份恢复或编写反向补偿脚本（不修改历史迁移）。
- 前端：`git revert` 对应提交；`lowcodeDataSource` 权限校验、版本历史抽屉、模板入口均为独立文件改动，可按文件回退。
- 配置：A2 白名单通过配置关闭/开启；回退代码后 `dataSource` 校验恢复旧同源白名单行为。
