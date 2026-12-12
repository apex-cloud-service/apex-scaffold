# BE-102 / BE-103 · 会议室预约与办公认证主体修复

## 范围与判定

基线 `dev@7b003c32` 加既有在途工作区，执行与独立复核分离，集成租约 `WAITING`。上一轮 BE-038/064/074/076/099 已有技术验收，剩工作区集成，不因本次盘点重开。实际非环境缺陷是：WebFlux 安全链向下游提供 `Authentication`，会议室、通知、同步向导、已办审批却将其直接当作 `AuthenticatedUser`；会议室把这层解开后，预约仍缺日历表的三项非空列。见[已批准范围](../plans/2026-12-12-be102-be103-office-booking-identity.md)。

## 改动

| 卡 | 内容 |
| --- | --- |
| BE-102 | `OfficeRequestIdentity` 从 Reactor SecurityContext 解包已验证的办公用户，拒绝缺失、未认证或不完整主体。会议室入口使用同一身份；在查询日历占用、预约或取消前，以 `CalendarTenantScope` 校验数值租户和可信来源。`INTERNAL` 本地预约生成 `booking-` 标识、`MEETING` 类型和非空组织者显示值；持久化主键仍为响应的 `eventId`。取消只处理本人、同租户、所属房间的本地预约，取消后状态幂等；外部日历事件仍参与占用。 |
| BE-103 | 通知、同步向导及已办审批只替换认证主体的读取方式，通过同一辅助类解包。保留最初的拒绝语义、应用服务参数和安全链；不调用真实外部平台。 |

未更改路由、JWT 验签、权限注解、DTO、历史迁移或通用日历 CRUD。会议室管理的字符串租户不改变；日历预约占用按原存储模型要求使用规范数值租户。组织者显示兜底是可信用户 ID，不是档案姓名。

## 验证证据

- 修复前隔离快照：测试装配先对齐现有 `MeetingRoomAssembler(ObjectMapper)`，随后用真实 Spring Security 包装和 `SecurityContextServerWebExchangeWebFilter` 测试，预约与可用性两项均返回 HTTP 400 / `code=401`，而非预期的 HTTP 200。日志 `apex-be102-103-urjzjdmu/booking-baseline-http.log`。
- 修复后对同一用例：定向 Maven 反应堆 13/13（46.266 秒），62 项单测与 2 项 Failsafe 测试零失败、零错误、零跳过，Spotless 通过。新增 H2 测试使用既有 `db/basic-schema.sql`、真实 Mapper、转换器、填充器和乐观锁配置，经现有 WebFlux 路由预约、查库确认三列与属主、校验冲突、本人取消和重复取消，释放后重订。本地外的日历事件仍占用且不会从预约入口取消。日志 `apex-be102-103-urjzjdmu/booking-focused.log`。

- 办公模块完整门禁：`mvnd -T1 -B -pl :apex-office,:apex-office-service -am verify`，13/13 模块成功（3 分 38 秒）。Surefire XML 1,482 项、Failsafe XML 27 项；合计 1,509 项，0 失败、0 错误、10 跳过。
- 基本档补验：在另一隔离副本使用 `-Pbasic` 重跑同一组定向回归与 Spotless，62 项单测及 2 项 Failsafe 测试零失败、零错误、零跳过（1 分 48 秒）。这是基本档的定向门禁，不是全档部署验收。日志 `apex-be102-basic-3i9f4ak3/basic-focused.log`。
- 基本档同组完整单测：同一副本执行 `mvnd -T1 -B -o -Pbasic -pl :apex-office,:apex-office-service -am test spotless:check`，反应堆 13/13（3 分 34 秒），Surefire XML 1,482 项零失败、零错误；`test` 不含 Failsafe。日志 `apex-be102-basic-3i9f4ak3/basic-unit-full.log`。
- 全仓标准档第一次：`mvnd -T1 -B clean verify` 33 分 35 秒，43 个模块成功，`apex-auth-service` 失败，`apex-aggregation-service` 因依赖它被跳过。失败用例是 `DualServiceAuthorizationIntegrationTest.unifiedServiceCachesHttpsCenterAuthorizationInRealRedis`，对认证中心的 HTTPS 调用未在 3 秒业务超时内返回。本次快照与上一轮通过的全量快照逐文件比对，差异只在办公两个模块；该类上一轮 13.64 秒，本次 44.69 秒，五个用例均慢约三倍。该模块排在最后执行（08:55 至 09:01），运行期间及结束后测得 12 核主机负载均值 25 至 41；构建结束后 CPU 仍有约 55% 被桌面应用占用，当时我方没有其他构建在跑，容器全部退出，无 kind 集群。未放宽超时、未改断言，单独重跑该类 5 项全过（13.84 秒，失败用例 7.70 秒）。日志 `apex-be102-103-urjzjdmu/booking-final-full.log`、`auth-it-triage.log`。
- 全仓标准档第二次：快照重新同步到当前工作区后执行同一命令 `mvnd -T1 -B clean verify`，45/45 模块成功（27 分 18 秒）。Surefire XML 6,353 项、Failsafe XML 419 项；合计 6,772 项，0 失败、0 错误、34 跳过。较上一轮通过的 6,765 项增加 7 项，与本轮新增用例逐类核对一致（单测 5 项、集成测试 2 项），跳过数不变。首次失败的类本次 5 项全过（13.31 秒）；新增的真实 Mapper 预约集成测试 2 项通过。运行后比对快照与工作区，`apex-*` 与 `scripts` 下源码、脚本、POM 无差异，只有 `.DS_Store`、日志和缓存等本地产物不同。日志 `apex-be102-103-urjzjdmu/booking-final-full-2.log`。
- 独立 R5 技术裁决 `APPROVE_WITH_NITS`，无必修项。复核比对当前源码、测试及隔离快照，确认 HTTP/业务码映射保持及真实 Mapper 定向证据；BE-103 拒绝测试已锁定 HTTP 状态与不调用服务，响应体码断言是非阻断增强建议。裁决不代替完整门禁或集成验收。

## 交接与回滚边界

只交付工作区，未暂存、提交、推送或发布。归属固定为 BE-102 的预约/共享身份读取与 BE-103 的三个同根接口。若需回退，先按受审差异撤回 BE-103 的三个调用点与回归，再撤 BE-102 的共享身份类、会议室变更和对应测试；不恢复整个工作区，不回退先前的租户边界和 Flyway 历史。本轮增量做过局部逆向 `--check`，均退出 0，未执行回退：BE-102 八路径 stable patch-id `5c200c46a7754cf67bbf31a06f511674459dc12e`；BE-103 六路径 `a1ec162efa9a465b699b8eefbebe815c6ff4741c`。进程内真实 Mapper、合成身份不能替代真实 JWT 颁发渠道、供应商联调或生产历史数据验收。

## 复核建议处理与后续登记（2026-12-12 追加）

- 复核的非阻断建议已处理。新增 `OfficeIdentityRejectionRouterTest`，单独绑定通知、同步向导、审批三组 Router，经真实响应写出路径断言 HTTP 400 与响应体业务码，并确认未触达应用服务；连同既有处理器用例共 29 项通过，Spotless 通过。通知与同步预检的业务码为 `401`。已办审批缺少主体时抛的是通用异常，修复前即如此，业务码为 `-1`；用例按现状固定，并注明它与同类入口不一致。
- 核查中发现并登记、尚未改代码的两项：
  - **BE-104**：办公库的审批流程、审批撤销、日历事件、平台消息四张在用表，租户列仍是 `BIGINT`；全平台其余租户列都是字符串，平台默认租户编码为 `default`。按代码路径，非数字编码租户在审批仓储转换时抛错，在日历与会议室预约被数值边界拒绝。这是 BE-077 文档域方案明确未覆盖的部分，拟沿用同一做法收口。该判断来自代码与迁移脚本核对，未在运行环境复现。
  - **BE-105**：审批域待办列表、发起列表以及发起、审批动作的操作人取自客户端参数，服务端只按租户过滤；已办列表缺少主体时的业务码与同类入口不一致。属于安全口径，待裁决后再出规格。
