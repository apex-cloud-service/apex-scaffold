# apex-scaffold × apex-admin-web 全功能前后端联调测试实施计划

## 1. 目标与验收口径

目标：在隔离的真实后端环境中，用真实浏览器与真实 API 覆盖 `apex-admin-web` 全部功能页面/接口，与 `apex-scaffold` 网关及全部运行服务联调，定位并最小修复两仓缺陷，最终给出一份可复现、可追溯的通过/阻塞矩阵。

验收口径：

- 真实链路：不通过 `page.route` 拦截接口、不伪造 JWT、不绕过网关/认证/权限链；除明确标记 `BLOCKED` 的第三方依赖外，全部走真实后端。
- 覆盖完整性：`src/router/dynamic.ts` 的 `VIEW_REGISTRY` 全部视图、全部独立路由（登录、OAuth2、密码找回、分享兑换、个人中心、低代码渲染等）及全部 `src/api/*.ts` 业务接口模块，均在覆盖清单中有对应测试或明确的 `BLOCKED` 原因，不允许静默遗漏。
- 通过标准：全量套件 `Failures: 0 / Errors: 0`；发现并修复的缺陷有回归用例且重跑通过；阻塞项仅限外部凭据/不可用外部环境，并逐项记录证据与原因。
- 环境决策（已确认）：使用隔离 Podman 临时栈；发现缺陷直接最小修复并回归；外部依赖本地可起则真起（如 Meilisearch、RocketMQ、Keycloak、EMQX 容器），否则标记 `BLOCKED`，不用 mock 冒充通过。
- 不提交、不推送 Git；保留两仓现有未提交改动（`MEMORY-CARD.md`、知识库文档、日报等）不被覆盖或清理。

## 2. 现状分析

- 前端默认 `npm run test:e2e` 使用 `playwright.config.ts`，全部接口在 `e2e/helpers.ts` 中经 `page.route` 打桩，只证明前端逻辑，不证明真实联调。
- 现有真实后端用例仅 `e2e/lowcode-real-backend.spec.ts`：依赖 `apex-scaffold/scripts/dev/run-real-browser-e2e.sh` + Docker，仅启动 `apex-system-service`，用自签 JWT 绕过认证与动态菜单，只覆盖低代码 3 条流程。
- 前端 `scripts/test/integration/` 已有成熟的隔离栈基础：`podman-verify.yml` 启动 MySQL/Redis/auth/system/office/workflow/file/integration/knowledge/gateway/admin-web；`podman-verify.sh` 负责 tmpfs 校验、Flyway 就绪、admin 账号绑定补偿、域权限 fixture、JWKS 同步、授权材料热更新、网关恢复、清理与 `VERIFY_KEEP_STACK=1` 诊断。
- 现有隔离栈缺口：未包含 `apex-aggregation-service`、`apex-job-service`、`apex-masking-service`；`prepare-authorization.sh` 只能连同临时栈一起启动，不能只产出授权材料；前端容器未对宿主暴露端口，无法直接运行宿主 Playwright 全量套件；无按页面/API 的覆盖清单与汇总报告。
- 受保护业务域（office/workflow/file/integration/knowledge）需要授权中心 HTTPS 快照与按租户映射的 reader token，不能关闭或伪造；现有栈已有自签 CA + TLS sidecar + 真实登录签发 reader token 的方案。
- 两仓当前均在 `dev` 分支，工作区存在未提交文档改动，必须保持不动。

## 3. 关键决策

1. 联调入口集中在现有前端隔离栈：扩展 `apex-admin-web/scripts/test/integration/podman-verify.sh` 新增 `--fullstack` 模式，避免再造一套 Compose/夹具逻辑；保留现有模式与旧 `run-real-browser-e2e.sh` 行为不变。
2. 栈内跑生产形态前端容器（Nginx 反代），只在 `127.0.0.1:${VERIFY_WEB_PORT}` 发布前端端口；宿主 Playwright 以真实浏览器访问该端口，同时验证 Nginx 反代、SSE 与 WebSocket 转发。脚本启动前动态选空闲端口，并把该 origin 加入网关/办公 CORS/WS 允许来源。
3. 全量后端服务：auth/system/office/workflow/file/integration/aggregation/job/masking/knowledge/gateway + MySQL/Redis；按需启用 Meilisearch、RocketMQ、Keycloak、EMQX 等可选 profile。JAR 与前端镜像每次由当前代码新鲜构建（可设跳过开关加速迭代），版本从根 POM 读取，避免硬编码 `1.3.1` 漂移。
4. 隔离栈数据库使用 tmpfs，每次销毁重建；测试账号仅使用隔离库种子 `admin/admin123`，授权材料临时目录权限 `0700/0600` 且不入库。
5. 测试数据统一使用 `e2e_<模块>_<唯一后缀>` 前缀，写入用唯一后缀并在 `finally` 通过真实 API 清理；写操作用例单 worker 串行执行，避免状态互相污染。
6. 外部依赖口径：本地容器可启动的走真实链路（Meilisearch 索引/检索、RocketMQ 通知推送、EMQX MQTT、Keycloak SSO、本地 HTTP 回显服务承接 webhook/数据源代理）；云对象存储、真实 LLM Key、短信/邮件/微信/钉钉通道、外部组织平台等无凭据或不可达项标记 `BLOCKED`，记录缺失条件与未执行用例。

## 4. 具体改动

### 4.1 隔离全栈编排与夹具

- `apex-admin-web/scripts/test/integration/podman-verify.yml`
  - 依据后端 `podman-compose.yml` 当前定义，补齐 `apex-aggregation-service`（8098）、`apex-job-service`（8095）、`apex-masking-service`（8096）的 JAR 挂载、环境变量与网关路由 `ROUTE_AGGREGATION_URI/ROUTE_JOB_URI/ROUTE_MASKING_URI`。
  - 为各服务分层设置堆与元空间上限（核心业务服务沿用 384m/192m 级别，aggregation/job/masking 等轻量服务下调到 192m/128m/小 direct memory），控制 11 个 JVM 在现有 Podman 资源内启动；仍按分批就绪并保留 720s 启动窗口。
  - 新增可选 profile：`meilisearch`（接 knowledge 检索）、已存在的 `rocketmq`、以及按需的 `keycloak`/`emqx`；新增一个只读/回显的本地 HTTP fixture 服务用于 connector webhook、lowcode 数据源代理等真实 HTTP 下游。
  - 允许 `CORS_ALLOWED_ORIGINS`、`OFFICE_MESSAGE_ALLOWED_ORIGINS` 包含 `http://apex-admin-web` 与 `http://127.0.0.1:${VERIFY_WEB_PORT}`；knowledge 服务补 Meilisearch 地址与索引配置。
- `apex-admin-web/scripts/test/integration/podman-verify-fullstack.yml`（新增覆盖文件）
  - 仅为 `apex-admin-web` 增加 `127.0.0.1:${VERIFY_WEB_PORT}:80` 端口映射；不改变其余服务“仅栈内网络、无宿主端口”的隔离语义。
- `apex-admin-web/scripts/test/integration/prepare-authorization.sh`
  - 拆出“仅生成授权材料”模式（如 `--materials-only`）：不启动/污染隔离栈，生成自签 CA、TLS 证书、仅含 CA 的 truststore、带占位 token 的 `authorization.yml` 与固定随机验证密钥文件；保留现有交互模式。
  - 确认 `authorization.yml` 覆盖 office/workflow/file/integration/knowledge 各域 `security.authorization` 前缀与 reader token 映射；临时目录退出清理。
- `apex-admin-web/scripts/test/integration/podman-verify.sh`
  - 新增 `--fullstack` 模式：
    1. 取项目锁，校验项目无残留资源；检测 `VERIFY_WEB_PORT`/动态取空闲端口；
    2. 加载固定 JDK/mvnd 环境（`scripts/build/init-build-env.sh`），按根 POM 递归构建所需服务 JAR（`-DskipTests package`，可 `VERIFY_SKIP_BUILD=1` 跳过）；构建前端镜像；
    3. 调 `prepare-authorization.sh --materials-only` 生成临时授权材料并导出 `VERIFY_AUTHORIZATION_CONFIG_DIR`；
    4. 按现有流程启动基础设施与全部服务，校验 tmpfs、Flyway 全成功、`admin` 账号绑定、域权限 fixture、JWKS、授权快照可用与含所需权限码、reader token 更新与受保护服务重启、网关恢复；
    5. 启动前端容器并等待 Nginx 反代健康、验证码与 JWKS 就绪；
    6. 宿主机执行 `npx playwright test --config playwright.real.config.ts`，透传 `REAL_BACKEND_E2E=1`、`REAL_E2E_BASE_URL=http://127.0.0.1:${VERIFY_WEB_PORT}`、`REAL_E2E_ADMIN_USERNAME/PASSWORD`（默认隔离种子账号）；收集退出码，失败时输出脱敏分类摘要与日志尾部；
    7. 清理容器、网络、临时授权材料与证书，不删除卷；`VERIFY_KEEP_STACK=1` 仅用于诊断。
  - 保持现有 `--frontend-test`、`--governance-reads` 等模式行为不变。
- `apex-admin-web/package.json`
  - `"test:e2e:real": "bash scripts/test/integration/podman-verify.sh --fullstack"`；新增 `"check:e2e:coverage"` 调用覆盖清单校验脚本；不修改既有 `test:e2e` 打桩语义。

### 4.2 真实后端测试基础

- `apex-admin-web/playwright.real.config.ts`（新增）
  - `testDir: './e2e/real-backend'`；不配置 `webServer`，`baseURL` 取 `REAL_E2E_BASE_URL`；`fullyParallel: false`、`workers: 1`、`retries: 0`；timeout 与 expect 适配冷启动；`reporter: list + junit + json + html`，产物分别写入 `reports/e2e-real/`；`trace/screenshot/video` 仅失败时保留，且报告不得包含令牌/cookie/密码。
- `apex-admin-web/e2e/real-backend/helpers.ts`（新增）
  - 真实 UI 登录：打开 `/login`，等待验证码图片，提交隔离管理员凭据与验证码占位（认证中心不消费旧 captcha 字段），等待身份、角色、权限、菜单真实返回并到达目标路由；支持按需切换普通用户/无权限用户验证 403/隐藏按钮。
  - 真实会话工具：从页面应用存储或登录响应后的真实会话取得 access token 供 `APIRequestContext` 夹具/清理使用；严禁日志打印完整令牌、cookie 或密码。
  - `expectOk` 断言 HTTP 200 且 `code === 0` 并校验关键数据形状；`uniqueName`；`cleanupRegistry` 在 `finally` 调真实 API 删除夹具；网络/页面错误收集器（断言无未预期 `pageerror`、console error、非预期 4xx/5xx，负向用例显式允许）。
  - 禁止 mock 守卫：静态检查 `e2e/real-backend/**` 不得出现 `page.route`/`route.fulfill`/自签 JWT 逻辑（除 OAuth2 流程中必要的浏览器导航外）。
- `apex-admin-web/e2e/real-backend/coverage-manifest.ts`（新增）与 `apex-admin-web/scripts/test/integration/check-real-backend-coverage.mjs`（新增）
  - 清单按“页面/路由 → spec 文件与用例名；API 模块 → spec 或 BLOCKED 原因”登记 `VIEW_REGISTRY` 全部组件、全部静态/公开/低代码渲染路由、全部 `src/api/*.ts` 模块。
  - 校验脚本解析 `src/router/dynamic.ts` 的 `VIEW_REGISTRY`、`src/api/*.ts` 与 `src/router/index.ts` 独立路由，对照清单：缺项、未知项或 BLOCKED 无原因即失败。
- `apex-admin-web/scripts/test/integration/report-real-backend.mjs`（新增）
  - 合并 Playwright JSON 结果与覆盖清单，输出 `reports/e2e-real/coverage-matrix.md/json`：每页面/模块一行，状态 PASS/FAIL/BLOCKED、对应用例、耗时、失败 traceId 与原因；同步生成精简 Markdown 报告供入库。

### 4.3 测试批次与覆盖内容

均放在 `apex-admin-web/e2e/real-backend/`，每个用例优先通过动态菜单进入页面，验证真实请求和页面关键渲染；写能力页面覆盖“新增/编辑/状态变更/删除或生命周期”主链路与关键负向/权限链路；仅 API 可达或页面未暴露的接口在真实登录后经 `APIRequestContext` 验证并纳入清单。

1. `auth-session.spec.ts`
   - 登录、登出、会话恢复、角色/权限/菜单加载、验证码错误/密码错误提示；access token 过期或撤销后的真实 401 → 真实 `/auth/v1/refresh` 单飞刷新与请求重放（优先用隔离栈短 TTL/真实撤销触发，不用 `page.route` 伪造）；刷新失败清理会话跳登录。
   - OAuth2 授权码 + PKCE 同意页/回调/换码（隔离库准备 localhost 回调测试客户端）；密码找回表单校验与流程；会话在线列表/强退；MFA 设置与验证挑战（若页面/接口已开放）；多租户隔离：创建测试租户与用户，校验跨租户不可见与无权限 403。
2. `dashboard-monitor-profile.spec.ts`
   - 工作台聚合数据与降级提示、通知 SSE 建连与未读角标、全局搜索、个人中心资料/角色/权限；监控大盘五个接口、登录日志、操作审计、API 调用日志（先产生真实请求）、在线用户/在线会话强退、运维健康、运行时日志、业务日志、定时/业务监控页；403/404 页面。
3. `system-org.spec.ts`
   - 用户列表/新增/编辑/启停/分配角色/强退/导出；角色与权限 CRUD、授权；菜单树 CRUD/状态；部门树 CRUD；字典类型与数据 CRUD/启停（字符串 ID 精度回归）；参数配置 CRUD/启停；定时任务 CRUD/立即执行/日志；数据库配置当前库信息/连接测试/生成配置/数据源 CRUD 与指标；代码生成器数据源、表扫描、向导预览、生成任务列表与下载/查询。
4. `platform-governance.spec.ts`
   - 租户台账创建/生命周期/配额/初始化引导、租户套餐、能力目录与用量、开放平台应用 CRUD、认证配置、SSO 配置/回调（本地 Keycloak 可用时真实跑，否则 SSO 外部登录步骤 BLOCKED）、安全配置/MFA/IP 访问控制、脱敏规则只读与批量试算、租户管理员自助与跨租户拒绝。
5. `workflow.spec.ts`
   - 流程定义设计器新建/保存/校验/发布/启停；定义列表、分页契约；发起流程（含表单数据透传）；待办任务通过/驳回/转办/委派/回退；实例列表/详情/挂起/恢复/终止与统计；表单字段在任务与实例详情的回显；无权限用户访问被拒。
6. `office.spec.ts`
   - 站内信收发/撤回/重发、WebSocket 票据握手与 ping/pong、未读与收件箱分页；审批发起/待办/通过/拒绝/撤销；日历事件 CRUD/区间查询；办公文档 CRUD/复制/移动/删除；会议室列表/预订/取消；平台绑定列表/审批/解绑；办公平台配置/控制台；统一通知模板 CRUD 与投递记录、通知留痕；组织部门/员工查询与同步向导（外部办公平台凭据缺失的同步执行步骤 BLOCKED）。
7. `data-file.spec.ts`
   - 文档管理、图表管理与数据查询；文件普通上传、分片上传、增强上传/裁剪/粘贴路径、下载与对象名契约；文件分享创建、列表、公开兑换页；表格/图标展示；上传失败与类型/大小校验负向用例。
8. `lowcode.spec.ts`
   - 表单/页面 CRUD、表单设计器与页面设计器保存/预检/预览；发布/下线/批量发布/批量下线、发布快照、版本历史、差异对比、回滚与克隆；菜单绑定与 `/lowcode/render` 运行期渲染（visibleWhen、compute、动态属性、提交流程表单数据）；数据模型 CRUD、字段/关系元数据与 MySQL/PostgreSQL DDL 预览；数据源服务端代理（指向栈内 HTTP fixture，校验白名单、占位参数、Authorization 透传与 `Result.data` 解包，未配置/未发布/越权拒绝）；应用模板包资产库与引用完整性校验。
9. `integration-iot.spec.ts`
   - 连接器 CRUD、凭据管理、出站调用/入站 webhook（经栈内 HTTP fixture 验证真实请求与签名，外部第三方凭据缺失的预置连接器 BLOCKED）；IoT 设备注册/列表/详情、设备影子、遥测查询、命令下发（HTTP 真实路径；MQTT 在 EMQX profile 可用时真跑，否则 BLOCKED）、规则 CRUD/启停与命中验证。
10. `knowledge.spec.ts`
    - 知识空间 CRUD；文档上传/解析/分块/删除/重建索引与状态流转；Meilisearch 真实混合检索（起 `meilisearch` profile，校验索引写入与检索结果）；RAG 问答编排与 SSE 流（有可用 LLM 配置时真跑；无 Key 时流式对话链路标记 BLOCKED 并保留已通过的检索/索引证据）。
11. `external-gated.spec.ts`
    - 单独标记需要外部环境的链路：Keycloak SSO 登录、XXL 任务执行、Seata 分布式事务场景、MinIO/云对象存储后端、短信/邮件/微信/钉钉/外部办公平台。脚本按环境变量决定执行；本地可起容器则真实执行，否则每项以明确原因 `BLOCKED` 记录，不记为通过。

### 4.4 缺陷修复与回归

- 按批次执行并逐失败分类：后端缺陷 / 前端缺陷 / 联调夹具或环境问题 / 外部依赖 `BLOCKED`。
- 后端修复必须遵守项目红线：`RouterFunction` + Handler、构造器注入禁 `@Autowired`、Lombok、MapStruct、Javadoc、`@Tag/@Operation`、不阻塞事件循环、不改历史 Flyway、不放宽租户/权限/授权校验、不引入测试放行开关；修复后补对应单测/集成测试。
- 前端修复保持现有 API 封装、分页口径、权限指令与会话工具约定；补 Vitest 或相应 E2E 回归。
- 每批次修复后先重跑该批次真实后端用例，再跑相关前端单测与后端受影响模块测试；最后做一次从空库开始的全量真实栈重跑。
- 不修改/跳过失败断言来“通过”；仅修复真实缺陷或修正测试自身错误假设，并记录原因。

### 4.5 证据与文档收口

- 生成证据：`apex-admin-web/reports/e2e-real/`（JUnit/JSON/HTML、覆盖矩阵、报告）；运行日志仅保留脱敏摘要与 traceId。
- 两仓任务登记：按各自治理规则在 `docs/tasks/project-tasks.md` 登记本次联调任务及状态，不覆盖他人条目。
- 报告与台账：在两仓现有规范目录各落一份联调记录（前端 `docs/records/`、后端 `docs/06-testing/` 或 `docs/records/`，同步更新对应 README 索引），内容包括：环境基线、JAR/镜像构建 SHA、测试范围统计、逐模块 PASS/FAIL/BLOCKED 矩阵、修复清单与回归命令、未验证边界与阻塞原因、回滚方式；按规则在记忆台账追加条目（如有变更）。
- 不改动两仓现有未提交的他人文档；不执行 Git 提交/推送。

## 5. 实施顺序

1. 基线与登记：确认两仓分支/脏文件清单并记录基线 SHA；在两仓任务大盘登记任务；运行现有静态 API 对照 `node scripts/test/integration/api-route-audit.mjs` 与前端单测/构建确认起始状态。
2. 隔离栈落地：完成 Compose 补服务/内存配置、`--fullstack` 编排、授权材料 only 模式、前端端口发布与 CORS；先跑通一个最小真实用例（真实登录 → 动态菜单 → 工作台）验证全链路、授权、SSE/WS 与清理。
3. 测试基础落地：`playwright.real.config.ts`、helpers、覆盖清单与校验脚本、报告生成脚本；先让清单覆盖率检查与一个批次通过。
4. 分批联调与修复：按 `auth-session` → `dashboard-monitor-profile` → `system-org` → `platform-governance` → `workflow` → `office` → `data-file` → `lowcode` → `integration-iot` → `knowledge` → `external-gated` 执行；每批完成缺陷修复与回归后更新清单状态。
5. 全量复跑与门禁：销毁重建空库栈，执行一次完整真实后端套件；执行覆盖校验、静态 API 对照、前端质量门禁、后端受影响模块测试与最终全量 `clean verify`。
6. 报告收口：生成覆盖矩阵/报告，更新两仓任务与记录文档，向用户汇报通过/修复/阻塞清单及证据路径。

## 6. 验证命令与通过标准

- 全量真实联调（一键、隔离栈）：
  - `cd /Users/work/apex-admin-web`
  - `npm run test:e2e:real`（即 `bash scripts/test/integration/podman-verify.sh --fullstack`）
- 覆盖清单与静态对照：
  - `cd /Users/work/apex-admin-web && npm run check:e2e:coverage && node scripts/test/integration/api-route-audit.mjs`
- 前端回归门禁：
  - `cd /Users/work/apex-admin-web && npx vue-tsc --noEmit && npx vitest run && npm run lint && npm run format:check && npm run build && npm run test:e2e`
- 后端回归门禁（固定环境，低于并行度按规范）：
  - `cd /Users/work/apex-scaffold && sdk env && mvnd -T4 -B clean verify`
  - 联调中定向验证：`mvnd -T4 -B -pl :<受影响模块> -am test`
- 判定：覆盖清单无未登记页面/API；全量真实用例 0 失败；`BLOCKED` 项均有可复现缺失条件与证据；两仓回归门禁全绿；报告与任务留痕齐全。

## 7. 假设、风险与边界

- Podman 资源风险：11 个 JVM + MySQL/Redis 可能逼近现有 8GiB 限制；先行分层内存调优与分批就绪，若仍 OOM 则记录所需资源配置，并在不放宽核心业务覆盖的前提下把可选外部服务拆到独立 profile 批次，核心业务栈不得跳过。
- 授权材料与密钥仅存在于临时目录/进程环境，退出清理；不得提交到仓库、日志或测试报告。
- 隔离栈空库种子取决于当前 Flyway 迁移与现有验证脚本的权限/账号夹具；如迁移后发现契约不一致，以后端真实迁移为准修复测试夹具或后端缺陷，不修改历史迁移。
- 第三方外部系统（真实 LLM Key、云对象存储、短信/邮件/微信/钉钉、外部 SSO/组织平台）无法凭空具备凭据时明确 `BLOCKED`；本地容器可启动的 Meilisearch/RocketMQ/Keycloak/EMQX 优先真实运行。
- 测试运行时间较长，单轮可能受冷启动与多 JVM 资源争抢影响；超时诊断为环境问题时先重跑/降并发确认，不弱化断言。
