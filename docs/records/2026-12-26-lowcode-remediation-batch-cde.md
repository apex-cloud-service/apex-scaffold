# 2026-12-26 低代码平台评审整改记录（C 边界 + C5/C6 + D + E）

> 任务：BE-121；承接 [批次 A+B 记录](./2026-12-25-lowcode-remediation-batch-ab.md) 与 [批次 C-MVP 记录](./2026-12-25-lowcode-remediation-batch-c.md)。业主 2026-12-26 确认范围「全部（C 边界 + C5/C6 + D + E）」。两仓改动未提交、未推送。

## 1. 范围

- C 边界项：页面列表多选批量删除、页面设计器内嵌表单字段拖拽 UI、数据源服务端代理、浏览器级 Playwright 用例。
- C5：结构化条件/计算表达式、i18n 文案键、栅格与响应式布局。
- C6：可视化流程设计器（节点/连线/属性/高级 JSON/校验保存发布）。
- D（B 代码生成优先）：数据模型元数据（V101）、DDL 预览与导出、`apex-generator --from-lowcode` 代码生成闭环、内置应用模板资产包。
- E：低代码运行指标、安全 fuzz 基线、性能基线、真实全链路 E2E 扩展。

## 2. C 边界项

- 页面多选批量删除：`ProTable.vue` 新增 `selectable` 与选择事件/`clearSelection`；`ProPage.vue` 透传 `selectable`、维护 `selectedRows` 并向 `toolbar-extra` 暴露；`views/lowcode/page/index.vue` 启用多选，新增批量删除按钮（权限 `lowcode:page:delete`）；2026-12-26 边界收口后同时提供批量发布/批量下线，批量删除对已发布页面先下线再删除、草稿直接删除。
- 页面设计器字段拖拽：`views/lowcode/page-designer/index.vue` 对 `draft.form` 字段行增加 dragstart/dragover/drop 重排，调用 `reorderPageFormField` 写回 schemaJson。
- 数据源服务端代理：
  - 后端新增 `POST /admin-api/v1/lowcode/data-sources/by-code/{code}/proxy/{operation}`（`LowCodeDataSourceHandler.proxy`，权限 `lowcode:runtime:read`），`LowCodeDataSourceService.proxy` 校验已发布数据源、操作配置、路径占位符、操作声明 `permission` 的用户权限，透传 Authorization 头，通过 `LowCodeDataSourceProxyClient`（WebClient，基础地址 `apex.lowcode.datasource.proxy-base-url`，默认 `http://127.0.0.1:8082`）调用同源目标，成功 `Result` 包装自动解包 data；代理结果记录指标。
  - 前端 `api/lowcode.ts` 新增 `proxyLowcodeDataSource`；`lowcodeDataSource.ts` 的 `sendLowcodeOperation` 对注册表 code 数据源走服务端代理，内联 `baseUrl` 保持直连；补 `lowcodeDataSource.spec.ts`。
- Playwright route-mock：新增 `e2e/lowcode-batch-c.spec.ts`（批量删除、数据模型 DDL/导出、属性面板表达式/span/i18n、运行期 visibleWhen+compute）与 `e2e/workflow-designer.spec.ts`（流程设计器）。

## 3. C5 表达式、i18n 与响应式

- 后端 `SchemaJsonValidator`：
  - 字段允许 `visibleWhen/disabledWhen/requiredWhen/compute/span/labelKey/titleKey/placeholderKey/messagesKey`；根允许 `titleKey/layout.columns`。
  - 表达式 AST 白名单：操作符 `eq/ne/gt/gte/lt/lte/in/contains/and/or/not`，函数 `concat/upper/lower/sum/avg/dateAdd/formatDate`；递归深度 ≤10、args ≤20、值数组 ≤100、字符串值 ≤1000；字段引用与 i18n 键正则校验；`span` 1..24、`layout.columns` 1..4。
  - 字符串字段统一上限 20000，防止超大输入。
- 前端：
  - 新增 `components/pro/expression.ts`：无 eval 的结构化表达式求值器、AST 校验、i18n 解析；`schema.ts`/`schemaParser.ts` 扩展类型与严格解析。
  - `ProForm.vue` 支持 `visibleWhen` 隐藏、`disabledWhen` 禁用、`requiredWhen` 动态必填、`compute` 深度监听写回（防重入）、`el-col :span` 与 `<768px` 单列响应式、`*Key` 文案解析；`SchemaPage.vue`/`ProPage.vue` 透传 `t`/`layout`。
  - `FieldPropertyPanel.vue` 增加 span、表达式 JSON 编辑（非法 JSON 提示不回写）与 i18n 键输入。
- 测试：`SchemaJsonValidatorExpressionTest`、`expression.spec.ts`、`schema-expressions.spec.ts`、`ProForm-expressions.spec.ts`、`field-property-panel.spec.ts`。

## 4. C6 可视化流程设计器

- 新增 `views/workflow/designer/index.vue` 与 `graph.ts`：支持 `/workflow/designer?id=`/`?code=` 加载；画布节点绝对定位 + SVG 连线、指针拖拽（坐标仅前端 layout，不写入 definitionJson）、节点/连线增删、属性面板（nodeId/name/type/approverType/approverValue/approvalStrategy/timeout/formCode，formCode 可从已发布表单选择）、高级 JSON 双向编辑（非法 JSON 阻断保存）、校验/保存/发布/返回。
- 路由：`src/router/index.ts` 新增隐藏静态路由 `workflow/designer`；`dynamic.ts` 注册 `workflow/designer/index`（registry 校验 59 项 / 77 视图通过）。
- 后端 `WorkflowDefinitionGraph` 已覆盖节点类型、审批人、边引用、节点 `formCode` 校验，本轮无需修改。
- 测试：`workflow-designer.spec.ts` 8 用例；`e2e/workflow-designer.spec.ts` route-mock 用例通过。

## 5. D 数据模型与代码生成闭环（B 代码生成优先）

- 迁移 V101（MySQL/PostgreSQL 成对）：新增 `lowcode_data_model`、`lowcode_data_field`、`lowcode_data_relation`；权限 3050–3054（`lowcode:model:read/create/update/delete/publish`）；管理员授权；菜单 7231「数据模型」；重算 platform-full 套餐。
- 后端 `apex-system`：
  - 领域实体/PO/Mapper/MapStruct Converter/Repository（聚合加载、整体替换子表、逻辑删除）。
  - `LowCodeDataModelService`：分页/详情/创建/更新（乐观锁 version）/删除（仅草稿）/发布（至少一个字段）/DDL 预览/导出；字段类型白名单、保留字段、重复字段/关系、长度与精度校验。
  - `LowCodeDdlGenerator`：MySQL/PostgreSQL 成对生成建表与索引 DDL（string/text/number/decimal/boolean/date/datetime/json/enum 映射、系统列、默认值转义、标识符兜底过滤）。
  - `LowCodeDataModelHandler` 与 `LowCodeRouter` 新增 8 个端点（列表/创建/导出/详情/更新/删除/发布/DDL 预览），含 `@Tag/@Operation/@Schema/@OperationLog/@RequirePermission`。
  - 应用模板资产库：`GET /admin-api/v1/lowcode/app-templates` 返回 `customer-app` 与 `approval-app` 两个内置应用资产包（数据模型 + 表单 + 页面 schemaJson，可供导出/导入）。
- `apex-generator`：
  - 新增 `--from-lowcode <jsonFile>`（与 `-i` 互斥；`-i` 顶层含 models 自动识别），默认 dry-run，`--write` 写入，存在文件跳过不覆盖并输出冲突摘要，`-f <frontendDir>` 生成页面占位与 schema.json。
  - 每模型输出独立目录：MySQL/PostgreSQL 迁移、Entity/DTO/Repository/PO/Mapper/Handler/Router 7 个 Java 骨架；支持类型映射、系统列、tenant_id 与 indexed 索引、多模型版本递增、输入校验。
  - 测试 `LowCodePackageGeneratorTest`（10）与 `GeneratorCliLowCodeTest`（7），模块 verify（40 tests、PMD/Spotless/JaCoCo）通过。
- 前端：`api/lowcode.ts` 新增数据模型类型与 8 个接口；新增 `views/lowcode/data-model/index.vue`（列表搜索分页、新建/编辑弹窗、字段/关系动态表格、保存/发布/删除、DDL 预览、导出 JSON 预览复制）；`router/index.ts` 与 `dynamic.ts` 注册 `lowcode/data-model`。

## 6. E 可观测、安全与性能基线

- `LowCodeMetrics`（Micrometer）：`apex.lowcode.publish{type}`、`rollback{type}`、`runtime.load{type,result}`、`datasource.proxy{result}`、`validation.failure{type}`；已接入表单/页面/数据源/数据模型发布与回滚、数据源代理。
- 安全基线 `SchemaJsonValidatorFuzzTest`：畸形 JSON、超深嵌套（200 层）、超大字符串（200k）、超长字段数组（300）、路径穿越/协议地址/禁止前缀、控制字符/零宽字符、随机变体；稳定抛出 `SchemaValidationException`。
- 性能基线 `LowCodeSchemaPerformanceTest`：20 字段含表达式表单 300 次校验，实测平均约 `0.418ms`（阈值 20ms）。
- 真实全链路 E2E `LowCodeFullChainE2ETest` 扩展：在原有链路后新增数据模型创建/DDL 预览/发布/导出与应用模板列表断言；`Tests run: 1, Failures: 0, Errors: 0`，耗时 30.37s。

## 7. 验证结果

- 前端：`npm run lint` 0 error（33 warning）；`npm run format:check` 通过；`npx vitest run` 108 文件 983 用例全部通过；`npm run build` 成功；`npm run check:registry` 通过（59 项 / 77 视图）；Playwright `e2e/lowcode-batch-c.spec.ts` + `e2e/workflow-designer.spec.ts` 5 passed。
- 后端真实 E2E：`JWT_SECRET=... mvnd -T1 -B -pl :apex-system test -Dtest=LowCodeFullChainE2ETest -Dapex.remote-it.enabled=true` → 1/1 通过（真实 MySQL Flyway V1–V101 + Redis + JWT，容器已清理）。
- 后端受影响模块 verify：`mvnd -T4 -B -pl :apex-system,:apex-workflow,:apex-system-service,:apex-workflow-service,:apex-generator -am verify` → 全反应堆 `BUILD SUCCESS`（2026-12-26 09:00:49），21 个模块成功，含编译、单测、Failsafe IT（双库迁移真实 MySQL 9.0 + PostgreSQL 15.20，Flyway 校验 101 个迁移）、spotless、PMD p3c、ArchUnit、JaCoCo；`Failures: 0 / Errors: 0`。
- 治理门禁：`verify-docs.sh --strict` 0 项；`audit-backend-rules.sh --strict` 无阻断；`check-memory-sync.sh --strict` 通过（无暂存改动跳过）；`check-doc-links.sh` 断裂链接 0（总链接 4788）；两仓 `git diff --check` 通过。
- 备注：首轮 verify 发现 `LowCodeDataSourceService` 在应用层引用 `interfaces.security.AuthenticatedUser` 违反 DDD 分层，已改为 Handler 解析当前用户 ID 传入应用服务，复跑 ArchUnit 与全量 verify 通过。

## 8. 原边界收口（2026-12-26 续作）

- 浏览器连接真实后端：新增 gated 用例 `apex-admin-web/e2e/lowcode-real-backend.spec.ts`（`REAL_BACKEND_E2E=1` + `REAL_BACKEND_JWT_SECRET`，Vite 经 `VITE_API_PROXY_TARGET` 代理真实 `apex-system-service`），实测 1 passed；覆盖真实身份/菜单加载、运行期表达式、页面批量下线/发布、数据模型列表与双库 DDL 预览。
- 生成器：`apex-system` 新增 `LowCodeGeneratedCodeCompileTest`，用真实 `javac -proc:full` 编译 `--from-lowcode` 生成的全部 Java 文件；同包目标 `many-to-one` 关系生成 `*Ref` 联表字段与 Mapper `selectWithRelationsById` 联表查询；`-f` 为 forms 生成 `Form.vue` + `schema.json`；`scripts/dev/codegen/generate.sh` 已透传 `--from-lowcode`（与 `-i` 互斥）。
- 数据源服务端代理：`apex.lowcode.datasource.proxy-base-url` 增加 `APEX_LOWCODE_DATASOURCE_PROXY_BASE_URL` 占位（system-service `application.yml`、`.env.example`、`docs/05-operations/configuration.md`）。
- 应用模板：新增 `POST /admin-api/v1/lowcode/app-templates/{key}/instantiate`（权限 `lowcode:form:create`），按模板创建模型/表单/页面草稿；前端数据模型页新增「应用模板」弹窗；真实全链路 E2E 已覆盖 `approval-app` 实例化。
- 页面生命周期：新增批量发布/批量下线按钮；批量删除对已发布页面先下线再删除，失败项汇总。
- 真实联跑发现并修复：V102 将 `lowcode_form_schema`/`lowcode_page_schema` 的 `deleted` 扩宽为 BIGINT（修复雪花主键逻辑删除溢出）；低代码 DTO Long 主键序列化为字符串并同步前端 `LowcodeId` 避免 JS 精度丢失；`application-dev.yml` CORS 允许 `127.0.0.1:5173`–`5175`。
- 保留边界：已于 2026-12-26 二次收口全部补齐（见 §11）：`one-to-many` 与跨包 `many-to-one` 生成联表/子表查询；真实后端浏览器 E2E 提供一键脚本 `scripts/dev/run-real-browser-e2e.sh` / `npm run test:e2e:real`；全量 Playwright 历史失败已修复。

## 9. 回滚方式

- 两仓改动未提交，可按文件清单 `git checkout --`/清理新增文件回滚；V101 已执行时保留表与权限无副作用，或按 3050–3054 权限/7231 菜单定向清理并恢复 platform-full 套餐 JSON 快照；V102 仅扩宽 `deleted` 列类型，回滚无需缩窄（保留 BIGINT 兼容）；前端静态路由与页面可直接移除。

## 10. 边界收口验证（2026-12-26 续作）

- 真实后端浏览器 E2E：`REAL_BACKEND_E2E=1 VITE_API_PROXY_TARGET=http://127.0.0.1:18082 npx playwright test e2e/lowcode-real-backend.spec.ts --project=chromium` → 1 passed（6.0s，真实 system-service + MySQL/Flyway V1–V102 + Redis）。
- 真实全链路 E2E：`LowCodeFullChainE2ETest` → 1/1 通过（27.17s，含应用模板 `approval-app` 实例化断言与字符串主键解析）。
- 前端：`vitest run` 108 文件 988 用例通过；`npm run lint` 0 error（33 warning）；`format:check` 通过；`npm run build` 通过；`check:registry` 通过（59 项 / 77 视图）；低代码相关 Playwright 用例 14 passed（`lowcode.spec.ts` 9、`lowcode-batch-c.spec.ts` 4、`workflow-designer.spec.ts` 1）。
- 后端：`mvnd -T4 -B -pl :apex-system,:apex-workflow,:apex-system-service,:apex-workflow-service,:apex-generator -am verify` 中 `apex-generator`、`apex-workflow`、`apex-workflow-service` 均 BUILD SUCCESS；`apex-system` 首轮因新增 DTO `@Builder.Default` 触发 3 处 PMD 失败（单测/Failsafe 0 失败），修复后 `mvnd -T4 -B -pl :apex-system verify` → BUILD SUCCESS（2026-12-26 10:42:53，11:36；580 类 JaCoCo 达标，Failsafe 24 completed/6 skipped/0 fail，spotless/PMD 通过）；`mvnd -T4 -B -pl :apex-system-service -am -DskipTests verify` → BUILD SUCCESS（50.26s）。
- 治理门禁：`verify-docs.sh --strict` 0 项；`audit-backend-rules.sh --strict` 无阻断；`check-doc-links.sh` 断裂链接 0（总链接 4789）；`check-memory-sync.sh --strict` 通过；两仓 `git diff --check` 通过。

## 11. 二次边界收口（2026-12-26）

- 关系元数据：V103（MySQL/PostgreSQL 成对）为 `lowcode_data_relation` 增加 `target_table`、`target_display_field`；后端实体/PO/请求/DTO 与前端关系表格同步；`many-to-one` 字段存在性校验保留，`one-to-many` 的 `fieldCode` 作为子表外键列不再要求出现在本模型字段。
- 生成器：`many-to-one` 支持跨包目标表/展示字段（显式 `targetTable`/`targetDisplayField`，缺省 `lc_<targetModelCode>`/`name`）；`one-to-many` 生成子表集合字段与 Mapper 子表查询（同包目标强类型，跨包目标 `Map<String, Object>`）；`LowCodeGeneratedCodeCompileTest` 扩展覆盖并 javac 通过。
- 真实后端浏览器 E2E 一键运行：新增 `scripts/dev/run-real-browser-e2e.sh`（临时 MySQL/Redis 容器 + 固定 JDK/mvnd 打包启动真实 system-service + gated Playwright + 退出清理），前端新增 `npm run test:e2e:real`；新增 CI 工作流 `.github/workflows/lowcode-real-e2e.yml`（push/PR master/test/dev 与手动触发）将真实后端浏览器 E2E 纳入 CI 门禁；脚本兼容 Linux CI（`python3` 端口检测 + `zsh` 依赖检查）；实测 1 passed（13.5s），actionlint 通过。
- 全量 Playwright 历史失败修复：`e2e/helpers.ts` 权限夹具补齐各页面权限码，修正 `lowcode.spec.ts` dataSource 写操作权限与工作副本文案断言；全量 38 passed / 1 skipped。
- 真实全链路 E2E：`LowCodeFullChainE2ETest` 扩展关系目标表/展示字段导出断言，V103 迁移通过，1/1 通过（01:11 min，含 JaCoCo 校验）。
- 前端：`vitest run` 108 文件 988 用例通过；`lint` 0 error（33 warning）；`format:check`、`build`、`check:registry` 通过。
- 后端：`mvnd -T4 -B -pl :apex-system -am verify` → BUILD SUCCESS（2026-12-26 11:47:17，12:43；`apex-generator` 与 `apex-system` 均通过，V103 双库迁移、PMD/Spotless/ArchUnit/JaCoCo 全部达标，Failsafe 0 失败）；`mvnd -T4 -B -pl :apex-system-service -am -DskipTests verify` → BUILD SUCCESS（11:49:10，01:32）。
- 治理：`verify-docs.sh --strict` 0 项；`audit-backend-rules.sh --strict` 无阻断；`check-doc-links.sh` 断裂 0（总链接 4790）；`check-memory-sync.sh --strict` 通过；两仓 `git diff --check` 通过。
