# 双仓中台化零风险重构独立 R5 复核记录（BE-124 / FE-045）

> 评审对象：`apex-scaffold`（BE-124）与 `apex-admin-web`（FE-045）未提交工作区改动（基线 `85b67c49` / `c4970f5`，均为 `dev`）
> 评审角色：未参与执行的独立 R5 子代理（只读）；执行体不自审自放
> 方案正文：[双仓中台化零风险重构方案](../specs/2026-12-30-two-repo-middle-platform-refactor.md)
> 执行记录：[后端记录](../records/2026-12-30-two-repo-middle-platform-refactor.md)、前端 `docs/records/2026-12-30-two-repo-middle-platform-refactor.md`

## 1. 第 1 轮复核（独立 R5）

结论：**REQUEST_CHANGES**（无运行契约破坏；必须修 4 项，建议修若干）。

| 编号 | 类型 | 发现与证据 | 影响 |
| --- | --- | --- | --- |
| MF-1 | 记录失实 | 后端记录 §4 称「仅新增测试、治理脚本/清单与文档；未改生产代码」，但实际修改了生产文件 `AuthService.java`（`isTokenSubjectMismatch`，§2/§3 已列）；方案 §3 影响面与 §5 回滚未提该文件 | 影响面与回滚说明不准确 |
| MF-2 | 边界覆盖缺口 | `LowcodeBoundaryArchTest` 原仅覆盖 4 个核心包（约 38 文件）；低代码 `interfaces/handler`、`interfaces/router`、`domain/repository`、`infrastructure/persistence` 共 26 文件未受约束（如 `LowCodeGovernanceRepositoryImpl` 直接依赖 `Menu/Permission/RoleMapper/PO`），记录「固化低代码四层包边界」表述易误解 | 低代码边界守护口径大于实际 |
| MF-3 | 契约基线冲突 | `config/contracts.baseline.json` 将 `refreshToken` 同时列入 `backendOnly` 与 `frontendOnly`；且 `LoginResponse.refreshToken` 标注 `@JsonIgnore`，不属于 JSON 响应字段；`check-contracts.mjs` 未校验分类集合互斥，掩盖错误 | 契约基线失真、脚本漏检 |
| MF-4 | 契约矩阵方法缺失 | `docs/specs/2026-12-30-cross-domain-contract-matrix.md` open-apps 行仅写 `GET/POST/DELETE`，`InternalAuthRouter` 实际还包含 `PUT /{clientId}` 与 `PUT /{clientId}/status` | 内部契约矩阵与实现不一致 |

第 1 轮建议修（nits）：网关快照测试 `StandardEnvironment` 含宿主环境变量且路径依赖模块 cwd；内部路由快照未扫描 `apex-business-parent`；契约序列化测试仅锁 4/8 个 DTO 且时间格式只断言 `isTextual`；fail-closed 未知租户快照仅验证透传；契约脚本单仓 CI 静默按快照对拍、字段解析器绕过注解同行/类型等；前端边界脚本未覆盖经 `@/api/*` 的跨域与 platform/stores/layouts 直连 axios；`platform/kernel/session` 无租户入口且多数消费方仍走旧 import；文档状态口径不一致（前端 plans README「执行中」、方案状态「实施中」）；`gen-view-registry` 非 strict 模式仍打印通过。

## 2. 执行体整改（第 1 轮必须修清零）

| 编号 | 整改内容 | 证据 |
| --- | --- | --- |
| MF-1 | 后端记录 §4、方案 §3/§5 补记 `AuthService` PMD 等价提取的影响与单独回滚口径；方案状态改为 W0–W4/W6 已实施待复核 | 文档 diff |
| MF-2 | `LowcodeBoundaryArchTest` 拆分为核心包、领域仓储端口、接口层、持久化适配层 4 条 ArchUnit 规则并分别使用独立白名单；持久化治理适配器的 Menu/Permission/Role Mapper 与 PO 显式登记；同步记录描述 | `mvnd -T1 -B -pl :apex-system -Dtest=LowcodeBoundaryArchTest,InternalContractRouteSnapshotTest test`：5/5 通过（Lowcode 4 规则 + 内部路由 1） |
| MF-3 | 基线将 `refreshToken` 仅归入 `frontendOnly`，移出 `backendFields`/`backendOnly`；`check-contracts.mjs` 增加三类集合互斥校验、跳过 `@JsonIgnore` 字段（含注解与字段同行）并支持 record 顶层组件解析 | `npm run check:contracts` 通过（4 项契约无漂移） |
| MF-4 | 契约矩阵 open-apps 行方法补齐为 `GET/POST/PUT/DELETE` | 文档 diff 对照 `InternalAuthRouter` 8 条注册 |
| 建议修 | 网关快照改为仓库根定位路径并移除宿主系统属性/环境变量；内部路由快照增加 `apex-business-parent` 扫描；前端计划索引状态改为「待复核」 | `GatewayRouteSnapshotTest` 1/1、`InternalContractRouteSnapshotTest` 1/1、`LowcodeBoundaryArchTest` 4/4 通过 |

其余建议修（契约 DTO 覆盖扩展、前端边界脚本口径扩展、平台租户入口收敛等）作为后续可选增强记录，不影响本轮零运行契约与验收门禁。

## 3. 复验结论

第 2 轮由新的独立 R5 子代理只读复验：**APPROVE_WITH_NITS**，**必须修 0 项**。

- MF-1～MF-4 全部确认清零（方案/记录对 `AuthService` 等价提取与回滚口径一致；低代码边界 4 条规则覆盖核心 4 包、7 个仓储端口、7 个 Handler/Router、29 个持久化类并经 surefire 4/4 通过；`refreshToken` 仅归 `frontendOnly`、脚本集合互斥与 `@JsonIgnore` 解析通过；open-apps 方法列与 `InternalAuthRouter` 8 条路由一致）。
- 抽查确认前端 `check:boundaries`、`check:registry` 通过，无新增运行契约破坏。
- 第 2 轮 nits：记录 §3 测试计数过期（已更正为 4 条规则/12 项）；仓储与持久化白名单复用核心判定导致应用层依赖可被放行（已拆分为专用白名单，持久化层仅允许领域模型/仓储端口/自身持久化/治理 Mapper 与 PO）；record 带参注解解析截断（已改为按括号深度配对）；嵌套源类未扫（Lombok 生成类非手写源码，保留说明）。
- 第 2 轮 nits 处置后复跑：低代码边界 4/4（核心/仓储端口/接口层/持久化层）、内部路由快照 1/1、网关路由快照 1/1；前端 `check:contracts` 通过。
- 最终全仓回归：`mvnd -T4 -B clean verify` **BUILD SUCCESS**（45/45 模块，23:41，Failures 0 / Errors 0，含容器集成测试与 Spotless/PMD(p3c)/JaCoCo）。
- 状态：R0 已按项目提交纪律分批集成到两仓 `dev`（后端 `4c4948de`、`33b2ecb9`、`6f82914e`；前端 `e9b545e`、`74e4fbb`、`480d1f9`、`09b7db5`、`612c524`；收尾文档随各自收尾文档提交），两仓均未推送远端。
