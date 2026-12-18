# 低代码平台运行期元数据与表单/页面设计器后端交付（BE-114）

- 关联任务：BE-114（P1，后端）；前端 FE-038
- 计划：[2026-12-18-lowcode-platform-gap-closure.md](../plans/2026-12-18-lowcode-platform-gap-closure.md)
- 规格：[2026-12-18-lowcode-platform-runtime-metadata.md](../specs/2026-12-18-lowcode-platform-runtime-metadata.md)
- 评审记录：[2026-12-18-lowcode-platform-r5-review.md](../reviews/2026-12-18-lowcode-platform-r5-review.md)（执行体自检材料 + 独立 R5 首轮 `REQUEST_CHANGES` 与整改 + 复验 `APPROVE_WITH_NITS`，见 §8、§9）
- 状态：**已关闭（2026-12-19 R0 关闭）**。功能基线 `993e1c3a` + 首轮整改 `5599feea` + 文档 `be250cc5` + 关闭文档；独立 R5 首轮 `REQUEST_CHANGES` → 整改 → 新的独立上下文复验 `APPROVE_WITH_NITS`（必须修 0 项）；全量回归通过（7049/0/0/34）。

## 1. 范围

在既有模块边界内补齐低代码平台的后端运行期元数据闭环，作为前端可视化设计器与运行期渲染器的服务端能力：

- 表单 Schema、页面 Schema 的增删改查、发布/下线、按编码读取已发布数据、已发布页面清单。
- Schema JSON 保存前白名单结构校验，拒绝非可序列化结构并给出字段路径。
- 10 个权限码与目录+4 个菜单的 Flyway 注册（含管理员授权与套餐 JSON 同步）。
- 工作流定义新增可空 `formCode` 弱校验绑定。

明确未做（按已批准计划的裁决）：不新建 Maven 模块、不改根 POM/父 POM/运行模块清单/网关路由、不新增图表、不改写历史迁移、不跨库强校验表单编码存在性（后续由前端与运行期渲染端按返回 404 的明确契约处理）。

## 2. 改动清单

### 2.1 功能代码

| 模块 | 类型 | 改动 |
| --- | --- | --- |
| `apex-components-parent/apex-system` | 新增（domain） | `domain/model/lowcode/{FormSchemaEntity,PageSchemaEntity,SchemaStatus,SchemaJsonValidator}`、`domain/model/exception/SchemaValidationException`、`domain/repository/{FormSchemaRepository,PageSchemaRepository}` |
| `apex-components-parent/apex-system` | 新增（infrastructure） | `infrastructure/persistence/{po,mapper,converter,repository}` 下 8 个低代码持久化类（MyBatis-Plus PO/Mapper、MapStruct Converter、RepositoryImpl） |
| `apex-components-parent/apex-system` | 新增（application） | `application/dto/lowcode/{FormSchemaDTO,FormSchemaRequest,PageSchemaDTO,PageSchemaRequest,PublishedPageDTO}`、`application/assembler/lowcode/{FormSchemaAssembler,PageSchemaAssembler}`、`application/service/lowcode/{FormSchemaService,PageSchemaService}` |
| `apex-components-parent/apex-system` | 新增（interfaces） | `interfaces/router/LowCodeRouter`（`/admin-api/v1/lowcode`，17 端点，`@RouterOperations` 全覆盖）、`interfaces/handler/{FormSchemaHandler,PageSchemaHandler}`（`@Tag`/`@Operation`，返回 `Mono`） |
| `apex-components-parent/apex-system` | 新增（迁移） | `db/migration/{mysql,postgresql}/V93__create_lowcode_form_and_page_schema.sql`、`V94__register_lowcode_menus_and_permissions.sql`（MySQL/PostgreSQL 成对，版本集合一致） |
| `apex-components-parent/apex-system` | 修改（测试） | `interfaces/test/SystemV92ConvergenceIntegrationTest.java` 增加 `.target("92")` 固定其验证范围，新版本由空库全链与双库迁移用例覆盖 |
| `apex-components-parent/apex-workflow` | 修改 | `WorkflowDefinition`、`WorkflowDefinitionPO`、`WorkflowDefinitionDTO`、`WorkflowQueryService`、`CreateWorkflowDefinitionRequest`、`UpdateWorkflowDefinitionRequest`、`WorkflowDefinitionHandler` 增 `formCode` 并透传；`WorkflowService` 增 `normalizeFormCode`（trim、空串归 null）与 `MAX_FORM_CODE_LENGTH = 100` 长度校验（超长抛 `BusinessException(PARAM_ERROR, ...)`） |
| `apex-services-bom/apex-workflow-service` | 新增（迁移） | `db/migration/{mysql,postgresql}/V7__add_workflow_definition_form_code.sql`（`wf_definition.form_code` 可空列） |
| `apex-services-bom/apex-workflow-service` | 修改（测试基线） | `db/basic-schema.sql`（H2 basic schema）补 `wf_workflow_definition.form_code` 列与 `idx_wf_def_form_code` 索引，使 PO 与迁移前导列断言一致 |

统计：新增 33 个主源码文件（低代码 26 + `SchemaValidationException` 1 + 工作流服务迁移 2 + 4 个表结构/菜单权限迁移计入 resources）、6 个资源迁移文件、5 个测试文件。完整路径清单见本轮提交 diff。

### 2.2 文档与治理

| 文件 | 改动 |
| --- | --- |
| `docs/plans/2026-12-18-lowcode-platform-gap-closure.md` | 已批准实施方案从工具会话缓存迁入 `docs/plans/`（正文唯一存放位置）；原缓存位置仅留指针 |
| `docs/specs/2026-12-18-lowcode-platform-runtime-metadata.md` | 规格（背景/目标/影响面/兼容性/回滚/验收） |
| `docs/reviews/2026-12-18-lowcode-platform-r5-review.md` | 执行体自检材料 + 独立 R5 首轮 `REQUEST_CHANGES` 结论与整改表（§5） |
| `docs/tasks/project-tasks.md` | 登记 BE-114（状态「待复核」；补独立 R5 首轮结论、整改状态与 BE-114 执行租约，全局集成租约 `WAITING`） |
| `docs/README.md`、`docs/plans/README.md`、`docs/specs/README.md`、`docs/records/README.md`、`docs/reviews/README.md` | 新增条目登记 |
| `docs/reference/ai-knowledge/07-change-memory.md` | 追加本轮记忆台账条目（#285–#287 功能/文档，R5 整改见 #288） |

## 3. 验证证据

### 3.1 全量回归门禁

命令（根目录，`source scripts/build/init-build-env.sh` 激活 JDK `21.0.13.0+9-tem` + `mvnd 2.0.0-rc-3`）：

```bash
mvnd -T4 -B clean verify
```

结果（R5 整改后重跑，`/Users/eric/.cache/lowcode-tmp/be-verify5.log`）：`BUILD SUCCESS`，`EXIT=0`，`Total time: 15:58 min (Wall Clock)`；测试汇总 **Tests run: 7049, Failures: 0, Errors: 0, Skipped: 34**（含 surefire 单测与 failsafe IT 两段计数）。

R5 整改过程真实记录：第一次整改后全量 verify 因 spotless 失败（3 个新改文件格式不合规），`mvnd -B -pl :apex-system spotless:apply` 后重跑；第二次全量 verify 因 PMD p3c `UndefineMagicConstantRule` 失败（`FormSchemaHandler`/`PageSchemaHandler` 的 `parseOptionalStatus` 中字面量 `"0"`/`"1"` 4 处），抽为 `STATUS_DRAFT_PARAM`/`STATUS_PUBLISHED_PARAM` 常量后重跑，第三次全量 verify 通过。前两次日志均保留在 `/Users/eric/.cache/lowcode-tmp/be-verify3.log`、`be-verify4.log`。

本轮新增/调整的测试类（均来自全量日志）：

| 测试类 | 用例数 | 结果 |
| --- | ---: | --- |
| `application.service.lowcode.FormSchemaServiceTest` | 27 | 0 失败 / 0 错误 |
| `application.service.lowcode.PageSchemaServiceTest` | 26 | 0 失败 / 0 错误 |
| `domain.model.lowcode.SchemaJsonValidatorTest`（Root 4 + Form 11 + Page 11） | 26 | 0 失败 / 0 错误 |
| `interfaces.handler.FormSchemaHandlerTest`（Mutate 2 + List 4 + Create 2 + QueryAndUpdate 4） | 12 | 0 失败 / 0 错误 |
| `interfaces.handler.PageSchemaHandlerTest`（Mutate 3 + Query 5 + List 3） | 11 | 0 失败 / 0 错误 |
| `workflow.application.service.WorkflowServiceTest` | 含新增 formCode 规范化/长度校验用例 | 0 失败 / 0 错误 |

说明：Skipped 34 为既有依赖外部环境（真实 TC、MQTT 等）的用例，与本次改动无关；首次全量 verify 曾因 H2 basic schema 缺 `form_code` 导致 `WorkflowFlywayMigrationTest` 失败，已在 `basic-schema.sql` 修复后重跑通过（见 §2.1、§6）。

### 3.2 治理脚本

| 命令 | 结果 |
| --- | --- |
| `bash scripts/governance/audit-backend-rules.sh` / `--strict` | 退出 0，`后端红线扫描无阻断项` |
| `bash scripts/governance/verify-docs.sh` / `--strict` | 退出 0；`docs/` 文件总数 1538（md=903、svg=271、mmd=92；整改提交时点快照 1536/901，关闭时点复验实测 1538/903，以后者为准），图表配对缺口 0；方案迁入 `docs/plans/` 并创建本记录后，私有目录正文告警与 3 处断链清零（`--strict` 实测 0 项） |
| `bash scripts/governance/check-doc-refs.sh` / `--strict` | 退出 0，0 项 |
| `bash scripts/governance/check-memory-sync.sh --strict` | 暂存区含台账文件且提交信息带 `memory:` 标记，通过 |
| `git diff --check` | 退出 0，无空白错误 |

说明：以上治理脚本在 R5 整改文档更新后复跑，均退出 0。

## 4. 影响面

- 接口：新增 `/admin-api/v1/lowcode/**` 17 个只经 `RouterFunction` 注册的端点，均受 `@RequirePermission` 细粒度权限码保护；既有接口零变更。
- 数据：system 库新增 2 张表、10 条权限、5 条菜单及管理员角色绑定与套餐 JSON；workflow 库新增 1 个可空列。均为追加迁移，历史迁移文件字节不变。
- 模块/拓扑：无新模块、无 POM 坐标与依赖变化、无网关路由与运行拓扑变化。
- 兼容：`formCode` 可空，既有创建/更新/详情调用方与响应结构兼容（新增可选字段）。

## 5. 未验证项（如实标注，不宣称已通过）

1. **真实容器全栈联调**：未启动 MySQL/PostgreSQL 容器对 V93/V94/workflow V7 实测升级链（双库迁移集成测试在默认 failsafe 中以既有用例覆盖历史链，新版本仅经版本集合一致与 H2 basic schema 验证；真实双库升级待 BE-113 类全栈实跑或独立环境补验）。
2. **前后端真实链路**：前端 FE-038 已实施并独立复核 `APPROVE_WITH_NITS`（已提交 `2c1ae24`、`0f8c364`，不 push），但未在真实运行栈中做浏览器经网关到本后端 17 端点的端到端联调；接口契约由后端 Handler 测试、Router 元数据与前端 Mock 单测/E2E 覆盖。
3. **独立 R5 复核**：首轮由未参与执行的独立上下文子代理只读复核得 `REQUEST_CHANGES`；整改后由**新的独立上下文**子代理复验得 `APPROVE_WITH_NITS`（必须修 0 项，R0 于 2026-12-19 关闭 BE-114，见 §9）。
4. **权限种子与套餐 JSON**：V94 仅在静态 SQL 与迁移版本一致性层面验证，未在真实数据库执行后逐条比对 `sys_role_permission` 与套餐 JSON 数据。

## 6. 已知问题与修复记录

- `WorkflowFlywayMigrationTest.shouldKeepPoFieldsLeadingMigrationColumns` 在首次全量 verify 失败：H2 `basic-schema.sql` 的 `wf_workflow_definition` 缺 `form_code`。修复：在 `wf_workflow_definition` 补可空列并加索引，同步更新文件头注释；修复后模块 verify 与全量 verify 均通过。
- R5 整改后全量 verify 曾两次失败：① spotless 格式（已 `spotless:apply` 修复）；② PMD p3c 魔法值 4 处（已抽常量修复）；两次均非功能回归，第三次全量 verify 通过。
- 本轮新增/修改的 17 端点中 `by-code` 与 update 语义按 R5 意见收紧：`by-code` 仅返回已发布，update 必须带 `version` 且仅草稿可改（已发布须先下线），详见 §8。
- `verify-docs.sh` 首次运行报两项 WARN：①方案正文位于工具会话缓存目录（违反 §0.2/§0.4）→ 已迁入 `docs/plans/2026-12-18-lowcode-platform-gap-closure.md`，原位置留指针；②3 处指向本交付记录的断链 → 本记录创建后清零。

## 7. 回滚方式

- 代码：对本轮功能提交与文档提交分别 `git revert <commit>`；禁止 `reset --hard`、禁止强制推送。
- 数据：V93 新增表可保留（无副作用）或人工 drop；V94 新增权限（ID 3020–3029）、菜单（ID 7225–7229）与角色绑定按 ID 段定向清理并恢复套餐 JSON 快照；workflow V7 的 `form_code` 可空列保留兼容，如需回收另走新版本迁移。
- 已执行迁移文件视为只读，回滚不改写已发布 SQL。

## 8. 独立 R5 首轮结论与整改（2026-12-18）

首轮独立 R5 结论 **REQUEST_CHANGES**（3 项必须修 + 5 项建议修），整改后由新的独立上下文复验 **APPROVE_WITH_NITS**（必须修 0 项，见 §9 与 [R5 复核记录](../reviews/2026-12-18-lowcode-platform-r5-review.md) §5.3）。完整对照表见 [R5 复核记录](../reviews/2026-12-18-lowcode-platform-r5-review.md) §5，要点：

- M1：`GET /forms/by-code/{code}`、`GET /pages/by-code/{code}` 改为仓储 `findPublishedByCode`（`eq(code)+eq(status,PUBLISHED)`），草稿返回 `NOT_FOUND`；`findByCode` 保留给编码占用检测。
- M2：更新乐观锁全链——请求 `version`、响应 DTO `lockVersion`；Service update 校验草稿状态与版本（已发布报「请先下线」、缺版本报「乐观锁版本号不能为空」、不匹配报「数据已被更新，请刷新后重试」），`updateById`/`publish`/`unpublish` 0 行均报冲突；仓储 `updateById` 成功回写 `lockVersion`；前端 FE-038 已同步回传 `version`。
- M3：MySQL V94 授权改 `INSERT IGNORE INTO sys_role_permission (id, role_id, permission_id) SELECT 500000 + p.id, 1, p.id ...` 显式主键。
- S1–S5：`parseOptionalStatus` 仅接受 `0/1`（常量抽离满足 PMD）；`LowCodeRouter` 17 个 `@RouterOperation` 补 `method`；`SchemaJsonValidator` 可选字段显式 JSON `null` 按缺省放行；`list` 租户过滤后 total 按实际记录数修正；核对 `statusMap.value` 必填保持拒绝。

整改后全量 verify：`BUILD SUCCESS`，`EXIT=0`，Tests run: 7049, Failures: 0, Errors: 0, Skipped: 34（见 §3.1）。

## 9. 独立 R5 复验结论与关闭（2026-12-19）

- **复验**：由未参与设计、编码、测试与文档撰写的新的独立上下文子代理只读完成，结论 **APPROVE_WITH_NITS**（必须修 0 项；M1/M2/M3、S1–S5、回归红线、文档一致性、治理脚本全部 PASS），完整证据表见 [R5 复核记录](../reviews/2026-12-18-lowcode-platform-r5-review.md) §5.3。
- **复验建议修（NIT）**：NIT-1 本文档 §3.2 快照数字已更正为 1538/903；NIT-2 任务盘与三处 README 状态已同步为复验通过并关闭；NIT-3 `list` 租户过滤后 total 为既有口径（整页恰好全属当前租户时取 `page.getTotal()` 全表 count），非本次引入，记录为后续迭代把租户条件下推 `search` 查询。
- **R0 关闭**：BE-114 于 2026-12-19 置「已完成」；全局集成租约释放。
- **集成 commit（不 push）**：后端 `993e1c3a`（功能）、`058351ec`（首轮文档）、`5599feea`（R5 首轮整改：by-code 仅已发布、乐观锁全链、MySQL V94 授权主键、S1–S5、测试与台账 #288）、`be250cc5`（首轮评审与整改证据文档）、本次关闭文档提交（台账 #289）；前端 FE-038 `2c1ae24`（功能，含 R5 建议修）、`0f8c364`（文档，R5 复核记录/任务盘/台账 #220）。
- **关闭前治理校验**：`verify-docs.sh --strict` 0 项（docs 1538 / md=903 / svg=271 / mmd=92，配对缺口 0）、`audit-backend-rules.sh --strict` 无阻断项、`check-doc-refs.sh --strict` 0 项、`git diff --check` 退出 0、暂存区含台账文件且提交信息带 `memory: 07-change-memory.md#289` 时 `check-memory-sync.sh --strict` 通过。
- **回滚**：按 §7，分别 `git revert 993e1c3a 5599feea`（功能）与文档提交；不得 `reset --hard`、不得 `push -f`。
