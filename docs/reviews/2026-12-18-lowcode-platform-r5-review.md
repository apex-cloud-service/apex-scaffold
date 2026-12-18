# 低代码平台运行期元数据（BE-114）执行体自检材料

- 日期：2026-12-18
- 对象：低代码平台运行期元数据（表单/页面 Schema）与工作流表单绑定后端改动（分支 `dev`，功能 `993e1c3a` + 首轮整改 `5599feea` + 文档 `be250cc5`）
- 性质：**执行体自检清单，非独立 R5 结论**。按治理规范 §0.9 / 角色卡，R5 必须由未参与执行的独立上下文只读复核；本文件仅记录执行体自查项与待独立复核点，不得据此关闭任务。

## 1. 评审对象与版本

| 项 | 内容 |
| --- | --- |
| 仓库 / 分支 | 后端 `apex-scaffold` / `dev`（功能基线 `993e1c3a`，首轮整改 `5599feea`，文档 `be250cc5`） |
| 规格 | [2026-12-18-lowcode-platform-runtime-metadata.md](../specs/2026-12-18-lowcode-platform-runtime-metadata.md) |
| 交付记录 | [2026-12-18-lowcode-platform-delivery.md](../records/2026-12-18-lowcode-platform-delivery.md) |
| 任务卡 | BE-114（P1，待复核） |
| 变更模块 | `apex-system`、`apex-workflow`、`apex-workflow-service`（迁移） |

## 2. 检查清单（执行体自查）

### 2.1 架构分层（DDD）

- [x] 低代码域全部落在 `apex-system` 业务库 `com.apex.scaffold.{domain,infrastructure,application,interfaces}` 四层；未新建 Maven 模块、未改根 POM。
- [x] domain 层（`domain/model/lowcode`、`domain/repository`、`domain/model/exception`）不依赖 MyBatis-Plus、interfaces 或具体基础设施。
- [x] infrastructure 层实现仓储端口，依赖 domain 端口与 PO/Mapper，不反向依赖 interfaces。
- [x] application 层编排用例（`FormSchemaService`/`PageSchemaService`/`SchemaJsonValidator`），通过端口访问持久化。
- [x] interfaces 层仅做协议适配：`LowCodeRouter` + `FormSchemaHandler`/`PageSchemaHandler`（继承 `BaseHandler`），不堆积持久化或核心业务规则。
- [x] workflow 域 `formCode` 沿用既有 JdbcTemplate 四层结构，未引入跨库依赖（弱校验仅字符串 + 长度）。

### 2.2 编码红线（B1–B10）

- [x] B1：全部接口为 `RouterFunction` + `Handler`，返回 `Mono`/`Flux`，Handler 无 `.block()` / 手动 `.subscribe()`。
- [x] B2：未新增 `@Controller`/`@RestController`。
- [x] B3：全构造器注入（`@RequiredArgsConstructor`），无 `@Autowired`。
- [x] B4：Entity/PO/DTO/Query 使用 Lombok，无手写存取方法。
- [x] B5：Entity↔PO/VO 转换使用 MapStruct Converter/Assembler，无 `BeanUtils`、无手写逐字段拷贝。
- [x] B6：日志统一 `@Slf4j`，未新增 `LoggerFactory.getLogger()`。
- [x] B7：新增类/接口/枚举/常量/公开方法具备 Javadoc。
- [x] B8：Handler 带 `@Tag`/`@Operation`，DTO 字段带 `@Schema`；Router `@RouterOperations` 全覆盖（纳入 OpenAPI 覆盖测试）。
- [x] B9：构建使用 `source scripts/build/init-build-env.sh` 后的 JDK `21.0.13.0+9-tem` + `mvnd 2.0.0-rc-3`，未用系统 `mvn`、未改 `maven.repo.local`。
- [x] B10：未复制安全/数据源/缓存/消息/日志/调度框架到业务库；租户隔离沿用既有拦截器。

### 2.3 迁移与数据

- [x] V93/V94（system）与 V7（workflow-service）均为追加版本，未改写历史迁移；MySQL/PostgreSQL 成对且语义一致。
- [x] 表结构含 `tenant_id`、`version` 乐观锁、`deleted` 逻辑删除，唯一索引 `(tenant_id, code, deleted)`；MySQL `DATETIME` / PG `TIMESTAMP`。
- [x] V94 权限码/菜单幂等可重入（按 code/ID 防重），管理员绑定与套餐 JSON 同步，脚本头注释含用途/幂等/风险/checksum 提示。
- [x] 既有 `SystemV92ConvergenceIntegrationTest` 通过 `.target("92")` 固定验证范围，后续迁移由空库全链与双库迁移用例覆盖。

### 2.4 文档治理

- [x] 新增规格/记录/评审三篇文档落位 `docs/{specs,records,reviews}` 并登记对应 README 与 `docs/README.md`。
- [x] 未新增或删除图表（保持 SVG 271 / MMD 92 基线）。
- [x] 未修改/覆盖他人未提交文件（`MEMORY-CARD.md`、`docs/reference/ai-knowledge/{01,02,06,README}.md`）。
- [x] 记忆台账追加条目（append-only，含 `memory:` 标记）。

### 2.5 待独立复核点（R5 重点）

- [ ] 低代码 `SchemaJsonValidator` 白名单边界是否足以防止非预期 JSON 结构入库（含 `visibleWhen`、`validator`、`rules`、`options` 等嵌套节点）。
- [ ] 发布/下线状态流转与已发布不可删除/不可直接编辑的领域约束是否有竞态隐患（`version` 乐观锁返回 0 行的处理路径）。
- [ ] V94 套餐 JSON 重算逻辑在 MySQL/PostgreSQL 下的语法与语义差异、`sys_role_permission` 限定 `role_id=1 AND code='ADMIN'` 是否与既有 V91 做法一致。
- [ ] workflow `formCode` 弱校验的语义边界（null、空串、纯空白、超长）与 `updateDraft` 校验顺序是否符合预期。
- [ ] 全量 `clean verify` 结果与 Testcontainers 双库迁移测试在 `-T4` 下的稳定性（若出现并发容器失败需按规则单独重跑并记录）。

## 3. 结论与责任人

| 项 | 内容 |
| --- | --- |
| 执行体自检结论 | 自查项全部满足（§2） |
| 独立复核结论（首轮） | **REQUEST_CHANGES**（3 项必须修 + 建议修，见 §5） |
| 整改状态 | 3 项必须修与建议修已全部编码并补单测（§5）；独立 R5 复验 **APPROVE_WITH_NITS**（必须修 0 项，NIT 3 项见 §5.3） |
| 执行者 | 本轮执行体（Trae 会话） |
| 独立复核者 | 首轮与复验均由未参与执行的独立上下文子代理只读完成（不得由执行体自审自放） |
| R0 | 2026-12-19 R0 关闭 BE-114（复验 `APPROVE_WITH_NITS` 且必须修 0 项；集成 commit `5599feea`、`be250cc5` 与本关闭文档提交） |

## 4. 后续动作与任务 ID

1. 首轮独立 R5 已出 REQUEST_CHANGES；执行体已按 §5 完成 3 项必须修与建议修整改；新的独立上下文复验 `APPROVE_WITH_NITS`（§5.3），R0 于 2026-12-19 关闭 BE-114。
2. 构建与治理门禁真实结果见交付记录 [2026-12-18-lowcode-platform-delivery.md](../records/2026-12-18-lowcode-platform-delivery.md)。
3. 运行期全栈联调与真实容器端到端验证留待环境就绪后补测并追加记录。

## 5. 独立 R5 首轮结论（REQUEST_CHANGES）与整改

### 5.1 必须修（3 项，已全部整改）

| # | R5 问题 | 整改 | 验证 |
| --- | --- | --- | --- |
| M1 | `GET /forms/by-code/{code}`、`GET /pages/by-code/{code}` 运行期读取未限定仅已发布，草稿会被返回，违反规格「运行期只读仅已发布（草稿返回不存在）」 | 仓储端口新增 `findPublishedByCode`（`eq(code).eq(status, PUBLISHED)`，`BlockingIoSchedulers.jdbc()`）；Service `getByCode` 改用该方法，不存在统一报「表单/页面不存在」；`findByCode` 保留用于 `ensureCodeAvailable` 编码占用检测 | 两个 Service 测试 `getByCode_cases` 改 mock `findPublishedByCode` 并断言草稿 `NOT_FOUND` |
| M2 | 更新接口无乐观锁：`PUT /forms/{id}`、`PUT /pages/{id}` 未校验 `version`、已发布仍可更新、`updateById` 返回 0 行（版本冲突）被静默忽略；响应 DTO 未返回 `lockVersion`，前端无法回传 | 请求增 `Integer version`、响应 DTO 增 `Integer lockVersion`；Service update 顺序 `validateSchema → findById → requireTenant → requireDraftAndVersion(entity, request.getVersion()) → ensureCodeAvailable → updateEntity → updateById`；已发布报「表单/页面已发布，请先下线」、`version` 为空报「乐观锁版本号不能为空」、不匹配报「数据已被更新，请刷新后重试」；`updateById` 返回 0 行抛 `BusinessException(PARAM_ERROR, "数据已被更新，请刷新后重试")`；`publish`/`unpublish` 同样对 0 行报冲突；仓储 `updateById` 成功回写 `lockVersion` | 两个 Service 测试新增 `update_publishedRejected`、`update_missingVersion`、`update_versionMismatch`、`update_rowsZeroConflict`、`publish_rowsZeroConflict`、`unpublish_rowsZeroConflict`；update 用例设 `lockVersion=0` + `version=0`；前端 FE-038 同步回传 `version` |
| M3 | MySQL `V94__register_lowcode_menus_and_permissions.sql` 的 `sys_role_permission` 授权 INSERT 未提供 `id` 列，在 `id` 非自增/需显式主键的库上失败 | 改为 `INSERT IGNORE INTO sys_role_permission (id, role_id, permission_id) SELECT 500000 + p.id, 1, p.id ...` 显式主键，与 PostgreSQL 版本语义一致 | 迁移版本集合一致测试；真实双库升级仍列未验证项 |

### 5.2 建议修（已处理）

| # | 建议 | 处理 |
| --- | --- | --- |
| S1 | Handler `parseOptionalStatus` 把任意非 `"0"` 输入当 `1`，非法状态静默变已发布 | 仅 `"0"`→0、`"1"`→1（trim 后），其余返回 null；`FormSchemaHandlerTest`/`PageSchemaHandlerTest` 新增 `list_invalidStatusBecomesNull` 断言 `"2"` 等非法值 |
| S2 | `LowCodeRouter` 17 个 `@RouterOperation` 缺 `method`，OpenAPI 方法语义不完整 | 全部补 `method = RequestMethod.XXX`（forms：list GET、create POST、by-code GET、getById GET、update PUT、delete DELETE、publish POST、unpublish POST；pages：list GET、create POST、published GET、by-code GET、getById GET、update PUT、delete DELETE、publish POST、unpublish POST） |
| S3 | `SchemaJsonValidator` 对显式 JSON `null` 的可选字段报类型错误，与缺省语义不一致 | 可选 string/boolean/positiveInt、rule `trigger`/`validator`、column `fixed`/`format`、row 与 toolbar action `type`/`visibleWhen` 显式 `null` 按缺省放行；`defaultValue` 用 `requireScalar` 允许 `null`（含数组元素） |
| S4 | `list` 在租户过滤后直接沿用 `page.getTotal()`，跨租户时总数偏大 | `long total = records.size() == page.getRecords().size() ? page.getTotal() : records.size();`；测试补 `list_keepsTotalWhenAllOwn` 与租户过滤 total=1 断言 |
| S5 | `SchemaJsonValidator.validateStatusMap.value` 显式 `null` 是否放行 | 核对：`value` 为必填字段（`!entry.has("value")` 报必填缺失），显式 `null` 非字符串/数字/布尔仍拒绝，符合必填语义，无需改动 |

### 5.3 复验结论（2026-12-19，新的独立上下文子代理只读复核）

**结论：APPROVE_WITH_NITS**（必须修 0 项；M1/M2/M3 与 S1–S5 逐项 PASS，证据见下表）。

| 项 | 复验结论 | 关键证据 |
| --- | --- | --- |
| M1 by-code 仅已发布 | PASS | `FormSchemaService.getByCode` 与 `PageSchemaService.getByCode` 均调 `findPublishedByCode`（`eq(code)+eq(status,PUBLISHED)`）并对草稿/不存在返回 `NOT_FOUND`；`ensureCodeAvailable` 仍用 `findByCode` |
| M2 乐观锁全链 | PASS | 请求 `version`、DTO `lockVersion`、Service `requireDraftAndVersion` 三分支、`updateById`/`publish`/`unpublish` 0 行冲突、仓储回写 `lockVersion`、前端 `src/api/lowcode.ts` 与设计器/列表页回传一致 |
| M3 MySQL V94 授权主键 | PASS | MySQL `INSERT IGNORE ... SELECT 500000 + p.id, 1, p.id ...` 与 PostgreSQL `CROSS JOIN ... ON CONFLICT DO NOTHING` 主键公式一致；V1–V93 历史迁移零改动 |
| S1–S5 | PASS | `parseOptionalStatus` 常量抽离且仅 0/1；`LowCodeRouter` 17 个 `@RouterOperation` 全含 `method`；`SchemaJsonValidator` 可选字段显式 null 放行且 `statusMap.value` 必填保持拒绝；`list` total 修正与测试齐备 |
| 回归与红线 | PASS | `be-verify5.log`：`BUILD SUCCESS`、7049 用例 0 失败 0 错误 34 跳过；五类低代码测试用例数与交付记录一致；整改 diff 无 .block()/@Autowired/@Controller/BeanUtils/LoggerFactory 等新增违规 |
| 文档一致性 | PASS | 评审/交付/任务盘/索引/台账 #288 互相一致，未验证项如实保留 |
| 治理脚本 | PASS | `verify-docs.sh --strict` 0 项（docs 1538 / md=903 / svg=271 / mmd=92）、`audit-backend-rules.sh --strict` 无阻断项、`check-doc-refs.sh --strict` 0 项、`git diff --check` 退出 0 |

复验建议修（NIT，不阻断关闭）：

| # | 内容 | 处理 |
| --- | --- | --- |
| NIT-1 | 交付记录 §3.2 `verify-docs.sh` 快照为 1536/901，复验实测 1538/903（文档自增） | 已在交付记录 §3.2 更新为「整改提交时点 1536/901；关闭时点复核 1538/903，以后者为准」 |
| NIT-2 | 索引/任务盘仍写「整改完成待复验」 | 本次关闭文档统一更新为「复验 APPROVE_WITH_NITS，R0 已关闭」 |
| NIT-3 | `list` 租户过滤后 total 仍可能取全表 count（整页恰好全属当前租户时） | 既有口径、非本次引入；记录为后续迭代把租户条件下推 `search` 查询，不阻断本次交付 |

独立性声明：复验由未参与 BE-114 设计、编码、测试与文档撰写的独立上下文子代理完成，只读复核、未修改任何仓库文件、未执行提交或推送。
