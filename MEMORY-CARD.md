# 记忆卡 · apex-scaffold（后端基座）

> **用法**：新会话 / 换机器先读本卡（约 3 分钟），需要细节再按文末指针进入知识库与文档。
> **基线**：2026-12-30 实测（源码 + `git log` + `pom.xml`，跟踪状态截至 12-30 `930530df`，含标签 `v1.3.1`）· 版本 1.3.1 · 根直接聚合 7 组、递归 44 个模块、含根 45 个 reactor 项目；第二阶段叶子物理嵌套于各分组父目录
> **仓库基线**：默认工作分支 **`dev`**（长期分支 `master`/`dev`/`test`，`main` 已删除）· 远端 `origin` = `git@github.com:apex-cloud-service/apex-scaffold.git`（固定 SSH 443）· 许可 **MIT** + `LICENSE-COMMERCIAL.md` 商业双轨
> **权威优先级**：源码 > `AGENTS.md` > `docs/`（含 `docs/reference/ai-knowledge`，原 `.workbuddy/knowledge/` 已于 11-16 迁入）> 本卡。本卡是**导航与结论**，不是规范原文；私有目录（`.workbuddy/`、`.zcode/`、`.trae/`）不入版本库，只留指针。

## 1. 一句话

Spring Boot 3.5.15 / Java 21 / WebFlux 纯响应式 / DDD 的 Java 后端基座：**API 网关 + 六个业务服务 + 只读查询聚合 + 任务代理 + 可选脱敏 + 可选知识库 + 组合部署档**，业务代码以库模块复用，运行模块只负责启动与装配。仓库不含前端源码（前端独立仓 `apex-admin-web`）。

## 2. 构建（唯一合法路径）

```bash
cd /Users/work/apex-scaffold
source scripts/build/init-build-env.sh    # 必须在当前 shell source，子进程无效
mvnd -T4 -B clean verify                  # 全量基线
```

- JDK `21.0.13.0+9-tem`、mvnd `2.0.0-rc-3`；**缺 mvnd 直接失败，不得回退系统 mvn**。
- 不得依赖 `java/current` 软链；换过 JDK 先 `mvnd --stop` 清 daemon。
- 本地仓库固定 `~/.m2/repository`；**禁止** `-Dmaven.repo.local` 指向 `target/`（`clean` 会连仓库带产物一起删）。
- 统一编排入口 `bin/apex.sh`（属 `apex-tools-build`）：只做编排，委托既有脚本与 mvnd；其 `build-manifest.yaml` 是模块注册表单一事实来源，由 `BuildManifestSyncTest` 校验与根 POM **递归聚合**模块集合（不含总根）、各模块打包插件、`release.sh SERVICES` 一致。

## 3. 拓扑、端口、库、迁移

| 运行入口 | 端口 | 数据库 | 迁移最高版本 |
| --- | --- | --- | --- |
| `apex-gateway` | 8080 | `apex_gateway`（访问日志，可选） | V1（12-08 起网关自有迁移链） |
| `apex-auth-service` | 8081 | `apex_auth`（dev `apex_auth_dev`） | V66 |
| `apex-system-service` | 8082（管理 8083） | `apex_system` | V103 |
| `apex-workflow-service` | 8093 | `apex_workflow` | V7 |
| `apex-office-service` | 8084 | `apex_office` | V12 |
| `apex-file-service` | 8085 | `apex_file` | V7 |
| `apex-integration-service` | 8094（管理 8097） | `apex_integration` | V4 |
| `apex-knowledge-service` | 8100 | `apex_knowledge`（可选档） | V2 |
| `apex-aggregation-service` | 8098 | 无（只读聚合，无 DB/迁移/事务） | — |
| `apex-job-service` | 8095 | 无（固定代理 system） | — |
| `apex-masking-service` | 8096 | 无 | — |
| `apex-example` | 8080 | `apex_example` | — |
| `apex-boot-all` | 缺省 8080 | 单进程组合多库 | 复用组件迁移 |

- 迁移**按服务归位**在业务库 / 运行模块的 `src/main/resources/db/migration/{mysql,postgresql}`。注意物理位置有历史遗留：system 迁移在 **`apex-components-parent/apex-system`**（不在 `-service`）、auth 迁移在 **`apex-services-bom/apex-auth-service`**（不在 `apex-auth`）、integration 迁移在 **`apex-components-parent/apex-integration`**（库模块，不在 `-service`）；11-14 两级布局后模块目录前面带分组父目录，`maintain.py` 的迁移键也随之变为 `分组/模块`；新增时跟随现有位置，不要另起一套。
- 规模：MySQL 159 + PostgreSQL 159 = **318 个已跟踪迁移**（office 域 11-12～11-13 增 V9/V10；system V91 与 knowledge V1 为 11-14 知识库落地新增、knowledge V2 与 auth V65 为 11-15～11-16 加固批次新增；12-01～12-02 增 system **V92** 孤儿域表清理、auth **V66** 时间列规范化、office **V11** 文档租户隔离；12-08 增 integration **V4** `iot_command` 覆盖索引与网关 **V1** 访问日志表；12-12 增 office **V12** 遗留数字租户表改字符串租户编码隔离；12-18～12-19 增 system **V93**/`V94` 低代码平台表单/页面 Schema 与菜单权限种子、workflow **V7** 定义关联表单 `form_code`；12-24～12-26 BE-121 增 system **V95–V103** 低代码逻辑删除/发布快照/页面菜单绑定/权限/数据源/物料/数据模型/关系元数据，均双方言配对）。网关 12-08（BE-088）起自带迁移链，`sys_gateway_access_log` 由 system V60 改归 `apex_gateway` 库管理。
- system 管理端口缺省 8083；workflow 业务端口 2026-11-07 起为 8093，两者不再冲突，同机直跑无须改端口。
- 组合档 `apex-boot-all` 只装配不实现，无自有 `application.yml`；多实例部署必须显式选 MQ，否则 `apex.events.channel=auto` 退化为进程内派发。

## 4. 硬约束（违反即返工）

1. 业务 HTTP 一律 **RouterFunction + Handler**，禁 `@Controller` / `@RestController`；`@RouterOperation` 必须与实际路径、方法、参数一致。
2. 响应统一 `Result<T>`（`code`/`msg`/`data`/`traceId`），`ResultCode.SUCCESS` = **0**；OAuth2/JWKS/文件流/健康检查保持原协议。
3. 分层单向：domain 不依赖 interfaces/infrastructure/MyBatis-Plus；common、共享 domain/infra、api-contract **不得反向依赖具体业务库**；构造器注入。
4. 阻塞 I/O（JDBC、同步 Redis、文件、同步 SDK/HTTP）必须经 `BlockingIoSchedulers` 隔离 —— WebFlux 不会替你做非阻塞。
5. 写操作挂 `@OperationLog`；管理接口对齐 `@RequirePermission` 与 Flyway 权限种子；新增用户可见文案同步所属模块 i18n。
6. 文档治理遵循 `AGENTS.md` 第 0 章与 `docs/specs/project-governance.md`：业务文档只放 `docs/`、每个一级目录有 `README.md` 并登记总览、新文档登记 `docs/README.md`、禁按时间/作者/状态建目录（2026-12-26 BE-122 起按 AI 项目目录规范 v2，`docs/` 一级目录固定为编号体系 `00-getting-started`～`08-project-management` + 规范六目录 `tasks`/`specs`/`plans`/`records`/`reviews`/`notes` + `reference`/`diagrams`/`archive`；`docs/08-project-management/DOCS_STRUCTURE_STANDARD.md` 为 2026-09 历史快照，已被取代）。

## 5. 陷阱（已踩过，照抄结论）

| 现象 | 根因 → 处置 |
| --- | --- |
| `@DataScope` / `@DataSource` 偶发失效 | `BlockingIoSchedulers.jdbc()` 不传播 ThreadLocal/MDC → 在 callable 内显式装配上下文 |
| 数据源切换没生效 | `@DataSource` 方法体在装配期执行 → 查询用 `Mono.fromCallable` / `defer` 延迟 |
| CORS 配置不生效 | YAML List 注入 `@Value List` 解析为空 → 用逗号分隔字符串 |
| MQ 整体不装配 | rocketmq-spring-boot 2.3.3 以 `rocketmq.name-server` + `producer.group` 存在性为准 |
| 本地冒烟随机端口 | IDE 注入 `SERVER__PORT=0` → 显式 `SERVER_PORT=8080` |
| 请求合并内存泄漏 | `InFlightRequestMerge` 用 `remove(k, shared)` → 改 `doFinally` 自引用移除 |
| License 门禁不生效 | 切面被改成 `@Component` → 必须留在 `LicenseAutoConfiguration` 的 `@Bean` |
| 分页报错 / 触发全表解析 | 误引 `mybatis-plus-jsqlparser` → 靠 PageHelper 兼容层 |
| 汇报 LOC 失真 | `git log --shortstat` 被 HTML 产物放大 → 只报提交数 / 模块数 / 测试类数 |
| 统一授权「默认开启」判断错误 | 组件库缺省 true，但 `apex-services-bom/apex-system-service/application.yml` 覆盖为 `${APEX_AUTH_CENTER_PERMISSION_ENABLED:false}` → 排查按「运行模块 yml → 环境变量 → 组件默认」 |
| 集成服务启动即失败 | 连接器/设备子域依赖外部 EMQX；本地无 broker 时需显式关闭 MQTT 并核 `hivemq-mqtt-client` 为 optional |

## 6. 当前状态（2026-12-30）

- **12-30 双仓中台化零风险重构（BE-124）**：`4c4948de` 将 `AuthService` 登出主体匹配条件提取为语义等价私有方法解除 PMD 阻断；`33b2ecb9` 新增网关三配置源路由快照、共享内部 DTO 序列化快照、25 条内部契约路径快照、内部 Handler fail-closed 回归、低代码发布快照兼容黄金用例与 `LowcodeBoundaryArchTest` 四层边界守卫；`6f82914e`/`930530df` 落盘方案、跨域契约矩阵、执行计划、记录与 R5 两轮复核（首轮 `REQUEST_CHANGES` 4 项全部整改，复验 `APPROVE_WITH_NITS` 必须修 0），R0 分批集成并要求 `dev`/`master`/`test` 同步。全仓 `clean verify` **BUILD SUCCESS**（45/45 模块，23:41，Failures 0 / Errors 0，容器 IT 全通过）。主源码 2415 不变、测试类 816→**822**（`src/test` 全量 850→**856**）、`docs/` Markdown 934→**939**（`git ls-files` 引号转义口径 876→**881**，+5 篇方案/计划/记录/复核/契约矩阵）；模块/端口/迁移/启动入口未变。
- **12-29 全功能真实联调（BE-123）**：`f9d121ce` 修复全功能联调暴露的租户、ID 序列化与认证配置缺陷（文件域租户上下文改响应式获取、Long ID 响应转字符串、补齐开放应用与连接器租户上下文及内部租户头、统一搜索租户编码与 JWT/安全/会话配置 DTO 租户类型、认证中心令牌登出改为验签后撤销并放行内部权限路径）；`85b67c49` 登记 2026-12-29 前后端真实联调记录与归档计划，并同步任务盘、记录/计划索引、交付状态与知识库基线。`docs/` Markdown 930→**934**（`git ls-files` 引号转义口径 872→**876**，+4 篇：12-27/12-29 两篇全项目日报、1 篇联调计划、1 篇联调记录）；主源码/测试/迁移/模块/端口/启动入口未变。
- **12-24～12-26 架构整改（BE-118）、低代码整改（BE-121）与目录规范 v2（BE-122）**：`7c025d02` BE-118 完成 DDD 读模型收口（workflow 新增 `domain/query` 端口与 `infrastructure/query` 适配器、system 服务层不再直连 Mapper）、跨域概览由 system 迁入 `apex-aggregation-service`（`OverviewPermissionChecker` 经 `/internal/v1/permissions/check` 校验 `system:monitor:view`，fail-closed）、PostgreSQL 运行时配置化（`APEX_DATABASE_TYPE` 贯通方言/Druid/Flyway `{vendor}`）、refresh token 迁 `HttpOnly` Cookie（auth/oauth2/office 下发 `apex_refresh_token`，响应体字段 `@JsonIgnore`，刷新兼容请求体回退）；`148f02f3` 纳入架构评审报告/整改计划/记录/ADR 与变更摘要；`5ca27b1e` 补 4 个 Handler 写端点 OpenAPI 请求体声明，`9f21afb8` CI Maven 重试冷却，`a87233e0` 部署与构建治理（镜像 digest 固定、CI prebuilt、NetworkPolicy 出站默认拒绝）；`abb3af79` BE-121 低代码平台评审整改与边界收口——`apex-system` 低代码四层扩展与 **V95–V103** 双方言迁移（逻辑删除、发布快照/回滚、页面菜单绑定、数据源服务端代理、物料与权限、数据模型元数据/DDL、关系目标元数据），`LowCodeRouter` 扩至 53 个路由注册，`apex-generator --from-lowcode` 生成能力；`e460a522` 补评审/计划/记录/规格；`c2866433` BE-122 双仓 AI 项目目录规范 v2（`docs/` 一级目录收敛为 18 个、图表按类型分子目录并 kebab-case 重命名、SVG 271/MMD 92 计数不变、`scripts/` 归并为 13 组）。主源码 2315→**2415**、测试类 799→**816**（`src/test` 全量 833→**850**）、迁移 300→**318**（159+159）、`docs/` Markdown 916→**930**（`git ls-files` 引号转义口径 857→**872**）；模块/端口/启动入口未变。

- **12-23～12-24 千行大类拆分与治理收尾（BE-116）**：`da2d2a5a`～`55392c6f` 拆分 8 个千行以上生产类（OpenAPI 配置/文档定制、`GeneratorWizardService`、`AuthService`、`SamlProtocolAdapter`、`MonitorMetricsCollector`、`RemoteApiClient`、`TokenV42Recover`）至 606–990 行，新增 21 个包级协作者类，公开签名、Bean 名、路由注解、CLI 输出与 OpenAPI 语义不变；`0f17fb2c` 新增 `BlockGuardArchTest` 与 `.block()` 架构守护、预检凭据项与发布 OpenAPI 校验；`348dda46` 审计脚本补 1d `Schedulers.boundedElastic()` 检查并收窄 POJO 抽样噪声；`b701f8ff` 关闭 BE-116 并回填拆分与验证记录，`9e7b787e` 同步评审闭环状态与交付基线；`b1d02ea7` 纳入 12-20/12-22 日报与 W51 周报。主源码 2294→**2315**、测试类 798→**799**（`src/test` 全量 832→**833**）、`docs/` Markdown 911→**916**（+5 篇，含 12-24 日报）；迁移 300、模块/端口/启动入口未变。
- **12-23 全量评审整改（BE-117，B1–B5）**：评审报告与整改方案入库（`1864d48e`）并修复 `check-doc-links.sh` 23 条归档断链；生产 `.block()` 红线收口——删除 `SubscriptionService` 2 处死代码 `.block()`，新增 `scripts/governance/block-allowlist.txt` 登记 32 处后台/启动/消费/同步边界例外并在 `audit-backend-rules.sh` 第 1c 项阻断未登记新增；`start-local.sh`/Grafana/Kibana 默认凭据改为环境变量强制项（`2d7144ac`）；OpenAPI 归档刷新至 `1.3.1-2d7144ac` 且 `verify-docs.sh` 第 10 项校验版本一致（`3d46b02e`）；`ConfigEncryptionCLI` Javadoc 与红线脚本第 6 项过滤（`c20ad3c8`）；记录与任务收口并打标签 `v1.3.1`（`82ac69d8`）。主源码 2294、测试类 798、迁移 300 未变；`docs/` Markdown 908→**911**（+评审报告/方案/整改记录 3 篇）。后续千行大类拆分登记 BE-116（已于 12-23～12-24 完成，见上）。

- **规模**：主源码 **2415** 个 Java 文件、测试类 **822** 个（`src/test/**/*Test.java`；`src/test` 下全部 Java 为 **856** 个，含测试支撑类）；启动入口 **13** 个（12 个部署单元含 `apex-knowledge-service` 8100 与 `apex-example` + `apex-boot-all` 组合档）。
- **12-19 多租户、DDD 护栏与低代码 dataSource 批次**（`7510b8d2`～`a59f8486`，3 次提交；BE-115）：`7510b8d2` 多租户开关缺省 `true` + 构造器参数注入（basic/example/auth-service 显式关闭）、低代码分页租户条件下推 SQL、`SchemaJsonValidator` 增加 dataSource 同源白名单、`SystemMessageHandler` 用例下沉 `SystemMessageApplicationService`、`NoAutowiredArchTest` 识别全限定 `@Value` 并修复 auth 两处字段注入、新增 `BusinessDddLayeringArchTest` 覆盖七业务库（子域感知，连接器 `WebClient` 精确例外）；`e28ada47` 红线脚本增字段级 `@Value` 扫描；`a59f8486` 计划/评审/整改记录/全量验证报告与交付文档收口（独立 R5 首轮 REQUEST_CHANGES 2 项 → 整改 → 复验 APPROVE_WITH_NITS）。主源码 2293→**2294**、测试类 797→**798**（`src/test` 全量 831→**832**）、`docs/` Markdown 903→**907**；全量 `mvnd -T1 -B clean verify` 45/45、6989 用例 0 失败 34 跳过；迁移/模块/端口/启动入口未变。`b5927de1` 纳入 12-19 全项目日报与知识快照校准（+1 篇），`docs/` Markdown 907→**908**（git 跟踪口径）。
- **12-18～12-19 低代码平台运行期元数据批次**（`993e1c3a`～`fbcb3635`，7 次提交；BE-114）：`993e1c3a` 在 `apex-system` 新增低代码表单/页面 Schema 四层实现（domain/infrastructure/application/interfaces 共 27 个主源码文件），`LowCodeRouter` 提供 `/admin-api/v1/lowcode` 17 个端点（表单/页面增删改查、发布/下线、按 `code` 读取已发布与清单），`SchemaJsonValidator` 保存前白名单结构校验；`WorkflowDefinition` 及 DTO/请求增可空 `formCode` 弱校验绑定（trim、空串归 null、长度 ≤ 100）；system **V93**（`sys_lowcode_form_schema`/`sys_lowcode_page_schema` 表）与 **V94**（低代码菜单与权限种子）、workflow **V7**（`wf_definition.form_code`）双方言迁移；`5599feea` 采纳独立 R5 首轮整改后复验 `APPROVE_WITH_NITS`，12-19 R0 关闭（`clean verify` 7049 用例 0 失败 34 跳过）。`058351ec`/`0f9861a3`/`576b69f6`/`fbcb3635` 同步计划/规格/记录/Review/任务盘/知识快照。主源码 2266→**2293**、测试类 792→**797**（`src/test` 全量 826→**831**）、`docs/` Markdown 841→**845**（git 跟踪口径；全量 899→**903**，+4 篇）；迁移 294→**300**（MySQL 150 + PG 150）；模块/端口/启动入口拓扑未变。
- **12-16～12-17 中台/DDD 重构与全栈验证批次**（`af3755da`～`e98b0191`，7 次提交）：`af3755da` BE-112 W1 按 ADR-002 方案乙把 auth/workflow/file/office/knowledge 五域共 178 个 `interfaces` 主源码由运行模块 `*-service` 迁入业务库（包名改为 `com.apex.scaffold.<域>.interfaces`，HTTP 契约/拓扑/数据库/路由未动）；`5b0d4826` W2 重写 apex-generator 模板（模板 18→19、删 5 旧模板，`migrationFragment` 拆为 mysql/postgresql 双方言直出、前端模板改 schema 化）；`ad97ee0f` 四个业务库 `*ComponentAutoConfiguration` 的 `interfaces-enabled` 开关真实化（运行模块 `scanBasePackages` 去掉业务库根包）并新增 8 个测试；`20a6e9c7` BE-113 Podman Compose 17 容器全栈实跑（8 服务注册、7 库 Flyway、端到端 200）并修复 13 项启动/配置缺陷；`c58f2958` 重构记录与独立 R5 复核、`32a39da9`/`e98b0191` 知识快照与评审收口。主源码 2265→**2266**、测试类 784→**792**（`src/test` 全量 818→**826**）、`docs/` Markdown 835→**841**（git 跟踪口径；全量 893→**899**，+6 篇）；迁移 294、模块/端口/启动入口拓扑未变。
- **12-12～12-13 办公身份与租户隔离整改批次**（`bd1b5ae1`～`1e64c34f`，17 次提交）：BE-040 auth 审计字段填充真实持久化回归；BE-074 basic 档隔离 Sentinel 专用回调与规则读取（新增 `AuthSentinelCallbacks`/`SentinelRuleMetrics`）；BE-038/BE-099 日历空绑定改走业务错误、范围查询与写入绑定可信租户；BE-102 会议室预约使用真实认证主体并补日历必填列（新增 `OfficeRequestIdentity`）；BE-103 通知/同步向导/已办审批改从安全上下文读身份；BE-104/BE-109 办公遗留数字租户表改按字符串租户编码隔离（office **V12** 双方言，新增 `TrustedTenant`）；BE-105 审批自助入口操作人只取登录用户；BE-052/BE-054/BE-108/BE-110 未读分页、单次验签与身份补齐；BE-059 auth 撤销流改 `(revoked_at, id)` 复合游标；BE-100/BE-101 交付校验与集群检查脚本修正；同日收口 BE-098 复核及上述各卡的规格/记录/台账，关闭 19 张任务卡（9+10）并清理已合并短分支与 worktree。主源码 2261→**2265**、测试类 773→**784**（`src/test` 全量 807→**818**）、迁移 292→**294**、`docs/` Markdown 819→**835**（git 跟踪口径；全量 878→**893**，+15 篇）。未改变模块、端口与启动入口拓扑。
- **12-10～12-11 复跑取证与 Javadoc 清零批次**（`b2af81ad`～`4dc94d3a`，12 次提交）：BE-097 Javadoc 重复 `<h2>` 标题两批清零（`b2af81ad` 151 个文件 + `d2c917be` 104 个，全仓无残留）；`376fc4ca` 补 Seata `store.session.mode`/`store.lock.mode` 并完成 BE-064/BE-074/BE-076 复跑取证（`docs/plans/2026-12-10-*`、`docs/records/2026-12-10-*`）；`e03afde7` `CreditServiceTest` 时区对齐、`145ec8cc` `MessageDeliveryTransactionTest` Lambda 缓存预热（消除三支 CI 时间炸弹）；台账 #223–#227 登记。`docs/` Markdown 816→**819**（git 跟踪口径；全量实为 874→**877**，随 12-11 日报入库后为 **878**）；主源码 2261、测试类 773（`src/test` 全量 807）、迁移 292、模块/端口/启动入口拓扑未变。
- **12-07～12-09 网关迁移归属与交付复核批次**（`95c034e1`～`48e60cf3`，31 次提交）：BE-088 网关自有 Flyway 迁移链（`V1__create_gateway_access_log` 把 `sys_gateway_access_log` 由 system V60 收回 `apex_gateway` 库，`spring.flyway.url` 直连绕开 DataSource；配套 compose 账号联动修复与双库迁移结构等价测试 `GatewayDualDatabaseMigrationIntegrationTest`）；BE-090 档位标识改由 `apex-common` 提供、8 个服务 JAR 全覆盖；BE-095 `iot_command` 补 `(tenant_id, status)` 索引（integration **V4**）；BE-096 system OpenAPI 类型映射改显式泛型参数消除偶发编译失败；BE-097 非环境原因未完成项排查；`e0107cd9` spotless 2.43.0→3.12.0 全仓重排、SpringDoc 门禁扩 58 个 DTO + 25 个写端点。`docs/` Markdown 806→**816**（git 跟踪口径；非 ASCII 路径另有 58 个未计入，全量实为 **874**）；测试类 772→**773**（`src/test` 全量 806→**807**，新增网关双库迁移测试），迁移 288→**292**，模块、端口与启动入口拓扑未变。
- **12-03～12-07 交付合规与认证链诊断批次**（`4e57730c` 之后 97 次提交）：BE-083 文档/脚本/配置与代码实现对齐（图表基线统一为 271 SVG / 92 MMD、services-bom 计 11 个运行模块；`mvnd -T4 -B clean verify` 45/45 BUILD SUCCESS、6723 用例 0 失败 34 跳过）；BE-084 目录规划合规整改（零文件搬迁，孤岛文档 498→479）与 BE-085 pre-commit 暂存态活文档指针检查；BE-086 补齐 39 份模块 README 与根级 `SECURITY.md`/`NOTICE`（44/44 模块 README 齐备）；BE-087 交付合规整改（CI 四工作流纳入校验、`charts/` 与 k8s、PMD 阻断、GHCR 镜像发布）；BE-091 dependabot 14 个 PR 首轮门禁（6 全绿 / 8 失败，大版本一律不合并）；BE-092 认证链可观测性加固与 403 归因更正（`TokenServiceImpl` 回退至 `28e10fbc` 形态，真实根因为前端三处联调前置，按「诊断加固 + 归因更正」关闭）；12-07 收尾 BE-093/BE-094 修复 IoT 命令与 workflow 超时扫描缺租户上下文（改用 `TenantContext.withTenant(Mono)` 装配 ThreadLocal、枚举 SQL 只读直查不绕拦截器，R5 `APPROVE_WITH_NITS` 两项已清零）并登记 BE-095 索引评估，全仓 spotless 违规清零、spring-security 6.5.11、CI actions 版本经 dependabot 升级。`docs/` Markdown 793→**806**（git 跟踪口径；另有 58 个非 ASCII 路径文件被 `git ls-files` 引号转义而未计入，全量实为 864）；主源码/测试类 2261/**804**→2261/**806**，模块、端口、迁移（288）与启动入口拓扑未变。
- **12-01～12-02 微服务成熟度整改与 datetime 契约批次**（`1bdea16f`～`4e57730c`，40 次提交）：BE-073 S1 收敛孤儿域表（system **V92** 删表）并隔离 office 文档租户（office **V11**）、S2–S4 多运行时与云原生部署基线；BE-063 缓存可开关（`features.cache=false` 补 `NoOpCacheService`/`NoOpCacheConsistencyService`/`NoOpAuthorizationCache` 降级）与邮件装配收敛；BE-078 datetime 契约（接口新增 datetime 字段、auth **V66** 时间列规范化）；BE-079 能力目录 SLO 告警接线 + API 契约敏感变更门禁 + 能力版本对齐发布版本；BE-080 修复 `OpenAppAdminService` 双构造器致 basic 启动失败；BE-081 SpringDoc 覆盖率整改（错误映射提取 `ConfigDetailErrorMapper` 独立组件）与 CI 红基线修复（`BuildPathContractTest`/`InitBuildEnvTest` 去 `/bin/zsh` 硬编码）。主源码 2255→**2261**、测试类 792→**804**、`docs/` Markdown 779→**793**（14 篇：specs/records/reviews/plans/ops 与 2 篇全项目日报）。未改变模块、端口与启动入口拓扑。
- **11-26～11-28 治理收尾与 Sentinel 基线批次**（`1246f45a`～`4eeda335`）：BE-066 四切片文档对齐（时序图 90/91 `_v2` 成对修订、脚本索引与注释对齐、环境模板与 Nacos README 口径对齐）；BE-067～BE-070 缺陷整改（清理 `interests` 死白名单与 Sentinel 死规则、修正 aggregation `todo` 配置前缀死键并新增 `TodoPropertiesYmlBindingTest`、system prod 模板管理端口对齐 8083、删除根级 `monitoring/` 重复目录）；BE-071 Sentinel 静态基线逐条路由证据审计清理（13/44 号图 `_v2`）；BE-072 Sentinel 动态种子对齐与模板遮蔽修正（44 号图 `_v2` 计数同步为 6 限流 + 2 熔断）。测试类 791→**792**，`docs/` Markdown 772→**779**（4 篇 `docs/records`、1 篇 `docs/specs`、2 篇全项目日报）。未改变模块、端口与启动入口拓扑。
- **11-24～11-25 发布聚合与注释整改批次**（`4a0d6782`/`71561a5f`/`4c23c4ac`）：`4a0d6782` 发布工作区更新（新增 20 篇 `docs/specs|plans|records|reviews|archived` 文档，涵盖 BE-063 韧性方案分波、BE-064 构建门禁、BE-065 PMD 规则；auth 的 `OauthConsentPort` 替换旧 `OAuth2ConsentPort`、新增 `PasswordRecoveryOperations`，主源码 2254→**2255**；新增 `LocalCacheServiceTest`、`KubernetesReleaseContractTest`、`MysqlClientTest`，测试类 788→**791**）；`71561a5f` 修复办公字段填充覆盖率并收紧 springdoc 门禁；`4c23c4ac` 按增强 Javadoc 规范整改全仓注释（仅注释，计数不变）。`docs/` Markdown 752→**772**。未改变模块、端口与启动入口拓扑。
- **11-19～11-23 治理对齐与注解批次**（`a0be46bb`～`90a2f783`）：BE-044～BE-048 治理对齐（规则文档与 Javadoc 扫描器适配两级布局、messaging/spi 指南与测试文档对齐）、BE-049 全模块代码评审与 `c41f4fa1` 重建测试报告汇总工具链（扫描真实 reactor，新增 `TestReportSummary`）、BE-050～BE-059 任务登记、BE-060 springdoc 注解战役（`5f14b5a5` 门禁扩至全模块 + `334c0f04` 全模块 Handler 补 `@Operation`/`@Schema`）；同时 `9a59ee2e` 收敛派发表并修授权/缓存正确性、`43e33baf` 加固 SPI 发现与集成校验（新增 `InternalEndpointErrors`、`MqLocalTransactionAutoConfiguration`、`NotificationConsumerAutoConfiguration`、`FileAuditFieldFillHandler`），主源码 2249→**2254**、测试类 780→**788**；图表新增 16 对（130–145），`docs/` Markdown 736→**752**。未改变模块、端口与启动入口拓扑。
- **11-18 办公日历与治理批次**（`1731b622`/`12d7fdd4`/`5080efac`/`61a7499f`～`b177605d`）：BE-037 补 feishu/dingtalk/wecom 三平台日历客户端、BE-038 扩展日历端口详情/更新（新增 5 个主源码类）；`5080efac` 在 auth/office 补装配审计字段填充器（`AuditFieldFillHandler` ×2）并新增对应测试，另有 `CalendarClientContractTest`，测试类 777→**780**；同批 BE-041 Javadoc 评审、BE-042 多智能体并行协作治理落地，`docs/` Markdown 727→**736**。未改变模块、端口与启动入口拓扑。
- **11-17 办公/系统契约修复**（`3436123b`）：审批租户上下文、菜单空集合语义、授权快照兼容；新增 `ApprovalProcessRepositoryImplTest`，测试类 776→**777**；同日 `67a14107` 登记 BE-036 联调修复方案与索引（`docs/` Markdown 726→**727**）。
- **11-15～11-16 加固批次**（`8d489f4e`/`acc7baad`/`0e0c480e`/`ef5c4337`/`db968c70`/`72773898`/`2807632e`）：JWKS kid 选钥分支补齐 file/integration/aggregation、阻塞调度器租户上下文、masking 令牌家族兼容、auth 刷新令牌事务内原子轮换与重放撤销（auth **V65**）、知识库文档删除改持久清理凭证并统一问答错误协议（knowledge **V2**）、Javadoc 与构造器注入收口；未改变模块与端口拓扑。
- **主线《评审收口调整方案》**（`docs/08-project-management/plans/unified-auth-tenant-platform-remediation-plan.md`）：
  - 批次 **A（A1–A7 统一认证）已完成并提交**（10-31）。
  - 批次 **B（B1–B9 多租户）已完成并提交**（10-31～11-01，B9 为 M2 收官）。
  - 批次 **C 除 C4 外完成**（C0–C3、C7–C9；11-02 补齐 C8/C9 验证）。
  - 批次 **D 完成 D1/D2/D4/D5/D6**（D5 共享数据服务层 11-02 提交）；**D3 为文档沉淀**，`/open-api` 路由已补。
  - 批次 **E1–E4 已完成并提交**（11-02）：`apex-integration`（connector/device 双子域）+ `apex-integration-service` 8094，含 EMQX ACL 与真实环境验证。
- **中台架构整改 G1–G8**（`docs/08-project-management/plans/middle-platform-remediation-plan.md`）：11-10 提交 `3b61027b` 实施完成——服务侧能力二次校验默认开启、auth 域分层倒置清理、治理字段与守卫覆盖补齐；`clean verify` 6,251 测试通过，真实 Nacos/MySQL/RocketMQ/EMQX/Seata TC 与第三方消费方验收仍未验证。
- **Maven 分组**：`63e858b1`（11-13）根聚合收拢为七组并新增 6 个分组 parent（根直接 7 组、递归 44 模块/含根 45 项目，11-14 两级布局后计数；22 叶子迁移 parent、13 保留 services-bom 继承），`bba338e5` 同步文档与图表；11-13 同批提交聚合服务、办公双库迁移回归与 K8s 八服务拓扑；11-14 第二阶段叶子物理归位（37 叶子移入分组父目录、-pl 冒号化、Containerfile 两级化，起于 `4d1d9008`/`82c0632e`/`81b16a51`/`93d0015b`）。**11-14 分组收尾核验入库**（CI 八服务矩阵、start-local 数据源注入收窄、R-01 关闭、文档基线刷新，见 14.6 节），**同日 RAG 知识库落地提交**（后端 `a63e6666` 140 文件 / 前端 `1efc3cf` 8 文件，45/45 模块 verify 全绿），同日 B5/B6（`1f60da62` 测试路径适配、`e968a02d` 文档与图表同步）提交后，11-14 17:10 实测工作树 **16 项全部为修改**（`.gitignore`、`README` 与若干测试/方案文档的两级布局收尾），**不得把在途改动当作已提交**。
- **结构债**：`apex-system` 仍四层合一（interfaces/application/domain/infrastructure 同包），993 个主源码文件（12-26 实测）；C4/D07 已于 2026-11-01 裁决维持现状不实施（记录于 `docs/08-project-management/plans/platform-closure-remediation-plan.md`）。

## 7. 下一步

1. **C4 已裁决维持现状不实施**（interfaces 层留在 `apex-system`，记录于 platform-closure-remediation-plan.md），不再作为待办；M3 组件化按后续排期推进。
2. 后续提交前先跑 `mvnd -T4 -B clean verify`；改动网关过滤器或事件桥时仍需复核租户/MDC 传播（11-07～11-08 的 68 项在途改动已提交）。
3. P0 迁移验证仍未准出（`verified_union` 未达 586/586），Java 21 正式切换口径未收口 —— 属口径问题，汇报须显式声明。
4. 方案 E 之后的 P1 项（集成域规则引擎、设备影子 desired 写接口）按需排期。

## 8. 指针

| 想知道 | 去哪 |
| --- | --- |
| 协作约束（唯一权威） | `AGENTS.md` |
| 项目地图 / 模块职责 | `docs/reference/ai-knowledge/01-project-map.md` |
| 架构现状与完成度 | `docs/reference/ai-knowledge/02-apex-scaffold-current-state.md` |
| 约定与陷阱全文 | `docs/reference/ai-knowledge/03-conventions-and-pitfalls.md` |
| 批次状态与证据缺口 | `docs/reference/ai-knowledge/06-delivery-status-and-next.md`、方案原文 |
| **变更流水台账（每次改动登记）** | `docs/reference/ai-knowledge/07-change-memory.md` |
| 路由登记 | `docs/03-api/API_ROUTES.md` |
| 跨仓变动台账 | `.workbuddy/memory/PROJECTS.md`（私有目录，不入版本库） |

## 9. 维护规则

- 只在**结构性变化**（新增/删除模块、迁移归属变更、批次推进、端口或库变更）时改本卡，并同步知识库对应篇。
- 所有数字带采集日期；与源码冲突时以源码为准并回改本卡。
- 卡片保持一页：新增内容先进知识库，本卡只留结论与指针。
- **变更必登记**：任何改动都要在 `docs/reference/ai-knowledge/07-change-memory.md` 追加一条（六字段：日期/类型/摘要/提交/证据/影响面），并在提交信息末行写 `memory: 07-change-memory.md#<条目>`；规则见 `docs/specs/project-governance.md` §5.4。
- **层级契约（可选）**：可在同日顺手同步 `.workbuddy/memory/MEMORY.md` 作为本地便利镜像。该文件位于 §5.1 允许忽略的 AI 私有目录，**不纳入版本库、不作验收项**；验收只看 `docs/reference/ai-knowledge/07-change-memory.md` 条目与提交 `memory:` 标记。冲突时以本卡与源码为准。
- 超 30 天的当日日志移入 `.workbuddy/memory/_archive/YYYY-MM/`，不再留在 `memory/` 根层。
