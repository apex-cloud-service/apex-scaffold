# 02 · apex 后端现状（2026-12-30）

> 采集：2026-12-30（git 跟踪口径，末次提交 `930530df`（12-30，BE-124 中台化重构与 R0 集成），含标签 `v1.3.1`），来源为源码实测 + 方案 §1 评审结论 + 各批测试报告。数字会漂移，**结论比数字寿命长**。

## 1. 形态

- **API 网关 + 六业务服务 + 只读查询聚合 + 任务代理 + 可选脱敏 + 可选知识库**，另有组合部署档 `apex-boot-all`：**13 个启动入口（12 个部署单元 + 组合档）**；Maven 根直接聚合 7 组、递归 44 个模块、含根 45 个 reactor 项目（2026-11-14 两级布局：37 个叶子已物理移入分组父目录）。
- 业务代码以**库**形式复用（`apex-system` / `apex-auth` / `apex-workflow` / `apex-file` / `apex-office` / `apex-integration` / `apex-knowledge`），运行模块只做启动与装配；C7 起业务库自带 `AutoConfiguration.imports` 组件入口。
- 规模：主源码 **2415** 个 Java 文件（BE-118 净增 17、BE-121 新增 83，含 BE-116 拆分新增协作类 21 个；BE-124 未改主源码文件数），测试类 **822** 个（`src/test/**/*Test.java`；`src/test` 下全部 Java 为 **856** 个，含测试支撑类），迁移 **318** 个（MySQL 159 + PG 159；office 最高 V12、system **V103**、workflow V7、auth V66、knowledge V2、**integration V4**、**gateway V1**）。
- 2026-12-23 全量评审整改（BE-117，`c20ad3c8`）：生产 `.block()` 建立白名单（`scripts/governance/block-allowlist.txt`，32 处例外）与审计第 1c 项阻断；默认凭据去硬编码；OpenAPI 归档刷新为 `1.3.1-2d7144ac`；`v1.3.1` 标签已创建。
- 2026-12-24 千行大类拆分（BE-116，`da2d2a5a`..`55392c6f`）：8 个千行类拆至 606–990 行（OpenAPI 配置/文档定制、GeneratorWizardService、AuthService、SamlProtocolAdapter、MonitorMetricsCollector、RemoteApiClient、TokenV42Recover），公开签名与 OpenAPI 语义不变；审计脚本补齐 1d `Schedulers.boundedElastic()` 检查并收窄第 6 项 POJO 抽样噪声；`docs/` Markdown 已增至 939 篇（12-30 实测，见 01 §5）。
- 2026-12-30 双仓中台化零风险重构（BE-124）：`4c4948de` 提取 `AuthService` 登出主体匹配条件为等价私有方法解除 PMD 阻断；`33b2ecb9` 新增网关三配置源路由快照、共享内部 DTO 序列化快照、25 条内部路径快照、Handler fail-closed 回归、低代码发布快照兼容黄金用例与 `LowcodeBoundaryArchTest` 四层边界守卫；`6f82914e`/`930530df` 落盘方案、契约矩阵、计划、记录与 R5 两轮复核（首轮 `REQUEST_CHANGES` 4 项整改，复验 `APPROVE_WITH_NITS` 必须修 0），全仓 `clean verify` **BUILD SUCCESS**（45/45 模块，23:41，Failures/Errors 0）；测试类 816→**822**（`src/test` Java 850→**856**）、`docs/` Markdown 934→**939**，主源码 2415、模块/端口/迁移/启动入口未变。
- 2026-12-24～12-26 架构与低代码整改：BE-118（`7c025d02`）完成 DDD 读模型收口（workflow 新增 `domain/query` 与 `infrastructure/query`，system 新增统一业务日志查询端口/适配器，服务层不再直连 Mapper）、跨域概览由 system 迁入 `apex-aggregation-service`（`OverviewPermissionChecker` 经 `/internal/v1/permissions/check` 校验 `system:monitor:view`，fail-closed）、PostgreSQL 运行时配置化（`APEX_DATABASE_TYPE` 贯通方言/Druid/Flyway `{vendor}`）与 refresh token 迁 `HttpOnly` Cookie；BE-121（`abb3af79`）低代码平台四层扩展并新增 system **V95–V103** 双方言迁移（逻辑删除、发布快照/回滚、页面菜单绑定、数据源服务端代理、物料与权限、数据模型元数据、关系目标元数据），`LowCodeRouter` 扩至 53 个路由注册，`apex-generator` 增加 `--from-lowcode`；BE-122（`c2866433`）落地双仓 AI 项目目录规范 v2。
- 2026-12-29 全功能真实联调（BE-123）：`f9d121ce` 修复联调暴露的租户上下文、Long ID 序列化与认证配置缺陷（文件域租户上下文改响应式获取、Long ID 响应转字符串、补齐开放应用与连接器租户上下文及内部租户头、统一搜索租户编码与 JWT/安全/会话配置 DTO 租户类型、认证中心令牌登出改为验签后撤销并放行内部权限路径）；`85b67c49` 登记 2026-12-29 前后端真实联调记录与归档计划（+4 篇 Markdown）。
- `apex-system` 仍是**四层合一巨库**（interfaces/application/domain/infrastructure 同包，993 个主源码文件，12-26 实测），是当前最大结构债（C4/D07 已裁决维持现状）。

## 2. 分层约束（ArchUnit 有门禁）

```text
interfaces → application → domain ← infrastructure
                 ↑                       │
                 └──── 端口/适配器 ───────┘
```

- domain **不得**依赖 interfaces / 具体 infrastructure / MyBatis-Plus。
- common、共享 domain/infra、api-contract **不得**反向依赖任何具体业务库。
- 网关不承载业务四层，不引 Servlet 栈。
- **组件化已落地（C7/C9）**：业务库提供组件入口自动装配，`apex-boot-all` 仅依赖组件库、**不做全根扫描**，用单进程装配验证「任意组合」；企业部署仍为五服务拆分。`apex-example` 保留全根扫描作为样例，不再代表组件边界。

## 3. 认证与授权：真实完成度

| 能力 | 状态 | 关键事实 |
| --- | --- | --- |
| 密码登录、授权码（强制 PKCE）、客户端模式、refresh 轮换、introspect/revoke | **真实实现** | 认证中心为主 AS |
| 令牌算法 | **已收口（A1）** | `MultiKeyJwtVerifier` 按 `kid` 选 RSA 公钥，保留 HMAC 双轨过渡 |
| JWKS 分发 | **已闭环（A2）** | `/.well-known/jwks.json` 为唯一公钥分发点；`JwksFetcher` + `JwksAutoConfiguration`（common），网关 `GatewayJwtVerifierService` 自动拉取并缓存 |
| 撤销传播 | **已实现（A3）** | 领域事件发布落地 + 增量撤销端点 + 网关拉取式撤销缓存 |
| 会话与 MFA | **已接线（A4）** | `SessionService.createSession` 有调用方；MFA 接入登录流程 |
| OAuth2 收口 | **已实现（A5）** | consent 流程统一，管理端配置与浏览器回调分离 |
| 统一授权 | **已实现（A7），运行期需显式开启** | `UnifiedAuthorizationService` 能力就绪，组件库缺省 true，但 `apex-system-service` 的 `application.yml` 以 `${APEX_AUTH_CENTER_PERMISSION_ENABLED:false}` 覆盖 → **实际缺省关闭**，切流要置环境变量 |

> 证据：`docs/06-testing/jwt-unification/20261031-a1-a2/report.md`、`20261031-a3-a7/report.md`（此前提「报告路径不存在」的问题已于 10-31 补交）。

## 4. 多租户：骨架真实，B 批已补齐运营层

- 已有：ThreadLocal + Reactor Context 传递、fail-closed `TenantLineHandler`（缺上下文直接抛 `IllegalStateException`，**不回退默认租户**）、ArchUnit 禁绕过、平台租户生命周期 API、配额字段。
- B 批后补齐：租户编码统一 `default`（V76）、主库 RBAC 租户化（V77）、套餐与功能裁剪（V78）、开通引导、配额真实执行、租户级配置（V79）、租户管理员自助、租户化缓存键（`TenantCacheKeys`）。
- **仍存在的边界**：
  - `apex.tenant.enabled` 缺省已为 **true**（`MybatisPlusConfig` `@Value("${apex.tenant.enabled:true}")`，BE-115 收口）；basic 档、`apex-example` 与 `apex-auth-service` 全 profile 显式 `false`（认证仓储显式租户条件），office 不注册共享拦截器、由仓储显式 `tenant_id/tenant_code` 条件隔离；
  - `IGNORE_TABLES` 保留 `sys_menu` / `sys_permission` / `sys_dict*` / `sys_config` / `sys_tenant*` / `flyway_schema_history` / `scheduler_job*` / outbox（**`sys_role`、角色授权已在 B2 移出豁免**）；
  - 配额守卫与 `apex.tenant.enabled` 解耦（B5 起显式拼租户条件）。

## 5. 网关能力（已落地）

限流（Redis 令牌桶）、路由级熔断 + 统一 fallback、灰度标签负载均衡、结构化访问日志（可选 `apex_gateway` 库）、JWT 验签（含 JWKS 拉取）、`/internal/**` 对外 403。访问日志表自 2026-12-08（BE-088）起由**网关自有 Flyway 迁移链**管理（`apex-services-bom/apex-gateway/src/main/resources/db/migration` 的 `V1__create_gateway_access_log`，配置用 `spring.flyway.url` 直连、不依赖 DataSource；此前由 system `V60` 建在 `apex_system` 库，与默认 `apex_gateway` 不一致）。

## 6. 消息 / 事件 / 存储

- 事务性 Outbox + RocketMQ 事务处理器；站内信读侧闭环 + SSE 广播；office 另有 HTTP 游标收件箱 + WebSocket 在线提示（**单实例内存状态**，多实例需收件箱补偿，不做跨实例实时广播）。
- **消息门面已统一（D1）**：`NotifyApplicationService` + `NotifyChannelPort` 收敛为单一发放入口，通道实现 `ImNotifyChannel` / `InboxNotifyChannel` 由 `NotifyChannelConfiguration` 装配；模板渲染走 `NotifyTemplateRenderer`。
- 对象存储：五后端（Local/MinIO/火山 TOS/阿里云 OSS/七牛），默认 Local，无故障降级；C3 起 SPI 可扩展。

## 7. 可观测与部署

- 链路：SkyWalking（替换 Zipkin/Brave）；日志：ELK；指标：Micrometer + Prometheus + Grafana provisioning。
- 部署：Compose / K8s / 裸机三方式，详见 `docs/05-operations/deployment.md`；`apex-tools-deployment` 提供离线密钥校验、TOTP 迁移包、V42 结构恢复、文档链接检查。
- 服务增强默认关闭：XXL 执行器、Seata（`apex.seata.mode` = AT 缺省 / TCC / SAGA / XA；AT/SAGA/XA 要求同步单 JDBC 源，拒绝动态数据源与 Publisher 回调）。

## 8. 验证状态（必须区分口径）

| 口径 | 现状 |
| --- | --- |
| 全量构建 | 方案 §42.33 记录 2026-10-31 `mvnd -T4 -B clean verify` 全模块 BUILD SUCCESS；11-01 各批报告另行记录 |
| 各批测试报告 | A/B/C/D 均有独立报告目录（`docs/06-testing/jwt-unification`），A1+A2 报告已于 10-31 补交 |
| P0 迁移验证 | **未准出**：`verified_union` 滚动覆盖未达 586/586，Java 21 正式切换结论未收口 |
| E1（`apex-integration`） | **已提交**（11-02 `b055c55f`），含 connector/device 双子域、`apex-integration-service`（8094）与 V1–V3 迁移 |
| 真实中间件端到端 | 已补 EMQX/HTTP/MQTT 真实验证（`20261102-live-verification`、`20261102-acl-and-fullstack`）；Seata 四模式在缺 TC/双库时仍跳过，**不能记为通过** |

## 9. 结构性缺口清单（用于排期，不用于宣传）

1. `apex-system` 四层合一 → C4/D07 迁移 interfaces 层至 `apex-system-service`（21 Router + 44 Handler 量级），M3 收官项。
   - 2026-12-24 复核：BE-116 已拆分 8 个千行大类，全部生产 Java 主文件均低于 1000 行；四层合一与 interfaces 归属仍是最大结构债。
2. 组件化缺口已补：starter JAR 级裁剪（C1）、api-contract 死代码清理（C2）、SPI 扩展点（C3）、业务库组件入口自动装配（C7）、事件通道自适应（C8）、`apex-boot-all` 组合拓扑（C9）。
3. 开放平台：`OpenAppAdminRouter` / `InternalOpenAppRouter` / `OpenUserRouter`（`apex-system`，11-07 起 auth 侧 `OpenAppRouter`/`OpenAppHandler` 已移除）+ `/open-api` 网关路由已接（11-02），能力目录与用量见 `CapabilityCatalog`。
4. 共享数据服务层（D5）已提交（11-02 `0d8cda0a`）。
5. 集成域与 IoT（E1–E4）已完成并提交：connector（连接器/凭据/webhook）与 device（注册/影子/遥测/命令/规则）双子域，MQTT 客户端 optional，生产依赖外部 EMQX。
