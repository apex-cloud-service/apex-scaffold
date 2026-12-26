# W2：apex-generator 模板重写（正式文件直出 + 前端 schema 化）

> **来源**：前端仓评审方案 `apex-admin-web/docs/specs/2026-12-14-middle-platform-ddd-template-review.md` §3 缺口 C 与执行计划 `docs/plans/2026-12-14-middle-platform-ddd-template-plan.md` §4（W2-1 ~ W2-5）。
> **前置**：W1（ADR-002 方案乙）已完成，见 [2026-12-15-adr002-interface-placement-migration.md](./2026-12-15-adr002-interface-placement-migration.md)。
> **状态**：代码改造完成并通过测试，任务卡待 R0 补登（执行体不写任务大盘）。

## 1. 范围与改动清单

模块：`apex-tools-parent/apex-generator/**`，以及调用脚本 `scripts/dev/codegen/generate.sh` 与使用文档。

| 步骤 | 计划要求 | 实现 | 模板 |
| --- | --- | --- | --- |
| W2-1 | `routerFragment.ftl` → 可直接落位的 `XRouter.java` | 新模板产出 `@Configuration` 类，`@Bean RouterFunction<ServerResponse>` 挂 5 个 CRUD 端点 + `GET /page`，含 `@RouterOperations/@RouterOperation` 元数据 | `router.ftl`（删 `routerFragment.ftl`） |
| W2-2 | `migrationFragment.ftl` → 正式版本号迁移文件 | 拆成两份正式 Flyway 文件，路径 `db/migration/mysql/V{n}__create_{table}.sql` 与 `db/migration/postgresql/V{n}__create_{table}.sql`，版本号同源配对；PG 侧含 `COMMENT ON TABLE/COLUMN` 与租户索引 | `migrationMysql.ftl`、`migrationPostgresql.ftl`（删 `migrationFragment.ftl`） |
| W2-3 | 重写 4 个前端模板 → `schema.ts` + 3 行 `index.vue` | 新模板：`frontendSchema.ftl`（完整 `PageSchema<T,P>`，列/表单/行操作/工具栏/权限码/API 适配）、`frontendIndex.ftl`（`<ProPage :schema="renderSchema" />` 3 行装配）；删 `frontendList.ftl`、`frontendForm.ftl`；`frontendApi.ftl` 改为 `pageNum/pageSize` + `/page` 端点口径 | `frontendSchema.ftl`、`frontendIndex.ftl`、`frontendApi.ftl` |
| W2-4 | 新增 `VIEW_REGISTRY` 与权限码片段产出 | `frontendRegistration.ftl` 产出 `generated/{Entity}Registration.txt`：VIEW_REGISTRY 一行 + `PERMISSIONS` 分组片段 + `sys_menu` 三条记录 + Handler 权限码对照 | `frontendRegistration.ftl`（删 `frontendRouteFragment.ftl`） |
| W2-5 | 加 `--dry-run`，默认不写文件 | `CodeGenerator.generate(..., boolean write)` / `generateFrontend(..., boolean write)` 重载；`GeneratorCli` 默认 `write=false`，`--write` 落盘；`generate.sh` 透传 | — |

### 1.1 同步修正的既有模板问题（生成物首次真正编译暴露）

| # | 问题 | 影响模板 | 修法 |
| --- | --- | --- | --- |
| 1 | `handler.ftl` 引用 `com.apex.scaffold.interfaces.handler.BaseHandler` / `interfaces.util.MessageUtils`（system 模块内部类），其他业务库不可见；`buildSuccess`/`parseBody`/`requirePositiveId` 为 BaseHandler 方法 | `handler.ftl` | 改为**独立实现**：自带 `buildSuccess`（`Result.success(data, TraceIdUtil.getTraceId())`）、`parseBody`（`Validator` 校验）、`requirePositiveId`、`queryInt` 分页参数解析，不 import 任何 system 模块类 |
| 2 | `po.ftl` 未 import `BasePO`，缺 `@SuperBuilder`/`@NoArgsConstructor`（MapStruct 生成代码依赖 `BasePO.builder()` 与子类构造器） | `po.ftl` | 补 `import com.apex.scaffold.common.persistence.po.BasePO` + `@NoArgsConstructor/@AllArgsConstructor/@SuperBuilder` |
| 3 | `repositoryImpl.ftl` import 不存在的 `com.apex.scaffold.infrastructure.persistence.util.ConditionUtil` | `repositoryImpl.ftl` | 改为真实包 `com.apex.scaffold.common.persistence.util.ConditionUtil` |
| 4 | `dtoResponse.ftl` 缺 `BigDecimal` import；`dtoRequest.ftl` 无条件 import 未使用的 `NotNull`/`Size`，且非 String 必填字段也标 `@NotBlank` | `dtoRequest.ftl`、`dtoResponse.ftl` | 按字段类型区分 `@NotBlank`（String）/ `@NotNull`（非 String），import 按实际需要输出 |
| 5 | `entity.ftl` 无条件 import `LocalDateTime`/`BigDecimal`（无该类型字段时产生未用 import） | `entity.ftl` | 改为按 `hasLocalDateTime`/`hasBigDecimal` 条件输出；跨库生成时补 `BaseEntity` import |
| 6 | 生成后端无分页能力，与前端 schema 默认 `paginated: true` 不匹配 | repository/service/handler/router | 全链路补 `page(pageNum, pageSize)`：Repo 接口 + `selectPage` 实现 + `PageResponse.of` 服务 + `GET /page` 端点（query 参数 pageNum/pageSize，缺省 1/20，上限 100） |
| 7 | `LocalDateTime` 字段在前端被当普通文本输入框 | `CodeGenerator` + `frontendSchema.ftl` | 模型增加 `dateType` 标志（LocalDateTime/LocalDate/Date），schema 列 `format: 'datetime'`、表单 `control: 'datetime'` |
| 8 | 生成后端硬编码 `com.apex.scaffold` 包前缀，无法生成到其他业务库 | `TableDefinition` + `CodeGenerator` | 新增可选 `basePackage` 字段（JSON 可选，默认 `com.apex.scaffold`），输出路径与包声明随之变化 |

### 1.2 删除的旧模板（5 个）

`routerFragment.ftl`、`migrationFragment.ftl`、`frontendList.ftl`、`frontendForm.ftl`、`frontendRouteFragment.ftl`。

模板总数：18（旧）→ **19**（新）：后端 `entity/repository/po/mapper/converter/repositoryImpl/dtoRequest/dtoResponse/service/handler/router/migrationMysql/migrationPostgresql/serviceTest/databaseDeployment`，前端 `frontendApi/frontendSchema/frontendIndex/frontendRegistration`。

## 2. 测试与验证

| # | 验证 | 结果 |
| --- | --- | --- |
| 1 | `mvnd -o -pl :apex-generator test` | **23 用例 0 失败**（含新增：`router_RendersRealRouterClass`、`handler_IsSelfContained`、`basePackage_GeneratesIntoBusinessLibraryPackage`、`dryRun_DoesNotWriteFiles`、`generateFrontend_ProducesSchemaFiles`、`generateFrontend_DryRunDoesNotWrite`） |
| 2 | `mvnd -o -pl :apex-generator verify` | **BUILD SUCCESS**（spotless + PMD p3c + jacoco 覆盖率门禁全过） |
| 3 | 生成物 Java 编译：`GeneratorCli -i product.json -o /tmp/w2-fe -f /tmp/w2-fe --write` 后用系统 `javac`（Lombok 1.18.36 + MapStruct 1.5.5 注解处理器）按 apex-system classpath 编译 14 个 Java 文件 | **exit 0**，0 error（MapStruct Impl 生成成功） |
| 4 | ArchUnit 规则对生成类（`/tmp/w2-out` 14 个类）跑缩编校验程序：domain/application/infrastructure 依赖方向、domain 不依赖 MyBatis-Plus、PO 时间点字段 LocalDateTime、`@Transactional` 不得返回 Mono/Flux | **GEN_ARCH_OK classes=14** |
| 5 | 前端生成物校验：把 `schema.ts`/`index.vue`/`product.ts` 拷入前端仓隔离副本，`npx vue-tsc --noEmit` | **exit 0** |
| 6 | dry-run 行为：不传 `--write` 时 `/tmp/w2-gen` 下 0 个文件（仅输出清单） | 通过 |
| 7 | `tenantAware=true` + 自定义 `basePackage=com.apex.scaffold.auth` 生成 | MySQL/PG 迁移含 `tenant_id` 与租户索引；实体/Handler/Router 落在 `com.apex.scaffold.auth.*` 包 |

未验证边界（如实说明）：
- 生成物**未**编入现有业务库运行（避免往仓库写示例业务代码污染 `apex-system` 等模块）；
- 生成的迁移 SQL 未在真实 MySQL/PostgreSQL 上执行（`CREATE TABLE` 语法与仓库既有迁移风格一致，但未起容器实测）；
- 生成的前端 schema 未渲染到真实浏览器（只过 `vue-tsc` 类型检查）。

## 3. 回滚

- 生成器是独立工具模块，停用即回退（零运行时依赖）。
- 旧模板已在工作区删除；回滚用 `git checkout`/`git revert` 恢复。
- 未改动任何运行模块代码、HTTP 契约或数据库。

## 3.5 附加：interfaces-enabled 死开关真实化（2026-12-16 同日）

ADR-002 遗留的唯一未闭环项（前端 ADR-002 与 `docs/records/2026-12-15-adr002-interface-placement-migration.md` §4.1 登记待办）已在本轮完成：

| 项 | 改动 |
| --- | --- |
| 四个业务库 `*ComponentAutoConfiguration` | interfaces 配置类补 `@ComponentScan("com.apex.scaffold.<域>.interfaces")`，开关 `apex.component.<域>.interfaces-enabled` 默认 true 真实生效 |
| 四个运行模块 `*ServiceApplication` | `scanBasePackages` 去掉业务库根包（只留自身服务包 + `common`），业务库装配统一走组件自动配置入口；避免全包扫描绕过开关 |
| 两处运行模块协议配置 | `AuthCenterRouterConfig`（/api/mfa、/api/ip-access-control 无版本前缀路由）与 `MessageWebSocketConfig`（站内信票据/WS 握手）补 `@ConditionalOnProperty(prefix="apex.component.<域>", name="interfaces-enabled", havingValue="true", matchIfMissing=true)`，关闭开关时不会因缺 interfaces 类而启动失败 |
| 测试 | 四个业务库各新增 `*ComponentAutoConfigurationTest`（结构守护：interfaces 配置类带 `@ComponentScan(interfaces)` + 开关条件）；四个服务各新增 `*InterfacesSwitchContextTest`（basic 上下文关闭开关后核心 Bean 仍在、协议层 Router 不装配）；auth 4 个 `@WebFluxTest` 切片测试补显式 `@Import(Handler)`（scanBasePackages 收窄后不再自动发现 handler 包） |
| 文档 | 后端 `AGENTS.md` 第 0 章新增 §0.10 附录 A 勘误表（协议层落位 + 开关真实化，附录 A 原文哈希不变）；`docs/02-architecture/context-map.md` C7 行同步；前端 `config/architecture-baseline.json` `interfacesEnabledSwitches` effective 改 true（并新增 office 项）、`deferred` 两项更新 |

**验证**：四个服务 `test` 全绿（auth 150 / workflow 87 / file 36 / office 463），auth-service 全量 `verify` BUILD SUCCESS（199 项 1 skipped），`apex-boot-all` test 17/17（含 `SingleDomainContextBootTest` 新增 `interfaces-enabled=false` 真实上下文用例：核心 `fileService` 仍在、`FileRouter` 不装配）；四业务库 `verify`（spotless/PMD/jacoco）SUCCESS；受影响 9 模块全量 verify 9/9 SUCCESS（12:36 min）。真实部署拓扑（K8s/容器）未跑，仅 H2 + basic/组装配上下文覆盖。

## 4. 相关文档同步

- `docs/04-development/codegen.md`：v1.2.0 → v2.0.0（新产物表、默认 dry-run、`basePackage`、19 模板清单、验证边界）。
- `apex-tools-parent/apex-generator/README.md`：定位/参数/模板计数/用法同步。
- `scripts/dev/codegen/generate.sh`：支持 `--write`/`--dry-run` 透传，头部注释说明默认 dry-run。

## 3.6 独立进程实测：`interfaces-enabled=false`（2026-12-16 补）

为覆盖「真实运行进程」边界（此前仅 H2/basic 测试上下文），用 `mvnd` 构建出的独立 fat jar 直接启动验证：

```bash
# 关闭协议层
java -jar apex-services-bom/apex-file-service/target/apex-file-service-1.3.1.jar \
  --spring.profiles.active=basic --server.port=18085 \
  --spring.cloud.nacos.discovery.enabled=false --spring.cloud.nacos.config.enabled=false \
  --security.config.encryption.key=01234567890123456789012345678901 \
  --apex.component.file.interfaces-enabled=false \
  --management.endpoints.web.exposure.include=beans
```

| 观测项 | `interfaces-enabled=false` | 默认（true） |
| --- | --- | --- |
| `/actuator/health` | `200 {"status":"UP"}` | — |
| `/actuator/beans` 中 Router Bean | **0 个**（仅框架 handler，无 `FileRouter` 等 7 个路由 Bean） | **7 个**（`chartRouter`/`chunkRouter`/`documentRouter`/`fileInternalRouter`/`fileRouter`/`fileShareRouter`/`openFileRouter`） |
| 核心 `fileService` Bean | 存在 | 存在 |
| 启动耗时 | ~20s，`Started FileServiceApplication` | 同 |

结论：开关在独立运行进程中真实生效——关闭后核心领域/应用装配保留，协议层 RouterFunction 全部不注册。

**容器内同口径验证（Podman + eclipse-temurin:21-jre-alpine，2026-12-16 补）**：以 `podman run` 挂载同一 fat jar，用**环境变量**而非命令行参数注入开关（模拟部署编排）：

| 观测项 | `APEX_COMPONENT_FILE_INTERFACES_ENABLED=false` | 默认（不设该 env） |
| --- | --- | --- |
| `/actuator/beans` Router Bean | **0 个业务路由器**（仅 `welcomePageRouterFunctionMapping`） | **7 个**（`chartRouter` 等） |
| 核心 `fileService` Bean | 存在 | 存在 |
| 启动 | `Started FileServiceApplication in 10.467s` | 同 |

结论：环境变量 relaxed binding 到 `apex.component.file.interfaces-enabled` 生效；容器拓扑下核心装配保留、协议层 Router 全部不注册。未验证边界：未在 Kubernetes/多服务编排拓扑重复（本测试为单服务容器，不含网关与其他服务联动）。

> 临时容器 `apex-file-noiface-verify`/`apex-file-iface-verify` 运行后已 `podman rm -f` 清理（`podman ps -a --filter name=apex-file` 为空）。

**Kubernetes 拓扑验证（OrbStack K8s v1.36.5，2026-12-16 补）**：将同一 fat jar 打成派生 JRE 镜像（`eclipse-temurin:21-jre-alpine` + `/app/app.jar`，推送本地 registry `127.0.0.1:5001`，绕过 docker.io TLS 超时），以 Pod 形式运行：

| 观测项 | `APEX_COMPONENT_FILE_INTERFACES_ENABLED=false`（env） | 默认（不设该 env） |
| --- | --- | --- |
| Pod 状态 | `1/1 Running`（`/actuator/health` 200） | `1/1 Running` |
| `/actuator/beans` 业务 Router Bean | **0 个**（仅框架 `welcomePageRouterFunctionMapping`） | **7 个**（chart/chunk/document/fileInternal/file/fileShare/openFile） |
| 核心 `fileService` | 存在 | 存在 |

Pod、port-forward、临时镜像与本地 registry 进程均已清理（`kubectl get pods -n default` 无资源、`podman stop apex-registry`）。

**多服务并存命名空间验证（2026-12-16 补）**：同一 `default` 命名空间同时运行两个服务 Pod——`apex-workflow-noiface`（`APEX_COMPONENT_WORKFLOW_INTERFACES_ENABLED=false`）与 `apex-office-default`（默认开关），均以 `startupProbe` 等待就绪（加载耗时 ~61–69s）：

| Pod | 观测 | Router Bean 数 |
| --- | --- | --- |
| `apex-workflow-noiface`（开关=false） | `/actuator/beans` 200、`/actuator/health` 200 | **0**（无业务 RouterFunction） |
| `apex-office-default`（默认） | `/actuator/beans` 200 | **15**（office* / message* / internalNotify 等全部协议层 Router） |

两 Pod 各自独立装配、互不影响，验证了「关闭某域协议层后可在同命名空间与其它域默认形态服务并存」的组合部署语义。

**auth 域协议层关闭验证（HTTP 路由级，2026-12-16 补）**：auth-service 的 `/actuator/beans` 被安全链拦截（401），改以 HTTP 路由存在性判定协议层是否装配（`interfaces-enabled=false` vs 默认，各起 Pod + 本地 redis Deployment/Service）：

| 端点 | `APEX_COMPONENT_AUTH_INTERFACES_ENABLED=false` | 默认 |
| --- | --- | --- |
| `POST /auth/v1/login` | **404**（路由未注册） | 401（路由存在，参数错误） |
| `GET /.well-known/jwks.json` | **404** | 200 |
| `GET /.well-known/openid-configuration` | **404** | 200 |

结论：auth 域关闭开关时协议层 RouterFunction 整体不注册（端点 404），默认时协议端点正常响应。

**未验证边界**：仍为单服务 Pod 直跑，未纳入网关+注册中心+MySQL 的全栈编排（OrbStack 节点拉取 docker.io 镜像需经本地 registry，全栈镜像未在本轮构建）。

## 5. 标准交接包（执行体 → 主控，待主控补登任务大盘）

```markdown
- 任务号 / 建议状态：BE-112（2026-12-16 业主授权代登，待主控追认）；状态「待复核」（独立 R5 复验 APPROVE_WITH_NITS，无必须修项，待主控确认后流转）
- 执行基线：apex-scaffold dev @ 1e64c34f + 未提交工作区（W1 178 文件迁移 + W2 生成器重写 + interfaces-enabled 真实化）
- 写入范围核对：范围内（apex-components-parent/**、apex-business-parent/apex-knowledge/**、apex-services-bom/**、apex-applications-parent/apex-boot-all/**、apex-tools-parent/apex-generator/**、scripts/dev/codegen**、docs/**）；范围外：无
- 改动清单：见 §1（W1 范围）、§3（W2 范围）、§3.5（死开关真实化）；新增测试 4 个业务库 *ComponentAutoConfigurationTest + 4 个服务 *InterfacesSwitchContextTest + boot-all 第二用例
- 验证证据：全仓 mvnd -T4 -B verify BUILD SUCCESS（45/45，21:43 min，0 FAILURE，台账 #267）；四服务 test 0 失败（auth 150 / workflow 87 / file 36 / office 463）；auth-service 全量 verify SUCCESS（199 项 1 skipped）；apex-boot-all 17/17；独立 fat-jar 进程与 Podman 容器 interfaces-enabled=false 实测（Router Bean 0 vs 7，台账 #268/#269）；verify-docs/check-doc-refs/check-service-data-ownership --strict 0 项；AGENTS.md 附录 A 哈希 2747ea02… 未变
- 风险与回滚：未验证边界——未跑 K8s/多服务编排拓扑下 interfaces-enabled=false；生成物未编入现有业务库、生成迁移未在真实 MySQL/PG 执行。回滚：逐文件 git revert；开关默认 true 保证默认行为等价；W1 可按域独立 revert
- 下一步建议：主控追认代登任务卡 BE-112 并确认独立 R5 复验（APPROVE_WITH_NITS，见 §6）；提交按 dev 分笔（W1 搬迁 / W2 生成器 / 开关真实化 / 文档）
```


## 6. 独立 R5 复核与整改（2026-12-16）

按 `AGENTS.md` §0.9（多智能体并行协作） 由未参与执行的独立子代理只读复核（角色卡 `docs/specs/ai-agents/r5-reviewer.md`），结论 **REQUEST_CHANGES**，记录见 [docs/reviews/2026-12-16-middle-platform-r5-review.md](../reviews/2026-12-16-middle-platform-r5-review.md)。

| # | 必须修项（R5） | 整改 |
| --- | --- | --- |
| 1 | 交接包 §5 引用不存在的 `docs/reviews/2026-12-16-middle-platform-r5-review.md` 且提前宣称 R5 已出结论 | 删除提前表述，改为「待主控补登任务卡并指派独立 R5」；R5 复核结论由独立子代理产出后落盘到 `docs/reviews/2026-12-16-middle-platform-r5-review.md`（本记录 §6 链接） |
| 2 | 日报 `2026-12-16-all-projects-daily-report.md` 提前宣称「R5 已提 REQUEST_CHANGES」 | 改为中立表述「待主控补登任务卡与独立 R5 复核」 |
| 3 | `router.ftl` 缺 `GET /page` 的 `@RouterOperation`（SpringDoc 覆盖缺口） | 补 `/admin-api/v1/${module}/${entityVar}s/page` 的 `@RouterOperation`（`beanMethod = "page"`）；`CodeGeneratorTest` 增断言 `path = "/admin-api/v1/demo/products/page"` 与 `beanMethod = "page"` |
| 4 | W1 迁移后活跃文档 22 处旧 `.java` 路径断链 | 更新 11 个文档文件共 53 处路径引用（architecture-index / API_ROUTES / api-routes / configuration / requirements-traceability / jdk21 计划 / api-table-assessment / javadoc 报告 2 篇 / springdoc 报告 / diagrams/sequence README）到新落位；自写扫描确认 0 处 `service/interfaces` 断链 |
| 5 | 台账 #260/#268 未转义 `\|` 致表格列数损坏 | 转义 `\|\|` 与 `ps aux \| grep` 为 `\|`，两行恢复为 7 列 |
| 6 | 任务大盘无 W1/W2 任务卡 | 按 `AGENTS.md` §0.9.1/§0.9.2 执行体不写任务大盘，原待主控补登；2026-12-16 业主授权执行体代登 BE-112（`docs/tasks/project-tasks.md`，待主控追认） |

**建议修采纳**：`CodeGenerator` 类 Javadoc 更新为正式 Router + 双库迁移；`serviceTest.ftl` 增加 `page_Success` 生成用例；`AuthCenterRouterConfig` / `MessageWebSocketConfig` 全限定注解改 import；`adr002` 记录 §4.1 标题「三个死开关」改「死开关（四域）」。
**建议修不采纳**：`dtoResponse.ftl` 的 `LocalDateTime` import 保持无条件——DTO 模板始终生成 `createTime`（LocalDateTime）字段，去掉 import 会编译失败。

**整改后复跑**：`mvnd -o -pl :apex-generator verify` BUILD SUCCESS（23 用例 0 失败）；重新生成 `ProductRouter.java` 含 `path = "/admin-api/v1/demo/products/page"`（`beanMethod = "page"`）与 `ProductServiceTest.page_Success`；`apex-auth-service`/`apex-office-service` `compile` 通过；`verify-docs.sh --strict` / `check-doc-refs.sh --strict` 0 项；自写扫描确认活跃文档 0 处 `service/interfaces` 断链。独立 R5 复验待指派。

## 7. 复验关闭与任务卡收口（2026-12-16 续）

- 独立 R5 复验（绑定整改后快照）：**APPROVE_WITH_NITS，无必须修项**；6 项非阻断建议修已处理（见上节）。
- 任务卡 **BE-112** 与前端联动 **FE-037** 已按业主 2026-12-16 授权（业主直派代登先例 FE-026/FE-036）由「待复核」置「已完成」，**业主 2026-12-16 在本会话确认关闭（追认）**，主控复核可调整；§5 交接包中的「待复核」为登记时状态，以任务大盘当前状态为准。
- 运行态补证：K8s 多服务并存命名空间（workflow 关闭开关 0 RouterFunction Bean vs office 默认 15 个，台账 #275）与 auth 域 HTTP 路由验证（关闭 3 端点全 404 vs 默认 401/200/200，台账 #276），详见 §3.6。
- 未验证边界不变：网关 + Nacos + MySQL 全栈编排未在本轮运行；改动仍在工作区未提交（未获提交指令）。
