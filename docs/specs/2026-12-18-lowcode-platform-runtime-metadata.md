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
