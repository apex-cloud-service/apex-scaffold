# BE-078 · 日期时间迁移执行记录

执行基线 `4eeda335263d9414c12a95a03d73fa5e5e6ed73e`，工作区 `zcode/BE-078-datetime`；关联 FE-035。独立 R3 规格审核通过。原工作区的 BE-073 等未提交改动不纳入本轮。

## 实际数据库证据

- Flyway 11.20.3 用真实 MySQL 8.0.46 和 PostgreSQL 15 分别初始化七个业务域并 `validate`。MySQL 基线：auth V65 23 列、system V91 19 列，integration、workflow、file、office、knowledge 为零；不计 Flyway 历史表。PostgreSQL 各域以原生 `timestamp` 类型运作。
- auth V66 配对迁移：两个数据库全新初始化和 V65→V66 均通过。MySQL 23 列 / 10 表转换后无剩余业务 `TIMESTAMP`；旧的午夜附近值及 NULL 在 `+08:00` 与 UTC 会话读取一致，自动更新仍生效，验证了 2040 年写入。PostgreSQL 原 59 个时间列不改类型和精度。
- **尚未清零：**system V91 的 `oauth2_authorization`、`oauth2_registered_client`、`oauth2_scope_permission`、`oauth2_authorization_consent`、`oauth2_audit_log` 仍保留 19 列。BE-073 在途方案占用 V92 且涉及表清理，不能抢占版本、改旧迁移或以删表替代换型。发布前由两项主控明确兼容分支：保留旧 OAuth 功能则追加配对正向改型；只在确认无旧消费者且数据留存验收通过后再执行另项清理。

## system V92 收敛（业主 2026-12-01 选定退役轨）

- 把 BE-073 已验证的成对 V92（MySQL/PostgreSQL）并入本任务写入范围；不改任何已应用历史迁移、不 `repair`、不占新版本号。`OAuth2RouterConfig` 两处 `@ConditionalOnProperty` 的 `matchIfMissing` 已由主仓翻转为 `false`（协议端点与客户端管理路由均默认不注册），隔离工作区同步。
- 新增 `SystemV92ConvergenceIntegrationTest`：真实 MySQL 9 / PostgreSQL 15，分别覆盖「V91 → V92 升级」与「空库直达 V92」，断言 30 张孤儿表与 `v_token_health` 视图不存在（V92 实际删除 31 表 + 1 视图，差异项见测试清单注释）、MySQL 该批 `TIMESTAMP` 列为 0（升级前 19 列）、Flyway 历史全部成功且重复 `migrate` 零动作。同步适配 `FlywayMigrationStartupTest` 与 `SystemDualDatabaseMigrationIntegrationTest` 的旧表断言。
- 前端：`system/auth` 的「OAuth2配置」页签改为只读迁移提示并移除读写弹窗，`src/api/auth-config.ts` 四个客户端函数标注 `@deprecated`；新增 `e2e/auth-oauth2-retired.spec.ts`。

## 应用及检查脚本验证

- 认证定向 `package` 通过 24 项（V65→V66 集成测试、会话 HTTP、撤销流）；system 日期 JSON 3 项、办公日历 21 项、网关路由 4 项定向通过。
- MySQL 迁移脚本覆盖七域，隔离 SQL 正反例 7/7；前后端 `verify-docs.sh --strict` 与 `git diff --check` 通过。
- 独立 R5 最终静态复核 `APPROVE_WITH_NITS`，必修项已关闭；结论不等于发布审批。

- 真实网关联调（隔离环境，2026-12-01 复跑通过）：网关 `GATEWAY_DB_*` 指向隔离 `apex_gateway`、auth `spring.r2dbc` 与 JDBC 同库、system 显式注入 `APEX_SECURITY_DATA_ENCRYPTION_KEY`/`TOKEN_ENCRYPTION_KEY`/`security.encryption.key` 与 `apex.jwks.remote-url`、auth 临时 RSA 密钥后，经网关实测：
  - `/auth/v1/login` 200，`/auth/v1/refresh` 200；
  - `/auth/v1/sessions/statistics` 的 `datetime` 与 `timestamp` 解析后等值；
  - `/admin-api/v1/logs/runtime`、`/admin-api/v1/logs/business`、`/admin-api/v1/monitor/overview`（含 `datetime`）、`/api/v2/overview` 均 200（code=0）；
  - 旧 `/admin-api/v1/auth/config/oauth2/clients` 返回 403（V92 退役后端点关闭）。
  - 隔离前置：测试账号需 `auth_user.account_id` 映射到 `sys_user.id`；清空 Redis 会清除认证中心 JWT 密钥，需重启 auth 重新生成。
  - 办公日历 `/api/office/calendar/events/range` 在隔离环境返回 503：office-service 未成功启动（另需独立库与平台凭据），本轮未验收，属未验证项。
- 带定向选择器的 `verify` 在 Seata JaCoCo 门禁失败；未过滤的扩域 `verify` 已启动，交接时未确认全绿。

## 回滚与发布边界

本轮只对隔离实例演练。生产前必须核对应用连接与迁移连接 `@@session.time_zone`、V65 列属性、表规模、DDL 锁、复制延迟及可恢复备份；如存在手工表定义或多个应用会话时区，不得直接运行。Git 回滚只还原代码；已迁移数据库故障优先按备份与事务日志恢复，不能假设能降回 2038 年受限的 `TIMESTAMP`。本轮未提交、推送或部署。

## 交接包（BE-078，2026-12-01）

- 任务 / 建议状态：BE-078 待复核；FE-035 对应待复核。
- 执行基线 / 工作区：`4eeda335` / `zcode/BE-078-datetime`（前端 `b33414f` / `zcode/FE-035-datetime`），均未提交、未推送、未部署。
- 写入范围核对：范围内——auth V66、system V92 与 OAuth2 开关、时间 DTO、前端认证/开放应用页与 API 封装、时间检查脚本与文档；范围外——BE-073 主工作区、BE-059、他人 worktree 与 `target/`，均未触碰。
- 改动清单：
  1. `apex-auth-service` V66 成对迁移（MySQL 23 列 `TIMESTAMP`→`DATETIME`；PG 校验 no-op）。
  2. `apex-system` 并入 V92 成对迁移（MySQL 32 条 + PG 32 条 DROP 一致），`OAuth2RouterConfig` 两处 `matchIfMissing=false`。
  3. 仅将 `GET /admin-api/v1/auth/config/oauth2/clients` 别名拆为独立受开关 Bean，其余 12 条认证配置端点在默认配置下保持注册。
  4. `OpenAppMigrationRouter` 与 `ClientSecretRotationScheduler` 加同一开关，消除对已删表的活跃读取。
  5. 新增 `SystemV92ConvergenceIntegrationTest`（双库、V91→V92 与空库直达、checksum 前缀不变、重复 migrate 零动作）与 `AuthConfigRouterTest`（主路由端点集合与别名开关）。
  6. 时间 DTO 新增 `datetime`（日志/会话/五类监控），前端日志页优先读取、旧字段回退；行内新增两条 Playwright。
  7. 前端 OAuth2 页签改为只读迁移提示，开放应用页下线迁移导入导出入口，`auth-config.ts`/`open-app.ts` 相关函数 `@deprecated`。
  8. `check-flyway-timestamp-usage.sh` 覆盖七域并新增 `--verify-system-columns` 终态入口。
- 验证证据（原始命令已执行）：
  - `mvnd -pl :apex-system,:apex-auth-service -am verify` → **BUILD SUCCESS**（auth-service 199/0/1 跳过；apex-system PMD 0 违规）。
  - `SystemV92ConvergenceIntegrationTest` 4/4；`AuthConfigRouterTest` 2/2；`AuthDatetimeMigrationIntegrationTest`、`SessionHandlerIntegrationTest`、`DatetimeResponseContractTest` 全部通过。
  - 隔离 MySQL 实跑 V92：`datetime_system` 版本 92，目标 19 列 → **0**，6 张旧 OAuth2 表与 `v_token_health` 均不存在。
  - 真实网关（隔离服务）：`/auth/v1/login` 200、`/auth/v1/refresh` 200、会话统计 `datetime` 与 `timestamp` 等值、运行日志/业务日志/监控概览/`/api/v2/overview` 均 200、旧 oauth2 客户端端点 403。
  - 前端：`vue-tsc` 通过；594 单测 68 文件全绿；`npm run build` 通过；E2E（含两条新增）2/2 与整包串行通过。
  - 两仓 `verify-docs.sh --strict` 0 项；`git diff --check` 干净；静态时间检查脚本通过。
- 独立复核：R5 三轮——REJECT（M1–M4）→ REJECT（R1 误伤整组路由）→ **APPROVE_WITH_NITS**；全部必修与 NITS 已清零。结论不等于发布审批。
- 未验证项：办公日历写路径 `POST /api/office/calendar/events`（需真实飞书/钉钉/企微账号绑定，隔离环境返回 400「未绑定」，未伪造）；生产环境 V92 的实际 DDL 锁与复制延迟（已提供只读核查脚本 `preflight-mysql-v92.sh` 并在隔离库演练正/反/错误码用例，生产须在目标环境执行）。
- 已补验收：`GET /api/office/calendar/events/range` 经 38180 隔离网关 **200 / code=0**；`preflight-mysql-v92.sh` 四类用例符合预期；`SystemV92ConvergenceIntegrationTest` 扩清单后 **4/4**。
- 回滚：代码 `git revert`；已执行 DDL 需按备份恢复，不能假设可逆回到 2038 年受限的 `TIMESTAMP`。

## 补验收：办公日历链路（2026-12-01 复跑）

上一轮记录的「office-service 未能启动 / 503」已定位并解决，不是代码缺陷，而是隔离环境配置：

1. office 启动失败根因是数据库容器当时已停止（`Connection refused`），重启容器后正常启动（health 200）。
2. `/api/office/calendar/events/range` 返回 403 的根因是**属性前缀写错**：正确前缀为
   `office.security.authorization`（`OfficePermissionProperties` 的 `@ConfigurationProperties`），
   而非 `apex.office.security.authorization`；前缀错导致 reader-tokens 为空，客户端按设计 fail-closed。
3. 办公权限查询只接受 **HTTPS** 基址与 reader token；隔离环境为此生成自签证书、给 auth 配
   `--server.ssl.enabled=true` 与 `auth-center.authorization-reader-user-id=1001`，并由
   `SPRING_HOME` 之外的临时 YAML 注入 `reader-tokens.default`。
4. 另需把 `office:calendar:*` 权限码写到 **auth 库**（`auth_permission`/`auth_role_permission`），
   因为授权快照按 `tenant=default` 从认证中心权限表读取，system 库的 `sys_permission` 不参与该快照。

**实测结果（经 38180 隔离网关）**：`login` 200 → `GET /api/office/calendar/events/range` **200，`code=0`，`data=[]`**。

写路径仍**未验收**：`POST /api/office/calendar/events` 返回 400「系统用户 1001 未绑定 feishu 平台账号」，
属真实第三方平台绑定依赖，未伪造；不作为通过。

## 补验收：生产 V92 风险的可复跑核查

新增 `scripts/dev/check/preflight-mysql-v92.sh`（默认只读，异常非零退出），覆盖：

| 检查 | 内容 |
| --- | --- |
| 会话时区 | `@@session.time_zone` / `@@system_time_zone` / `sql_mode`；可用 `APEX_DT_EXPECT_SESSION_TZ` 强制比对 |
| Flyway | 最新版本、失败记录数；`--expect applied` 要求 V92，`--expect pending` 提示 V91 前置 |
| 目标对象 | 6 张旧 OAuth2 表、`v_token_health`、该批 `TIMESTAMP` 列数，历史与实物不一致即阻断 |
| 旧数据留存 | 升级前 6 张旧 OAuth2 表逐表行数；非空且仍被消费时必须阻断（V92 会删表） |
| DDL 窗口 | `information_schema` 行数/体积估算（仅用于安排窗口） |
| 锁 | `innodb_trx` 锁等待数与 >60s 长事务，非零即阻断 |
| 复制延迟 | `SHOW REPLICA STATUS`（`\G` 键值解析，SLAVE 回退）的 IO/SQL 线程与 `Seconds_Behind_Source`，>30s 或线程停止即阻断；无复制连接与不可判定分别处理 |
| 备份 | 提示 V92 为 DROP TABLE，不可用 `git revert` 回滚数据 |
| 退出码 | `0` 通过、`1` 有阻断、`2` 用法错误、`3` 数据库查询/连接失败 |

**隔离演练结果**：`datetime_system --expect applied` 通过；构造的 `v91_fixture --expect pending` 通过；
负向用例「expect applied 但实际 V91」返回 4 项阻断、exit=1；「会话时区与期望不一致」返回 1 项阻断、exit=1。

## 复核结论（补验收增量）

R5 对 `preflight-mysql-v92.sh`、`smoke-office-calendar.sh` 与两份补验收文档给出 **APPROVE_WITH_NITS**，两项必改已修：

- **M1**：复制延迟原按表头字段名解析，而 `-N -B` 无表头导致永远匹配不到、在从库上会假阻断。改为 `SHOW REPLICA STATUS`（`\G` 键值解析，SLAVE 回退），并按 `performance_schema.replication_connection_status` 区分「无复制连接」与「不可判定」；`Seconds_Behind` 为 NULL 时只告警不误判。
- **M2**：计数口径统一为——测试断言 **30** 张孤儿表、V92 实际删除 **31** 表 + 1 视图、旧 OAuth2 表 **6** 张（含 `oauth2_client_secret_history`），记录与规格不再出现 24/五表。
- Nits 同批处理：留存与规模循环补齐第 6 张旧表；查询失败以**独立退出码 3**显式报错（不再 `set -e` 静默中止）；口令改用 `MYSQL_PWD` 不进进程列表；测试清单补 `oauth2_authorization_backup_v`（注明历史从未创建）；`scripts/dev/README.md` 登记两个新脚本。

**脚本演练（隔离 MySQL 8.0.46）**：`datetime_system --expect applied` exit 0（无复制连接，正确跳过）；`v91_fixture --expect pending` exit 0 且逐表打印 6 张旧表行数；`v91_fixture --expect applied` exit 1（4 项阻断：版本、旧表、视图、TIMESTAMP 列）；不存在的库 exit 3（查询失败显式报错）。`SystemV92ConvergenceIntegrationTest` 扩清单后复跑 **4/4 通过**。

## 合入后补齐复核（2026-12-01）

业主指示立即提交并推送至 dev/test/master，故本批改动为「先合入、后复核」。复核结果：

- **已修**：`CacheServiceImpl`/`CacheConsistencyService` 加 `apex.features.cache` 条件后，system 模块 12 处服务仍强依赖这两个 Bean，而 `application-basic.yml` 明确 `features.cache=false`，会导致基础档启动失败。新增 `NoOpCacheService`、`NoOpCacheConsistencyService`（仅 cache=false 装配）与 `CacheDisabledFallbackTest`（2/2 通过），语义等同无缓存。
- **已核**：`MailService` 改 `ObjectProvider` 后，全仓仅 `ChuanglanSmsConfig` 一处构造点，已在 `009dafc9` 对齐；`4eeda335..HEAD` 对 `db/migration/**` 只有新增（V66/V92/V11），无 `M`/`D`，历史迁移未被改写；`DocumentTenant.requireCurrent()` 缺失或非法租户即 FORBIDDEN（fail-closed）；K8s 为默认拒绝 NetworkPolicy + `runAsNonRoot/allowPrivilegeEscalation=false`，无放宽；`.env.example` 仅新增注释与 `CONTAINER_ENGINE/DEPLOY_RUNTIME`，无真实密钥（提交中的 `KEYSTORE_PASSWORD="integration-only"` 为集成测试自签口令）。
- **前端**：合并后重跑全量 E2E **21/21 通过**（覆盖 auth 与 open-app 两处冲突文件所在页面）；`auth`/`open-app` 页无 `oauth2Clients`/`importSummary` 等残留；`vue-tsc` 与 605 项单测通过。

