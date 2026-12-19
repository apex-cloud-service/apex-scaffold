# 验收方案

> **版本**: v1.1
> **核对日期**: 2026-12-19
> **基线提交**: `fbcb3635`（`dev`；本轮整改工作区增量验证，提交后由 R0 回填哈希；2026-10-30 建立时为 `b8e5733`）
> **维护者**: Apex Team

本文档定义交付验收的验收项、判定标准、证据要求与准出条件。**离线可验证项**与**在线运行项**分开判定，缺少环境取证的项不得记为通过。

---

## 1. 验收角色与职责

| 角色 | 职责 |
| --- | --- |
| 交付方（技术） | 准备产物、执行离线验证、配合在线验证、提供证据 |
| 交付方（产品） | 确认功能范围与 [需求追踪矩阵](./requirements-traceability.md) 一致 |
| 接收方（客户/运维） | 按清单执行部署与功能验收，签署确认 |
| 质量把关 | 核对证据完整性，确认准出条件 |

---

## 2. 验收维度

| 维度 | 判定依据 | 可离线验证 |
| --- | --- | --- |
| 交付物完整性 | [交付物清单](./deliverables.md) §5 | 是 |
| 构建与测试 | [质量与验证计划](./quality-plan.md) §3 | 是 |
| 功能范围 | [需求追踪矩阵](./requirements-traceability.md) | 是（代码/测试层面） |
| 接口契约 | 路由清单与 OpenAPI 声明一致 | 是 |
| 数据库迁移 | 双库版本一致、空库可执行 | 否（需数据库） |
| 部署与启动 | 服务可启动、健康检查通过 | 否（需环境） |
| 安全配置 | 无默认密钥、无越权访问 | 部分 |
| 运维能力 | 监控、告警、日志、备份可用 | 否（需环境） |
| 授权能力 | License 有效放行、无效降级 | 部分 |

---

## 3. 离线验收项

### 3.1 构建与门禁

| # | 验收项 | 判定标准 | 证据 |
| --- | --- | --- | --- |
| A-01 | 全反应堆构建 | `mvnd -T4 -B clean verify` 退出码 0，全部模块 `BUILD SUCCESS` | 构建日志 |
| A-02 | 单元测试 | `Failures: 0 / Errors: 0` | Surefire 报告 |
| A-03 | 集成测试 | Failsafe `Failures: 0 / Errors: 0`，跳过项已披露 | Failsafe 报告 |
| A-04 | 代码格式 | `spotless:check` 通过 | 构建日志 |
| A-05 | 静态规则 | PMD/p3c 无阻断违规 | 构建日志 |
| A-06 | 覆盖率 | JaCoCo 行 ≥ 60%、分支 ≥ 50%（按模块实际配置） | JaCoCo 报告 |
| A-07 | 架构约束 | 各 ArchUnit 测试通过 | 测试报告 |
| A-08 | 多租户默认隔离 | `apex.tenant.enabled` 缺省 `true`；basic/example 与 `apex-auth-service` 显式 `false`；`TenantLineE2eTest`、`ReactorMdcTenantIsolationTest` 通过 | 测试报告 + 配置核对 |
| A-09 | DDD 与注入红线 | `BusinessDddLayeringArchTest`（七业务库，含 integration 子域三层命中）与 `NoAutowiredArchTest` 通过；已登记例外仅连接器 Domain 直用 `WebClient` | 测试报告 |
| A-10 | 低代码元数据白名单 | `SchemaJsonValidatorTest` 覆盖 `dataSource` 同源路径/Method/拒绝外部 URL 与路径穿越；`FormSchemaServiceTest`、`PageSchemaServiceTest` 通过 | 测试报告 |

### 3.2 交付物

| # | 验收项 | 判定标准 | 证据 |
| --- | --- | --- | --- |
| B-01 | 八个服务 JAR | 网关、六个业务服务与只读查询聚合服务的 `target/` 下各恰好一个发布 `*.jar` | 目录清单 |
| B-02 | 档位标识 | `build.profile.id` 与构建命令一致 | `apex-build.properties` |
| B-03 | 无敏感文件 | 包内无私钥、`.env`、真实凭据 | `unzip -l` 输出 |
| B-04 | 无卖方工具 | 包内无 `apex-license-tools`、`scripts/license/` | `unzip -l` 输出 |
| B-05 | 文档齐全 | 按 [交付物清单](./deliverables.md) §4 白名单核对 | 包内文档清单 |
| B-06 | 校验和 | 提供 SHA-256 | 校验文件 |
| B-07 | 构建残渣 | 无 `consumer-*.pom`、`resume.properties`、`failsafe-summary.xml` | 目录扫描 |
| B-08 | 交付包完整性 | `scripts/release/verify-distribution.sh` 对三档包全部通过 | 脚本输出 |

### 3.3 契约与文档

| # | 验收项 | 判定标准 | 证据 |
| --- | --- | --- | --- |
| C-01 | 路由与文档一致 | `RouterOpenApiCoverageTest` 通过 | 测试报告 |
| C-02 | 接口清单 | [API_ROUTES.md](../../03-api/API_ROUTES.md) 覆盖主要路由 | 人工抽查 |
| C-03 | 文档链接 | `scripts/ci/check-doc-links.sh` 零断链 | 脚本输出 |
| C-04 | 配置项一致 | `check-doc-consistency.sh` 通过 | 脚本输出 |
| C-05 | 迁移双库一致 | 每域 MySQL/PostgreSQL 版本集合相同 | `FlywayMigrationVersionTest` |
| C-06 | 治理门禁 | `verify-docs.sh` / `check-doc-layout.sh` / `check-doc-refs.sh` 三个 `--strict` 均 0 项 | 脚本输出 |

---

## 4. 在线验收项

以下项目需要 MySQL、Redis、Nacos 或容器/K8s 环境，**必须在目标环境执行并归档输出**。

### 4.1 启动与健康

| # | 验收项 | 判定标准 | 命令 |
| --- | --- | --- | --- |
| D-01 | 数据库初始化 | 各业务域数据库迁移执行成功，`flyway_schema_history` 无失败记录 | 启动日志 |
| D-02 | 服务启动 | 每个服务日志出现 `Started ...Application` | 启动日志 |
| D-03 | 健康检查 | 业务端口健康检查返回 UP | `curl http://<host>:<port>/actuator/health` |
| D-04 | 网关路由 | 各域请求经网关正确转发 | 接口调用 |
| D-05 | 服务发现 | 开启 Nacos 时实例正确注册 | Nacos 控制台 |

### 4.2 认证与权限

| # | 验收项 | 判定标准 |
| --- | --- | --- |
| E-01 | 密码登录 | `POST /auth/v1/login` 返回令牌 |
| E-02 | 令牌刷新 | Refresh Token 可换取新 Access Token |
| E-03 | 登出 | `POST /api/v1/auth/logout` 默认仅当前会话失效；`?scope=all` 时该用户全部会话失效 |
| E-04 | 未认证拦截 | 受保护接口返回 401 |
| E-05 | 权限拦截 | 无权限用户返回统一错误码与 traceId |
| E-06 | 数据权限 | 不同数据范围用户看到的数据集合不同 |
| E-07 | 租户隔离 | 跨租户访问被拒绝 |
| E-08 | 低代码发布页权限 | 低代码 `/admin-api/v1/lowcode` 端点按 `@RequirePermission` 拦截；运行期页面仅按同源 `dataSource` 请求业务接口，无权限跳转 403 |

### 4.3 业务功能

| # | 验收项 | 判定标准 |
| --- | --- | --- |
| F-01 | 用户管理 | 增删改查、角色分配、会话吊销可用 |
| F-02 | 角色菜单 | 角色授权、菜单树、按钮权限生效 |
| F-03 | 字典配置 | 字典类型/数据、参数配置 CRUD 可用 |
| F-04 | 定时任务 | 创建、启停、手动触发、日志查询可用 |
| F-05 | 工作流 | 定义创建、校验、发起、审批、结束 |
| F-06 | 文件 | 上传、下载、预览、限时分享兑换 |
| F-07 | 站内信 | 收件箱、未读数、已读、渠道投递 |
| F-08 | 代码生成 | 预检、预览、提交任务、产物生成 |
| F-09 | 审计 | 操作日志与登录日志可查询 |

### 4.4 运维与安全

| # | 验收项 | 判定标准 |
| --- | --- | --- |
| G-01 | 监控指标 | Prometheus 可抓取 `/actuator/prometheus` |
| G-02 | 告警规则 | 13 条基础告警规则与 8 条能力 SLO 告警规则加载成功 |
| G-03 | Grafana | 大盘可展示核心指标 |
| G-04 | 日志 | traceId 贯通，无敏感信息明文 |
| G-05 | 备份恢复 | 备份脚本执行成功，恢复演练通过 |
| G-06 | 升级回滚 | 按 [部署指南](../../05-operations/deployment.md) §12 演练通过 |
| G-07 | 默认密钥 | 生产无默认 `JWT_SECRET`、数据库密码、加密密钥 |
| G-08 | 授权 | 有效 License 放行商业功能；无 License 时商业功能被拒绝 |

### 4.5 可选能力

以下能力默认关闭，仅在客户启用时验收：

| 能力 | 验收前提 | 判定标准 |
| --- | --- | --- |
| RocketMQ | 部署 NameServer/Broker | 消息生产消费正常，Outbox 无积压 |
| XXL-JOB | 部署调度中心 | 执行器注册，任务可调度 |
| Seata | 部署 TC，准备双库 | 所选模式端到端事务提交/回滚正确 |
| 对象存储 | 配置云桶凭据 | 上传下载正常 |
| Keycloak OIDC | 部署 Keycloak | 登录跳转与用户同步正常 |
| 多端登录 | 小程序/公众号凭据 | 各端登录与会话独立 |
| 知识库 | 部署 Meilisearch，创建 `apex_knowledge` 库，单独构建部署 `apex-knowledge-service` | 文档摄取、混合检索、问答按各自开关逐项验收；索引 / 向量化 / 问答三项能力独立降级 |
| 设备接入 | 部署 EMQX（MQTT Broker） | 设备注册、遥测上报与命令下发正常 |

> Seata 的 AT/SAGA/XA 模式在缺少 TC 或双库时测试会跳过，**跳过不计为通过**。

---

## 5. 判定规则

### 5.1 单项判定

| 判定 | 条件 |
| --- | --- |
| 通过 | 达到判定标准，且有可复核证据 |
| 有条件通过 | 功能可用但存在记录在案的已知限制，客户书面接受 |
| 不通过 | 未达标准，或无法提供证据 |
| 不适用 | 该能力未纳入本版本交付范围 |

### 5.2 准出条件

交付版本放行需同时满足：

1. 离线验收项 A、B、C 全部“通过”。
2. 在线验收项 D、E、F、G 在目标环境执行，“不通过”项为零。
3. [风险登记册](./risk-register.md) 中高等级风险全部关闭或有书面接受记录。
4. [交付物清单](./deliverables.md) §5 完整性校验全部通过。
5. 交付记录包含版本、提交、构建环境、测试统计与校验和。

### 5.3 不得作为通过依据的情形

- 仅编译通过，未运行测试。
- `-DskipTests` 打包。
- 缺少环境导致测试跳过，却记为通过。
- 只有文档描述，没有可执行入口或测试证据。
- 在未提交的工作区上验证，交付基线却是另一提交。

---

## 6. 验收记录模板

每个版本复制一份记录，归档到 `docs/08-project-management/reports/`，并在 [变更记录索引](../../records/README.md) 登记指针：

```
版本：
Git 提交：
构建环境：JDK / mvnd
构建时间：
档位：
测试统计：Surefire / Failsafe / 跳过
离线验收：A-01..A-07、B-01..B-08、C-01..C-06 逐项结果
在线验收：D/E/F/G 逐项结果与环境说明
未验证项及原因：
已知问题：
校验和：
验收人 / 日期：
```

---

## 7. 与既有清单的关系

| 清单 | 关系 |
| --- | --- |
| [微服务验收清单](../checklists/microservice-acceptance-checklist.md) | 迁移专项验收记录，本文档引用其在线项 |
| [多端联调清单](../../05-operations/multi-client-acceptance-checklist.md) | 多端能力专项，作为 F 类补充 |
| [Phase 2-3 交付清单](../checklists/phase-2-3-delivery-checklist.md) | 历史阶段记录，不作为当前版本判据 |
| [销售交付清单](../../07-commercial/sales/DELIVERY_CHECKLIST.md) | 商业交付自检，范围与版本要求以本目录为准 |

---

**维护者**: Apex Team
**下次核对**: 每个版本验收前
