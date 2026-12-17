# 2026-12-16 全栈编排（Podman Compose）实跑验证与启动缺陷修复

- 任务号：BE-113（业主 2026-12-16 直派，执行体代登，待主控追认）
- 关联：BE-112 / FE-037 收尾（补齐「网关 + Nacos + MySQL 全栈编排未运行」的未验证边界）
- 执行基线：`apex-scaffold` `dev @ 23c34b3` + 未提交工作区（含 W1/W2）＋ 本轮修改 15 文件
- 执行者：ZCode（单写者，工作区串行）
- 独立 R5：未参与执行的独立上下文只读复核（见 §7）

## 1. 范围

按 2026-12-16 业主「继续完成未彻底完成任务」及后续「修复全栈编排未验证」指令，使用仓库自带 `podman-compose.yml` 在本地 OrbStack Podman VM 上真实运行完整全栈拓扑：

`gateway + auth + system + workflow + office + file + integration + aggregation + job + admin-web + Nacos + MySQL + Redis + Meilisearch + Loki + Alloy`（外加一次性 `security-key-check`），并执行登录、鉴权与各域接口的端到端 HTTP 探测；本轮仅修复验证过程中暴露的启动/配置缺陷，不改业务语义与 HTTP 契约。

## 2. 执行方式（真实全栈拓扑）

- 镜像：按 `Containerfile.quick` 以 `target/*.jar`（含 W1 迁入业务库的 interfaces 类）构建 9 个服务镜像；`admin-web` 用既有 `apex-admin-web:latest`（v1.3.0 同源构建）；基础镜像 Nacos v2.4.3、mysql:9.0、redis:7-alpine、meilisearch:v1.10、loki:3.0.0、alloy:v1.0.0。
- 编排：`podman-compose -p apex-fullstack-verify -f podman-compose.yml up -d --no-build`，环境变量 `KEYCLOAK_ENABLED=false`、`SYSTEM_PORT=18082`（宿主 8082 被占用）、`WEB_PORT=18080`（rootless Podman 无法绑定 <1024 端口；属环境边界非代码缺陷）、`APEX_DEPLOY_TOOL_JAR` 指向 `apex-tools-deployment` 产物。
- 观测：容器状态与 healthcheck、各服务 `/actuator/health/readiness`、网关 `lb://` 路由经真实 JWT 的 HTTP 探测、Nacos 服务清单、MySQL 各库表数与 Flyway 版本。

## 3. 实跑发现的缺陷与修复

| # | 现象（实跑） | 根因 | 修复 | 文件 |
| --- | --- | --- | --- | --- |
| 1 | system-service 启动失败：`DefaultEncryptionService` 抛 `必须配置数据加密密钥`；所有 `apex.*` 业务配置（license/cache/events/security/mq 等）未生效 | `application.yml` 历史缩进错位：`operation-log:` 之后的 `license/api/.../security/mq` 大段 2 空格键挂在 `operation-log` 下，而非 `apex:` 根下；`apex:` 根下只有 internal-auth/seata/features/open-api/auth-center-permission/governance/blocking-io/generator | 把整段配置移回 `apex:` 根下（`operation-log` 仅保留原 5 个键）；两处副本同步：组件库 `apex-components-parent/apex-system/.../application.yml` 与运行模块 `apex-services-bom/apex-system-service/.../application.yml` | `apex-services-bom/apex-system-service/src/main/resources/application.yml`、`apex-components-parent/apex-system/src/main/resources/application.yml` |
| 2 | system-service 验签认证中心 RS256 令牌报 `未找到 kid 对应的验签公钥`（`apex.jwks` 缺失，网关转发后 401） | 服务运行模块 yml 未声明 `apex.jwks.*`（只在组件库 application.yml 有，依赖 jar 内 application.yml 不会被 Spring Boot 加载） | 在运行模块 yml 的 `apex:` 下补 `jwks.remote-url` / `jwks.refresh-interval-seconds` | `apex-services-bom/apex-system-service/src/main/resources/application.yml` |
| 3 | integration-service 建库失败：`Unknown database 'apex_integration'`，动态数据源连接 URL 未带 `createDatabaseIfNotExist` | 启用 `dynamic-datasource` 后 Spring 不消费顶层 `spring.datasource.url`；dynamic master 的 url 未引用 Compose/K8s 注入的 `SPRING_DATASOURCE_URL` | dynamic master（与顶层）url/username/password 改为 `${SPRING_DATASOURCE_URL:...}` / `${SPRING_DATASOURCE_USERNAME:...}` / `${SPRING_DATASOURCE_PASSWORD:...}`，保留 DB_HOST 回退；补 `strict: false` | `apex-services-bom/apex-integration-service/src/main/resources/application.yml` |
| 4 | job-service 在 K8s 探针路径 `/actuator/health/readiness` 返回 401（安全链只 permit `/actuator/health`） | 安全链仅放行精确 `/actuator/health` | 放行 `/actuator/health` 与 `/actuator/health/**`；`JobServiceStartupTest` 增加三条探针路径 200 断言 | `apex-services-bom/apex-job-service/.../JobServiceApplication.java`、`JobServiceStartupTest.java` |
| 5 | job 容器一直 unhealthy（compose 期望 `HTTP/1.1 403`，实际 200） | 健康检查断言滞后于安全链放行 | healthcheck 期望改为 200；同步 `docs/05-operations/deployment.md` 表格措辞 | `podman-compose.yml`、`docs/05-operations/deployment.md` |
| 6 | 首次启动 aggregation 因 Nacos 尚未就绪注册失败退出（`Client not connected, current status:STARTING`） | 8 处 `depends_on.nacos.condition: service_started` 不等待 Nacos healthy，而 healthcheck `start_period: 30s` 就让并发 JVM 启动 | 8 处改为 `condition: service_healthy` | `podman-compose.yml` |
| 7 | 经网关访问 `/api/v2/overview`、`/admin-api/v1/jobs` 等慢路由返回 503（`FallbackHandler ... cause=TimeoutException`）；直接访问同服务 200 | 网关 `resilience4j.timelimiter` 仅配置了 `authService: 10s`；其余实例落回 Resilience4j 默认 **1s** 超时 | 增加 `configs.default.timeout-duration: 30s` 与全部路由实例 `base-config: default`（authService 保持 10s）；`config/nacos/apex-gateway.yaml` 同步；`GatewayApplicationTest` 增加非认证路由 30s 断言（176 用例含新增通过） | `apex-services-bom/apex-gateway/src/main/resources/application.yml`、`config/nacos/apex-gateway.yaml`、`GatewayApplicationTest.java` |
| 8 | 网关/服务重启后首个 JWKS 拉取失败时，要等满 300s 刷新周期，期间所有 RS256 令牌被拒 401；aggregation 启动后 `GET /api/v2/todo` 持续 401 | 初始 `loadRemote()` 失败只 `onErrorResume` 后进入 `Flux.interval(interval)`；且 `fetchAndStore()`/`loadRemote()` 未 `Mono.defer`，重订阅不触发新请求；aggregation 运行模块 yml 缺 `apex.jwks` 块（compose 已传 `JWKS_REMOTE_URL`） | 网关 `GatewayJwtVerifierService` 与共享 `JwksFetcher` 增加初始拉取有界短退避重试（8 次，2s 起、上限 20s）并改 `Mono.defer(() -> fetch(...))`；aggregation yml 补 `apex.jwks`、compose aggregation 补 JWKS env；新增 `JwksFetcherTest.retriesInitialFetchWithBackoff` 与 `GatewayJwtVerifierServiceTest.shouldRetryInitialRemoteFetchWithBackoff` | `apex-shared-parent/apex-common/.../JwksFetcher.java`、`apex-services-bom/apex-gateway/.../GatewayJwtVerifierService.java`、`apex-services-bom/apex-aggregation-service/.../application.yml`、`podman-compose.yml` 及两个测试 |
| 9 | 人工回填脚本在 MySQL 9 报 `Illegal mix of collations`；且全脚本需先选库 | `apex_auth` 库/列 `utf8mb4_0900_ai_ci` 与 `apex_system` `utf8mb4_unicode_ci` 跨库 JOIN 未显式 COLLATE；部分表名未带库限定；示例库名仍是旧 `apex` | JOIN 两侧显式 `COLLATE utf8mb4_unicode_ci`；全部表名加库限定（`apex_auth.auth_user` / `apex_system.sys_user`）；步骤 2 形态 A 库名改为当前 Compose 默认 `apex_system`；`mysql -u... -p < scripts/data/backfill_auth_user_account_id.sql` 全脚本实跑验证：`admin`（1001）→ `account_id=1`，输出未匹配清单与冲突核查 | `scripts/data/backfill_auth_user_account_id.sql` |
| 10 | 独立 R5 复核发现：`apex.sentinel.nacos.server-addr` yml 值为自引用占位符 `${apex.sentinel.nacos.server-addr:${NACOS_SERVER_ADDR:127.0.0.1:18848}}`，一旦 `apex.sentinel.nacos.enabled=true` 装配 `SentinelNacosDataSourceConfig` 时 Spring 解析会抛 `Circular placeholder reference` | YAML 中配置值引用自身属性形成循环（历史写法，非本轮引入）；此前 `enabled=false` 时装配被跳过未暴露 | 两处 yml 改为 `${SENTINEL_NACOS_SERVER_ADDR:${NACOS_SERVER_ADDR:127.0.0.1:18848}}` 并加注释；`SentinelNacosDataSourceConfigTest` 增加断言防回归 | `apex-services-bom/apex-system-service/src/main/resources/application.yml`、`apex-components-parent/apex-system/src/main/resources/application.yml`、`SentinelNacosDataSourceConfigTest.java` |
| 11 | 全部服务运行日志出现 `未配置 apex.license.file-path`，License 降级模式（商业功能全部拒绝，基础功能正常） | `podman-compose.yml` 公共锚点 `x-app-common-environment` 中 `APEX_LICENSE_FILE: ${APEX_LICENSE_FILE:-}` 在变量未设置时渲染为空串；环境变量（含空串）优先级高于 `application.yml` 的 `${APEX_LICENSE_FILE:classpath:license/license-basic.json}` 默认值，`LicenseLoader.load()` 对空白路径抛 `IllegalStateException` | 锚点默认值改为 `${APEX_LICENSE_FILE:-classpath:license/license-basic.json}`（显式设置外部路径仍生效）；`podman-compose config` 验证 9 处渲染均为 `classpath:license/license-basic.json`；`ConfigPreflightTest` 新增 `composeAnchorDoesNotInjectBlankLicensePath` 防回归 | `podman-compose.yml`、`ConfigPreflightTest.java` |
| 12 | workflow-service 与 integration-service 的 `@RequirePermission` 授权读取配置未接入部署编排：`podman-compose.yml` 未注入 `WORKFLOW_AUTHORIZATION_*`，也未注入 `INTEGRATION_AUTHORIZATION_*`；integration-service 运行 yml 缺 `integration.security.authorization` 块（属性类已存在，但 YAML 无绑定） | 历史只补了 office 的 Compose 注入（`.env.example` 已有 `WORKFLOW_AUTHORIZATION_*` 但 compose 未引用；`INTEGRATION_AUTHORIZATION_*` 未在 `.env.example`/compose 出现）；integration 运行模块 yml 未声明 `authorization` 默认值（类默认 fail-closed） | workflow-service compose 注入 `WORKFLOW_AUTHORIZATION_SHARED_USER_NAMESPACE`/`BASE_URL`/`TIMEOUT`；integration-service yml 补齐 `integration.security.authorization`（shared-user-namespace/base-url/timeout/reader-tokens），compose 注入 `INTEGRATION_AUTHORIZATION_*`；`.env.example` 补 integration 授权变量说明（reader-tokens 仍经 `SPRING_APPLICATION_JSON` 注入，不落模板） | `podman-compose.yml`、`apex-services-bom/apex-integration-service/src/main/resources/application.yml`、`.env.example` |
| 13 | 部署编排 `podman-compose config` 未渲染 workflow/integration 的授权变量（断言缺失） | 同 #12 | 渲染校验：有 1 处 `WORKFLOW_AUTHORIZATION_*`（3 个变量）与 1 处 `INTEGRATION_AUTHORIZATION_*`（3 个变量）；`apex-integration-service` 41/41 测试通过 | 同上 |

> 关于 #1 的边界：修复后原被错放在 `operation-log` 下的 `apex.*` 配置（license、cache、events、degrade、security、mq、captcha、gateway、redis、sentinel、circuit-breaker、ratelimit 等）开始按预期生效；这是恢复既有语义（代码 `@Value`/`@ConfigurationProperties` 长期读取 `apex.*`），不是新增行为。`operation-log` 自身 5 个键保持原值。

## 4. 验证证据

### 4.1 拓扑与健康

- 17 个 long-running 容器：16 个带 healthcheck 的容器全部 `healthy`（gateway/auth/system/workflow/office/file/integration/aggregation/job/admin-web/nacos/mysql/redis/meilisearch/loki），`alloy` 无 healthcheck 但 `Up`；`security-key-check` `Exited (0)`。
- Nacos 服务清单：`count=8`（apex-gateway/auth/workflow/office/file/integration/system/aggregation-service）。
- MySQL 各库 Flyway 成功迁移：`apex_auth 23/最高 V66`、`apex_system 92/92`、`apex_workflow 6/6`、`apex_office 12/12`、`apex_file 7/7`、`apex_integration 4/4`、`apex_gateway 1/1`；表数分别 22/71/8/21/7/12/2。

### 4.2 网关 `lb://` 端到端 HTTP（真实 admin 登录）

| 请求 | 结果 |
| --- | --- |
| `POST /auth/v1/login`（经网关 → auth，admin/admin123） | 200，返回 accessToken/refreshToken；响应 `accountId=1`（回填后） |
| `GET /api/v1/user/info` | 200（`id=1` 系统管理员） |
| `GET /api/v1/auth/roles/my`、`GET /api/v1/auth/permissions/my` | 200（ADMIN 角色、权限明细 100 项） |
| `GET /admin-api/v1/menus` | 200（动态菜单树） |
| `GET /admin-api/v1/workflows/instances?pageNum=1&pageSize=5`、`GET /api/v1/workflows/tasks/pending` | 200（`PageResponse list/total`） |
| `GET /api/v2/todo`（经网关 → aggregation → 内部调用 workflow/office） | 200，`degraded=false`，workflow/office 两源 `UP` |
| `GET /api/v2/overview` | 200 |
| `GET /api/v1/notifications/inbox`、`/unread-count` | 200 |
| `GET /admin-api/v1/jobs`（经网关 → job → system） | 200（任务列表） |
| `GET /internal/v1/overview` | 403（网关强制拒绝内部端点） |
| `GET /admin-api/v1/office/bindings/page?...`、`GET /integration/v1/connectors?...` | 默认未配置 reader 凭据时 403（fail-closed）；真实配置 HTTPS auth 桩 + 每租户 reader token 后 200，见 §4.6 |

### 4.3 构建与测试（受影响模块）

- `mvnd -o -T4 -B -pl :apex-common,:apex-gateway,:apex-aggregation-service,:apex-system-service,:apex-integration-service,:apex-job-service -am test`：BUILD SUCCESS（5:09）；各模块用例 0 失败：apex-common 594、apex-gateway 177（含新增 2 用例）、apex-system 1829、apex-system-service 4、apex-integration-service 41、apex-aggregation-service 28、apex-job-service 8、infrastructure 相关 84/140/85/126、starter 11/28/19、api-contract 20、domain 9。
- `spotless:check pmd:check`（apex-common/gateway/job/aggregation）BUILD SUCCESS；`SentinelNacosDataSourceConfigTest` 4/4（含新增自引用占位符回归用例，§3 #10）。
- `mvnd -o -B -pl :apex-tools-deployment test -Dtest='ConfigPreflightTest'`：7/7 通过（含 §3 #11 License 默认值回归用例）；`spotless:check` 通过；`podman-compose -f podman-compose.yml config` 渲染 9 处 `APEX_LICENSE_FILE: classpath:license/license-basic.json`。
- 相关服务镜像以 `target/*.jar` 重新构建并重建容器后复测：gateway 重启后无 `cause=TimeoutException` 降级（20:46 之后计数 0），`/api/v2/todo` 200。

### 4.4 环境观察（非缺陷）

- 本地 OrbStack VM 6 vCPU/8GB 同时跑 17 个全栈容器，宿主 load average 10–16；system-service 的 Sentinel 系统规则（`apex.sentinel.system-rules.cpu-usage-threshold: 0.8`，见 `application-enterprise.yml`）在 CPU 超过 0.8 时对 system 入口抛 `SystemBlockException` 返回 503（`code=2002`）。这是按配置生效的过载保护，低负载时同接口 200；不计入缺陷。若本地验证需关闭，可显式 `APEX_SENTINEL_SYSTEM_RULES_ENABLED=false`（未改默认）。

### 4.5 全栈重跑复核 License 修复（2026-12-17）

用重打包后的 9 个服务镜像（含 §3 #11 License 默认值修复）再次启动 `podman-compose` 全栈（项目名 `apex-lic-verify`）：

- `podman inspect` 确认全部服务容器 `APEX_LICENSE_FILE=classpath:license/license-basic.json`（不再是空串）。
- system-service 日志实证：`License验证成功: Apex Scaffold 基础版 (BASIC), 剩余252天`、`LicenseFeatureGate / LicenseAutoConfiguration: License 验证通过`、`LicenseValidator: 运行期刷新成功`（2026-12-17 17:31:58，不再出现 `未配置 apex.license.file-path` 降级告警）。
- 全栈部分容器（office/aggregation/auth）在宿主 load average 约 11 的 8GB Podman VM 下因 `logs/` 宿主 bind mount 目录权限（宿主 `eric:admin 755` 与容器 `appuser`）及 Nacos 启动抖动退出重启；属本地环境权限/资源问题，非代码缺陷，已停止该次验证栈并清理全部容器/卷/网络/镜像与临时文件（残留 0）。本次未重复做端到端 HTTP 探测（上一轮 §4.2 已取得端到端 200 证据）。

### 4.6 授权 reader token 成功路径真实验证（2026-12-17 续）

按 §6 未验证边界补测：在本地启动自签 HTTPS 授权快照存根（`/auth/v1/authorization/users/{id}` 返回 `{"code":0,"data":{"tenantId":"default","userId":1,"permissions":[...]}}`），以独立容器运行 office/workflow/integration 三个服务（均以 `*_AUTHORIZATION_SHARED_USER_NAMESPACE=true` + `*_AUTHORIZATION_BASE_URL=https://host.containers.internal:18443` + `SPRING_APPLICATION_JSON` 注入 `reader-tokens.default` + JVM truststore 信任自签 CA；服务自签密钥用 HMAC 过渡验签：`OFFICE_JWT_SECRET`/`WORKFLOW_JWT_HMAC_ENABLED=true`+`WORKFLOW_JWT_SECRET`/`INTEGRATION_JWT_SECRET`），使用同一 ACCESS 测试令牌（`tokenType=ACCESS,userId=1,tenantId=default`）调用受 `@RequirePermission` 保护的接口：

| 域 | 接口 | 配置 reader token（成功路径） | 缺少 reader token（对照，fail-closed） |
| --- | --- | --- | --- |
| office | `GET /admin-api/v1/office/bindings/page?platform=feishu`（`@RequirePermission("office:binding:list")`） | **200** `{"code":0,"msg":"成功","data":{"list":[],"total":0,...}}`；审计日志 `OFFICE_AUDIT ... listBindingsPage result=HTTP_RESPONSE_READY` | 默认未配置（全栈 compose 未配置 reader token 时）403 |
| workflow | `GET /api/v2/workflow-definitions?page=1&size=5`（`@RequirePermission("workflow:definition:read")`） | **200** `{"code":0,"msg":"成功","data":{"list":[],"total":0,...}}` | — |
| integration | `GET /integration/v1/connectors?pageNum=1&pageSize=5`（`@RequirePermission("integration:connector:read")`） | **200** `{"code":0,"msg":"成功","data":{"list":[],"total":0,...}}` | **403 Access Denied**（同镜像去掉 reader token 后复测） |

结论：三域授权快照的**真实 HTTPS 路径**验证通过（真实 TLS 客户端信任自签 CA、真实 HTTPS 请求、快照身份与租户校验、权限码匹配放行）；对照组证明不是「缺省放行」。验证容器/网络/证书/临时文件全部清理（0 残留）。

## 5. 清理与回滚

- 验证容器/卷/网络/派生镜像/临时文件均已清理：`podman ps -a | grep apex-fullstack-verify`、`podman volume ls`、`podman network ls | grep apex-fullstack-verify`、服务 `:latest` 镜像均为 0；`logs/verify-images/` 已删除。
- 回滚：逐文件 `git revert`；配置修复为纯 YAML/行内改动，不涉及数据库迁移与 HTTP 契约。

## 6. 未验证边界

- 未重新执行 K8s 全栈编排：`k8s/deployment.yaml` 只含 11 个业务服务 Deployment/Service/Ingress/HPA/PDB/NetworkPolicy，MySQL/Redis/Nacos 按 `k8s/README.md` 为外部前置组件；本轮未新起 K8s 集群中间件栈（K8s 单服务/多服务/接口开关验证见 BE-112 记录）。
- office/workflow/integration 授权 reader token 成功路径已于 2026-12-17 用自签 HTTPS 授权存根完成真实验证（§4.6）；生产环境仍须部署方提供受信 HTTPS auth 与真实 reader token。
- 本轮全部改动仍在工作区未提交（未获提交指令）。

## 7. 独立 R5 复核

- 独立 R5（未参与执行的独立上下文，只读工作区）在复核中提出 1 项发现：两处 system `application.yml` 的 `apex.sentinel.nacos.server-addr` 为自引用占位符 `${apex.sentinel.nacos.server-addr:${NACOS_SERVER_ADDR:127.0.0.1:18848}}`；执行体复现确认：Spring `PropertyPlaceholderHelper` 解析该值会抛 `Circular placeholder reference`（`apex.sentinel.nacos.enabled=true` 装配 `SentinelNacosDataSourceConfig` 时触发）。
- 整改：两处 yml 改为 `${SENTINEL_NACOS_SERVER_ADDR:${NACOS_SERVER_ADDR:127.0.0.1:18848}}` 并加注释；`SentinelNacosDataSourceConfigTest` 增加回归用例（断言 yml 不含自引用、占位符可解析为 `127.0.0.1:18848`），4/4 通过（`apex-system` 1829→1830 用例）。
- 另一条 R5 线索（License 空串覆盖）由执行体复现并修复：`podman-compose config` 原渲染 9 处 `APEX_LICENSE_FILE: ''`，运行日志出现 `未配置 apex.license.file-path`；整改见 §3 #11（锚点默认值回退 `classpath:license/license-basic.json` + `ConfigPreflightTest` 回归用例 7/7）。
- 执行体自检（非 R5 结论）：YAML 缩进迁移逐键比对无丢键（`operation-log` 下 95 键等值移入 `apex.*`）；`resilience4j.timelimiter` `configs.default` + `base-config` 被 `GatewayApplicationTest` 断言（177 用例通过）；`Mono.defer` 使 `retryWhen` 重订阅触发新拉取且不改变之后的 `Flux.interval` 周期刷新；`spotless:check pmd:check` 与文档治理 `--strict` 通过。
- R5 复验结论与后续追认见任务卡 BE-113（`待复核`，待主控流转）。
