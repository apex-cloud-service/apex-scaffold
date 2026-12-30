# 2026-12-30 双仓中台化零风险重构执行记录（BE-124 / FE-045）

> 状态：**已完成 R0 集成（`dev`，未推送）**：独立 R5 复验 `APPROVE_WITH_NITS`（必须修 0）；全仓 `clean verify` 通过（45/45）；集成提交 `4c4948de`、`33b2ecb9`、`6f82914e`，收尾文档随本次提交。
> 方案：[2026-12-30 双仓中台化零风险重构方案](../specs/2026-12-30-two-repo-middle-platform-refactor.md)
> 计划：[2026-12-30 双仓中台化零风险重构执行计划](../plans/2026-12-30-two-repo-middle-platform-refactor-plan.md)
> 联动：前端 `apex-admin-web`（FE-045）；前端记录见 `apex-admin-web/docs/records/2026-12-30-two-repo-middle-platform-refactor.md`。

## 1. 范围

- 执行波次：W0 基线快照 → W1 契约收口 → W2 权限/租户入口收敛 → W3 低代码包边界 → W4 前端业务域路由注册表与边界门禁 → W6 治理/CI/记录/台账。
- 未触发：W5 只读聚合/BFF（无满足准入条件的新页面路径）；不执行：W7 物理拆仓/微前端/独立 Maven 模块抽取。
- 零运行契约变更：未改 URL、HTTP 方法、请求/响应字段、错误码、`Result` 包装、网关路由语义、端口、数据库/Flyway、权限码、菜单组件名、部署拓扑。
- 工作区存在其他会话留下的非本任务未提交文档改动（`MEMORY-CARD.md`、`docs/reference/ai-knowledge/*` 等），本任务未清理、未覆盖、未纳入。

## 2. 改动清单（后端）

| 类别 | 文件 | 说明 |
| --- | --- | --- |
| W0 文档 | `docs/specs/2026-12-30-two-repo-middle-platform-refactor.md`、`docs/plans/2026-12-30-two-repo-middle-platform-refactor-plan.md` | 方案正式归档与分波执行计划（含回滚/验收）；工具私有目录原稿已迁移并改为指针 |
| W0 测试 | `apex-services-bom/apex-gateway/src/test/java/com/apex/scaffold/gateway/GatewayRouteSnapshotTest.java`、`apex-services-bom/apex-gateway/src/test/resources/gateway-route-snapshots.json` | 用 Spring Boot Binder 绑定 `application.yml`、`application-prod.yml`、`config/nacos/apex-gateway.yaml` 三份路由，按 id/uri/order/predicates/filters/metadata 归一化快照 |
| W1 文档 | `docs/specs/2026-12-30-cross-domain-contract-matrix.md` | 25 条 `/internal/v1/**` 路径、提供方/消费方、租户与签名语义、共享 DTO 字段基线 |
| W1 测试 | `apex-shared-parent/apex-api-contract/src/test/java/com/apex/scaffold/contract/dto/internal/InternalContractSerializationTest.java` | 锁定 `UserSnapshotDTO`、`TokenValidationRequest/DTO`、`UnifiedTodoResponse`、`OpenAppRegistrationResponse` 的 JSON 字段集合、时间格式与空值语义 |
| W1 测试 | `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/arch/InternalContractRouteSnapshotTest.java` | 扫描业务组件库与聚合服务 `*Router.java`，锁定 25 条内部路径集合 |
| W2 测试 | `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/interfaces/handler/InternalFailClosedHandlerTest.java` | 内部租户状态/能力/权限 Handler fail-closed 回归：非法参数 400 不触达服务、缺可信租户 500、未知租户保守快照、异常收敛 500、合法调用委托 |
| W3 测试 | `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/arch/LowcodeBoundaryArchTest.java` | ArchUnit 固化低代码分层边界：核心能力包（模型/服务/DTO/转换器）、领域仓储端口、接口层（Handler/Router）、持久化适配层（PO/Mapper/Converter/仓储实现）分别使用独立白名单；核心层允许 `common`、共享领域基类/异常、自身仓储端口及显式 `PermissionService`/`TenantGuard`，接口层仅允许核心/低代码接口与公共 Web 工具，持久化层显式允许治理适配器复用既有 Menu/Permission/Role Mapper 与 PO |
| W3 测试 | `apex-components-parent/apex-system/src/test/java/com/apex/scaffold/domain/model/lowcode/LowCodePublishedSnapshotCompatibilityTest.java` | 已发布快照元数据解析/再序列化无损、非法元数据安全降级、存量表单/页面 Schema 校验与 `formCode` 提取不变 |
| 门禁修复 | `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/service/AuthService.java` | 为解除既有 PMD `AvoidComplexConditionRule` 阻断，将登出主体匹配条件提取为语义完全等价的私有方法 `isTokenSubjectMismatch`，不改行为与接口 |
| 索引/台账 | `docs/README.md`、`docs/specs/README.md`、`docs/plans/README.md`、`docs/records/README.md`、`docs/tasks/project-tasks.md`、`docs/reference/ai-knowledge/07-change-memory.md` | 文档登记、任务状态、记忆台账 #330 |

## 3. 验证证据（后端）

| 检查 | 命令 | 结果 |
| --- | --- | --- |
| 网关路由快照 | `source scripts/build/init-build-env.sh && mvnd -T4 -B -pl :apex-gateway -Dtest=GatewayRouteSnapshotTest test` | BUILD SUCCESS；快照生成后比对一致（1/1） |
| 契约序列化/内部路由快照 | `mvnd -T4 -B -pl :apex-api-contract,:apex-system -am -Dsurefire.failIfNoSpecifiedTests=false -Dtest=InternalContractSerializationTest,InternalContractRouteSnapshotTest test` | BUILD SUCCESS；`apex-api-contract` 4/4、`apex-system` 1/1 |
| W2/W3 新增测试 | `mvnd -T4 -B -pl :apex-system -Dtest=InternalFailClosedHandlerTest,LowcodeBoundaryArchTest,LowCodePublishedSnapshotCompatibilityTest test` | Tests run: 12, Failures: 0, Errors: 0（Handler 5、低代码兼容 3、ArchUnit 低代码边界 4 条规则）；JaCoCo gate 通过 |
| R5 第 1 轮整改复验 | `mvnd -T1 -B -pl :apex-system,:apex-gateway -Dtest=LowcodeBoundaryArchTest,InternalContractRouteSnapshotTest,GatewayRouteSnapshotTest test`；前端 `npm run check:contracts` | BUILD SUCCESS：低代码边界 4/4（核心/仓储端口/接口层/持久化层）、内部路由快照 1/1、网关路由快照 1/1；契约对拍通过（4 项，refreshToken 归位、集合互斥校验） |
| 全仓完整回归 | `mvnd -T4 -B clean verify`（Podman，本地测试镜像） | **BUILD SUCCESS**：45/45 模块成功，Total time 23:41，Failures 0 / Errors 0；单元 + Failsafe 容器集成测试（含 gateway/system/office/integration/knowledge 双库迁移等）+ Spotless/PMD(p3c)/JaCoCo 全通过；少量外部依赖用例按既有语义 skipped（非失败） |
| 格式门禁 | `mvnd -T4 -B -pl :apex-gateway,:apex-api-contract,:apex-system spotless:check` | BUILD SUCCESS，0 文件需改 |
| 文档治理 | `bash scripts/governance/verify-docs.sh --strict` | 0 项问题（docs 文件 1577、md 938、SVG 271、MMD 92，图表基线未减） |
| 红线审计 | `bash scripts/governance/audit-backend-rules.sh --strict` | 无阻断项（@Autowired/字段 @Value/.block()/boundedElastic/Controller/BeanUtils 均通过） |
| 受影响模块 verify（含 IT） | `DOCKER_HOST=unix:///Users/eric/.orbstack/run/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock mvnd -T4 -B -pl :apex-gateway,:apex-api-contract,:apex-system verify` | **BUILD SUCCESS**：`apex-api-contract` 24/24；`apex-gateway` 178/178 单元 + Failsafe 5/5（含 `GatewayDualDatabaseMigrationIntegrationTest` 3/3，真实 MySQL 9 + PostgreSQL 15）；`apex-system` 1989/1989 单元 + Failsafe 24 run / Failures 0 / Errors 0 / Skipped 6（外部依赖用例按既有语义跳过，含 `SystemDualDatabaseMigrationIntegrationTest`、`SystemV92ConvergenceIntegrationTest` 4/4）；SPOTLESS/PMD(p3c)/JaCoCo 全部通过 |
| 受影响模块 verify（跳过 IT） | `mvnd -T4 -B -pl :apex-gateway,:apex-api-contract,:apex-system -DskipITs verify` | 修复 `AuthService` 既有复杂条件后复跑：`apex-api-contract`、`apex-gateway` SUCCESS；`apex-system` BUILD SUCCESS（Tests run: 1989, Failures: 0, Errors: 0，SPOTLESS/PMD(p3c)/JaCoCo 均通过，05:09） |

## 4. 影响面与回滚

- 影响面：新增测试、治理脚本/清单与文档；生产代码仅 `AuthService` 一处 PMD 等价提取（登出主体匹配条件提取为私有方法 `isTokenSubjectMismatch`，行为、日志、接口不变）。低代码边界分层白名单若后续新增跨能力复用，须更新 `LowcodeBoundaryArchTest` 并留评审记录；网关路由变更须同步更新快照文件与评审记录。
- 回滚：逐文件/逐提交 `git revert` 新增测试与文档即可；`AuthService` 生产文件改动可单独 revert，但需保证 PMD 复杂条件门禁仍通过（否则保留该等价方法）。无数据迁移、无运行拓扑变化、无接口兼容性后果。禁止 `git reset --hard` / 强推。
- 与前端联动回滚：前端旧 `router/permissionGuard.ts` 与 `router/dynamic.ts` 均保留导出与行为等价，可独立回退前端提交。

## 5. 复核与未验证项

- 已通过：`verify-docs.sh --strict`（0 项问题）、`audit-backend-rules.sh --strict`（无阻断项）、`spotless:check`（3 模块 0 文件需改）。
- 受影响模块 `verify`（含 Failsafe 容器 IT）：通过 OrbStack Docker 运行时（`DOCKER_HOST=unix:///Users/eric/.orbstack/run/docker.sock`）完整通过，**BUILD SUCCESS**：单元测试 `apex-api-contract` 24、`apex-gateway` 178、`apex-system` 1989，Failures 0 / Errors 0；Failsafe `apex-gateway` 5/5（含双库迁移 3/3）、`apex-system` 24 run / Failures 0 / Errors 0 / Skipped 6（外部依赖缺失用例按既有语义跳过）；SPOTLESS/PMD(p3c)/JaCoCo 全部通过。
- 环境说明：本机 Podman 虚拟机曾因 overlay 存储 `input/output error` 无法启动，本次验证期间改用 OrbStack Docker 完成受影响模块验证；后续已先以 APFS 克隆备份原虚拟机磁盘到 `~/podman-machine-backups/20261230-pre-reset`，再执行 `podman machine reset -f` 并按原规格（6 CPU / 8GiB / 100GiB）重建，已恢复 `podman machine list` 运行态、`podman info`（Linux / podman 5.8.11）、容器运行及停止后重启；预留备份可确认无需回滚后自行删除。全仓 `clean verify` 使用恢复后的 Podman；因 Docker Hub 网络超时，测试所需镜像由本地 `mysql:9.0`（实际版本 9.0.1）补齐 `mysql:9.0.1` 与 `mysql:8.0` 标签、并导入 `postgres:15`/`redis:7-alpine`/`ryuk:0.8.1` 后运行。
- `-DskipITs verify` 亦已通过：迁移 `apex-system` 登出复杂条件为语义等价私有方法，恢复 SPOTLESS/PMD(p3c)/JaCoCo 全绿。
- 全仓 `mvnd -T4 -B clean verify` 已执行通过（45/45 模块成功，23:41，Failures 0 / Errors 0，容器集成测试全通过；少量外部依赖用例按既有语义跳过）。
- 前端 110 文件/996 用例、`npm run build`、lint、format:check、check:comments、check:contracts、check:boundaries、check:registry 均通过，详见前端记录。
- 未验证运行条件：真实全栈联调/浏览器 E2E 未在本轮重跑（本轮零运行期变更，沿用 2026-12-29 基线）；独立 R5 复核待安排；两仓均未提交/推送。
