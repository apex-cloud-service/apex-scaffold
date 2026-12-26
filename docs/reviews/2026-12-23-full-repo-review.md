# 2026-12-23 前后端全量评审报告（代码 / 脚本 / 配置 / 文档）

> **评审日期**：2026-12-23
> **评审对象**：
> - 后端 `apex-scaffold`：`dev` 分支，HEAD `b5927de1`，根 `pom.xml` 版本 `1.3.1`（工作区 9 项未提交改动）
> - 前端 `apex-admin-web`：`dev` 分支，HEAD `78a995e`，`package.json` 版本 `1.3.0`（工作区 2 项未提交改动）
> **评审方式**：只读静态评审（脚本门禁实跑 + 全仓 grep 取证 + 关键文件人工核读），未运行 Java 构建与前端单测/E2E
> **整改状态**：2026-12-23 已按方案完成 B1–B5（后端）与 F1–F3（前端），证据见 [整改记录](../records/2026-12-23-full-review-remediation.md)；2026-12-24 后端千行大类拆分 BE-116 已完成（[记录](../records/2026-12-24-be116-split-large-classes.md)），前端巨型 SFC 拆分与 WebKit 浏览器矩阵 FE-041 亦已完成（`apex-admin-web` 提交 `165aa29`..`177c8f3`，记录 `apex-admin-web/docs/records/2026-12-24-fe041-split-large-components-and-browser-matrix.md`）
> **配套整改方案**：[2026-12-23-full-repo-review-optimization-plan.md](../plans/2026-12-23-full-repo-review-optimization-plan.md)（已确认并执行；P1/P2/P3 全部整改项于 2026-12-24 复核闭环，含审计 1d `boundedElastic` 检查、POJO 抽样去噪与前端依赖审计 artifact 归档）

---

## 1. 总体结论

| 维度 | 结论 | 摘要 |
| --- | --- | --- |
| 后端代码 | **基本合规，存在响应式红线缺口与超大类别问题** | 治理脚本全绿；但生产主体代码仍有 34 处 `.block()` 未登记例外、多个千行大类 |
| 后端脚本/配置 | **可用，默认凭据与模板占位待收口** | 本地启动脚本与监控/部署模板含明文默认口令 |
| 后端文档 | **骨架完整，但事实同步滞后** | AI 知识快照、OpenAPI 归档、版本标签与部分计划状态与现状不一致 |
| 前端代码 | **结构规范，但缺少 lint 门禁与日志清理** | TS strict 开启、治理脚本全绿、覆盖率 77.68%；无 ESLint/Prettier，生产代码 65 处 console |
| 前端脚本/配置/文档 | **基本完整，交付基线未回填** | 交付文档基线仍写 `5df527e`，实际 HEAD `78a995e`；生成型报告产物入库 |

**总体判定：有条件通过（Conditional Pass）**。不存在阻断级（P0）缺陷；有 **3 项 P1**（后端 `.block()` 红线缺口、后端 AI 知识快照与配置事实冲突、后端文档链接检查脚本实际失败且接入 CI）需优先处置，其余为 P2 工程债与 P3 卫生项。

### 1.1 已实跑门禁结果（只读）

| 仓库 | 命令 | 结果 |
| --- | --- | --- |
| 后端 | `bash scripts/governance/verify-docs.sh --strict` | 通过（0 项问题；docs 1546 文件，svg=271、mmd=92 与基线一致） |
| 后端 | `bash scripts/governance/audit-backend-rules.sh --strict` | 通过（无 `@Autowired`、无字段级 `@Value`、无注解控制器、无手动 Logger、无 BeanUtils；2 处 `@RestControllerAdvice` 为登记例外） |
| 后端 | `git diff --check` | 通过（无空白错误） |
| 前端 | `bash scripts/governance/verify-docs.sh --strict` | 通过（0 项问题；docs 285 文件，mmd/svg 70 对全配对） |
| 前端 | `bash scripts/governance/check-arch-baseline.sh --strict` | 通过（0 问题 0 SKIP） |
| 前端 | `bash scripts/governance/audit-frontend-rules.sh --strict` | 通过（无越权 Axios 实例、无会话键直读直写、`: any` 仅 1 处） |

---

## 2. 问题清单（按严重度）

### 2.1 P1 — 需优先处置

#### P1-B1 后端生产主体代码存在 34 处 `.block()`，与 B1 红线及文档宣称不一致

- **规则依据**：`AGENTS.md` 第 0.5 节 B1「接口一律 `RouterFunction` + `Handler`，返回 `Mono`/`Flux`；禁阻塞 `.block()`」；附录 A「Handler 请求链不使用 `.block()` 或手动 `.subscribe()`」。
- **实测证据**：`grep` 生产 `src/main` 非注释行共 **34 处**，主要分布：

| 文件 | 行号 | 场景 | 风险 |
| --- | --- | --- | --- |
| `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/infrastructure/mq/listener/UserMessageListener.java` | 234, 263, 279, 301, 311, 333, 344 | 消息消费链内 `.block()` | 占用消费者线程，吞吐与取消语义差 |
| `apex-shared-parent/apex-infrastructure-cache/src/main/java/com/apex/scaffold/infrastructure/security/service/TokenServiceImpl.java` | 682, 702 | 令牌黑名单读写 `.block(...)` | 位于认证/刷新令牌主链，阻塞事件循环风险 |
| `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/service/login/LoginResponseHelper.java` | 189 | 登录成功发布领域事件 `.block(...)` | 登录主链（虽带超时降级，仍属阻塞） |
| `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/service/SubscriptionService.java` | 213, 230 | 订阅激活/过期事件发布 `.block()` | 应用服务同步阻塞 |
| `apex-shared-parent/apex-infrastructure-messaging/src/main/java/com/apex/scaffold/infrastructure/mq/service/MqProducerService.java` | 280, 283 | 同步发送 Outbox 落库 `.block(...)` | 同步 API 设计本身阻塞调用线程 |
| `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/infrastructure/search/MeilisearchAdapter.java` | 245, 252, 285, 296 | 索引操作 `.block()` | 阻塞适配器线程 |
| `apex-components-parent/apex-system/src/main/java/com/apex/scaffold/infrastructure/log/LokiAdapter.java` | 70, 108 | 日志推送 `.block()` | 阻塞 |
| `apex-shared-parent/apex-infrastructure-cache/.../distributed/DistributedRateLimitService.java` | 206 | 限流预热 `.block()` | 定时/预热链路 |
| `apex-shared-parent/apex-infrastructure-cache/.../DistributedRateLimitWarmer.java` | 58 | 预热 `.block()` | 同上 |
| `apex-shared-parent/apex-infrastructure-cache/.../DistributedTokenBucketRateLimiter.java` | 229 | 令牌桶 `.block()` | 限流链路 |
| `apex-shared-parent/apex-infrastructure-messaging/.../MessageOutboxDispatcher.java` | 84 | Outbox 调度 `.block()` | 调度线程阻塞 |
| `apex-shared-parent/apex-infrastructure-messaging/.../UserMessageDlqHandler.java` | 112 | DLQ 处理 `.block()` | 消费线程阻塞 |
| `apex-services-bom/apex-workflow-service/.../WorkflowEventOutboxDispatcher.java` | 129 | Outbox 发布 `.block()` | 调度线程阻塞 |
| `apex-services-bom/apex-auth-service/.../JwtKeyBootstrapRunner.java` | 55 | 启动初始化 `.block()` | 启动阶段，可接受但需登记 |
| `apex-shared-parent/apex-infrastructure-remote/.../ManagedWebClientFactory.java` | 1 处 | 工厂初始化 | 需确认语境 |
| `apex-starters-parent/apex-job-spring-boot-starter/.../JobCompletion.java` | 1 处 | 任务回调 | 需确认语境 |
| `apex-components-parent/apex-system/.../SearchIndexReconciliationJob.java` | 77 | 对账任务 | 后台任务 |
| `apex-components-parent/apex-system/.../JobInvoker.java` | 1 处 | 任务调用 | 需确认语境 |
| `apex-business-parent/apex-knowledge/.../KnowledgeIndexReconciliationJob.java` | 1 处 | 后台任务 | 后台任务 |
| `apex-business-parent/apex-knowledge/.../KnowledgeDocumentCleanupJob.java` | 1 处 | 后台任务 | 后台任务 |
| `apex-applications-parent/apex-example/.../UserCachePrewarmStrategy.java` | 1 处 | 示例缓存预热 | 示例代码 |

- **问题**：以上 34 处没有任何一处被 AGENTS.md 或架构测试登记为合法例外，`audit-backend-rules.sh` 也未检查 `.block()`；文档中多处声称「绝不调用 `.block()`」（如 `UserRegisteredEventListener.java:22`），而仓库实际存在大量 `.block()`。
- **影响**：认证主链、应用服务、消息消费存在事件循环线程阻塞风险；红线执行与文档表述不一致。
- **建议**：区分「请求链/事件循环」与「后台任务/启动/CLI」。前者改为响应式组合或 `BlockingIoSchedulers` 隔离；后者在 `AGENTS.md` 0.5 登记白名单并加 ArchUnit/扫描守卫，防止新增未登记 `.block()`。

#### P1-D1 后端 AI 知识快照与代码事实冲突（`apex.tenant.enabled` 缺省值）

- **证据**：`docs/reference/ai-knowledge/02-apex-scaffold-current-state.md:44` 写「`apex.tenant.enabled` 缺省仍 **false**（仅 Enterprise 档开启）」。
- **事实**：`apex-shared-parent/apex-infrastructure-persistence/.../MybatisPlusConfig.java:70` 为 `@Value("${apex.tenant.enabled:true}")`；`docs/05-operations/configuration.md:834` 与 `docs/08-project-management/delivery/requirements-traceability.md` TENANT-003 均为缺省 `true`；`MybatisPlusConfigTest.java:40` 断言缺省 `true`。
- **补充**：该文件当前正处于未提交修改状态（`git status` 显示 `M docs/reference/ai-knowledge/02-apex-scaffold-current-state.md`），改动未消除此冲突。
- **影响**：作为 AI/新成员入口的「当前状态」文档给出相反的安全默认值结论，误导配置与评审。

#### P1-CI1 `scripts/ci/check-doc-links.sh` 实际失败（23 条断链），且已接入 CI

- **实测**：`bash scripts/ci/check-doc-links.sh` 退出码 **1**，扫描 1010 个 Markdown / 17 个 HTML、4747 条链接，**23 条断裂**，全部位于 `docs/archive/legacy`：
  - `docs/archive/legacy/reports/lombok-refactoring-plan.md:49`（2 条）
  - `docs/archive/legacy/trae-documents/auth-center-stage2-complete.md:60,65`（2 条）
  - `docs/archive/legacy/trae-documents/comprehensive-frontend-backend-improvement-plan.md:574`（1 条）
  - `docs/archive/legacy/trae-documents/comprehensive-improvement-final-report.md:42,52,63-69,532,533`（多条）
  - `docs/archive/legacy/webflux-handler-summary.md:19-25`（7 条）
- **根因**：归档文档仍指向迁移前路径 `apex-services-bom/apex-*-service/src/main/java/.../interfaces/...`，而协议层已迁入各业务库 `interfaces` 包（ADR-002 方案乙）；`verify-docs.sh`/`check-doc-refs.sh` 未覆盖该检查，故本地治理脚本全绿但独立链接检查失败。
- **影响**：`.github/workflows/doc-link-check.yml` 在 `dev` push / PR / 每周定时任务执行该脚本，当前状态会**持续红灯**，与「门禁全绿」结论矛盾。
- **建议**：在 `docs/archive/legacy` 断链处加注「历史归档，路径已迁移」并改为行内代码（非链接），或将其纳入 `check-doc-links.sh` 的归档白名单并说明原因；修复后 CI 重跑确认。

### 2.2 P2 — 工程债与时效性

#### P2-B2 OpenAPI 归档快照严重滞后

- `docs/03-api/openapi/MANIFEST.md`：最后归档时间 `2026-10-01`，归档版本 `1.2.0-7fa3ebc`；`openapi-latest.yaml` 版本仍为旧值（`version: null` 头部即来自旧快照）。
- 事实：项目版本已 `1.3.1`，聚合服务（8098）、知识库（8100）及 12 月新增端点（低代码 17 端点等）均无快照。
- 已在 `docs/08-project-management/delivery/risk-register.md:161` 登记为风险，但至今未处置。

#### P2-B3 版本与发布可追溯性

- 根 `pom.xml:41` 版本 `1.3.1`，仓库 **无任何 Git tag**（`git tag` 为空）；`docs/08-project-management/delivery/change-control.md:22` 已承认「当前版本 1.3.1 无对应 Git 标签」。
- 前后端版本号不一致：后端 `1.3.1` vs 前端 `1.3.0`，交付文档未给出双仓版本对照说明。
- 复核更正：`risk-register.md` R-04（`release.sh` 默认版本 1.2.0）已标注「已修复（2026-11-05）」且现网脚本 `scripts/release/release.sh:50` 为 `VERSION="${2:-${POM_VERSION}}"`，**风险已闭环**（初稿误判为未销项，已按实际台账更正）。

#### P2-B4 本地/部署模板中的默认凭据

| 文件 | 行号 | 内容 | 说明 |
| --- | --- | --- | --- |
| `scripts/deploy/service/start-local.sh` | 22–35, 41–54 | `DB_PASSWORD=apex-root`、`REDIS_PASSWORD=apex-redis-password`、`JWT_ACCESS_SECRET`/`JWT_REFRESH_SECRET` 明文默认值 | 本地脚本，但密钥形态易被复制到生产 |
| `k8s/deployment.yaml` | 71–90 | `DB_MASTER_PASSWORD: changeme-*`、`JWT_SECRET: change-this-*` 等 8 个占位值 | 应改为 Secret 引用并 fail-closed 校验 |
| `config/monitoring/podman-compose.yml` | 62 | `GF_SECURITY_ADMIN_PASSWORD: admin` | Grafana 默认口令 |
| `podman-compose.infra.yml` | 395 | `GF_SECURITY_ADMIN_PASSWORD: admin` | 同上 |
| `config/monitoring/kibana/kibana.yml` | 20 | `elasticsearch.password: "kibana"` | 明文 |

- 说明：发布脚本 `scripts/release/release.sh:184-205` 已有敏感文件防泄露自检，上述项主要影响本地/模板场景，但建议加「非 dev 环境检测到默认值即拒绝启动/部署」守卫。

#### P2-B5 后端千行大类集中

| 文件 | 行数 |
| --- | ---: |
| `apex-components-parent/apex-system/.../interfaces/config/RouterOpenApiConfig.java` | 1617 |
| `apex-components-parent/apex-system/.../application/service/GeneratorWizardService.java` | 1423 |
| `apex-components-parent/apex-system/.../interfaces/config/OpenApiDocumentationCustomizer.java` | 1360 |
| `apex-shared-parent/apex-infrastructure-remote/.../RemoteApiClient.java` | 1188 |
| `apex-components-parent/apex-system/.../application/service/AuthService.java` | 1070 |
| `apex-components-parent/apex-system/.../application/support/sso/SamlProtocolAdapter.java` | 1046 |
| `apex-components-parent/apex-system/.../interfaces/monitor/dashboard/MonitorMetricsCollector.java` | 1040 |
| `apex-tools-parent/apex-tools-deployment/.../TokenV42Recover.java` | 1031 |
| 其余 800–1000 行 | 11 个文件 |

> 2026-12-24 更新：BE-116 已完成，上述 8 个千行类均拆分至 1000 行以下（主文件 606–990 行），公开签名与 OpenAPI 语义不变，证据见 [BE-116 记录](../records/2026-12-24-be116-split-large-classes.md)。

- 影响：可读性、评审成本、测试隔离难度；`RouterOpenApiConfig`/`OpenApiDocumentationCustomizer` 为 OpenAPI 元数据配置，可拆分按域组织，其余服务类建议按用例拆分。

#### P2-B6 文档/计划状态滞后

- `docs/plans/README.md` 中三条计划状态滞后：`2026-11-22` BE-044、`2026-12-03` BE-084、`2026-12-05` BE-087 在任务盘均已「已完成」，计划索引仍标「执行中」（已于 2026-12-23 收口）。
- `docs/08-project-management/delivery/delivery-scope.md:5` 基线仍写 `fbcb3635`（本轮整改工作区增量验证，提交后由 R0 回填哈希），而当前 HEAD 为 `b5927de1`，回填未完成。
- 工作区卫生：后端根目录 `dist/`（1237 个文件）为构建产物目录（`.gitignore` 第 8 行已忽略），可定期清理；后端 9 项、前端 2 项未提交改动需确认归属后提交或保留。

#### P2-F1 前端缺少 ESLint / Prettier / Stylelint 代码风格门禁

- `package.json` 的 scripts 仅有 `build`（`vue-tsc --noEmit && vite build`）、`test*`、`check:comments`、`check:registry` 等，**无 `lint` 脚本**；仓库根仅 `.editorconfig`，无 eslint/prettier/stylelint 配置文件。
- 影响：代码风格、未使用变量（TS 仅靠 `noUnusedLocals`）、Vue 模板规范、潜在 bug 规则无自动化保障；CI 也未执行 lint。

#### P2-F2 前端生产代码 65 处 `console.log/debug/error`

- 代表位置：`src/composables/useFormDraft.ts:55,79,108`、`src/composables/useTableConfig.ts:103,145,156`、`src/mock/index.ts:23`、`src/utils/error-handler.ts:284`、`src/utils/request-cache.ts:221,229` 等。
- 影响：生产包输出调试日志，可能泄露内部字段与 key；缺少统一日志级别控制。

#### P2-F3 前端交付文档基线未回填

- `docs/delivery/*.md`（如 `delivery-scope.md:5`、`acceptance-plan.md:5`、`change-control.md:5`、`deliverables.md:5`）均写「代码提交 `5df527e` · 版本 `1.3.0`（提交后由 R0 回填哈希）」，实际 HEAD 为 `78a995e`（后续提交 `dce590b`、`78a995e` 未回填）。
- 核对日期为 `2026-12-19`，与仓库最新提交日期 `2026-12-20` 存在一天时差。

#### P2-F4 前端巨型 SFC / 模块

| 文件 | 行数 |
| --- | ---: |
| `src/views/monitor/dashboard/index.vue` | 1144 |
| `src/views/system/generator/index.vue` | 1122 |
| `src/components/pro/schema.ts` | 1101 |
| `src/components/FileUploadEnhanced.vue` | 906 |
| `src/views/system/auth/index.vue` | 876 |
| `src/views/office/organization/index.vue` | 862 |
| `src/views/system/sso/index.vue` | 814 |
| `src/views/system/security/index.vue` | 784 |
| `src/views/lowcode/page-designer/index.vue` | 755 |

> 2026-12-24 更新：FE-041 已完成，`dashboard`→547、`generator`→599、`schema.ts`→508、`FileUploadEnhanced`→758、`auth`→612、`organization`→517；剩余 `sso`/`security`/`page-designer` 均低于 800 行保持现状；新增 WebKit 冒烟与 CI `e2e` job（Chromium 33 + Firefox 11 + WebKit 11 全通过）。

#### P2-F5 前端生成型测试报告产物入库

- `git ls-files reports` 共 7 项：`reports/coverage/coverage-summary.json`、`reports/e2e/e2e-results.xml`、`reports/unit/test-results.json`、`reports/unit/test-results.xml` 等。
- 影响：生成物入库易与真实运行漂移（本次仅能确认 `reports/unit/test-results.json` 中 794 用例全通过、`coverage-summary.json` 行覆盖 77.68%）；建议作为 CI artifact 发布，文档只引用带日期的归档快照。

### 2.3 P3 — 卫生项与改进建议

| 编号 | 问题 | 证据 | 建议 |
| --- | --- | --- | --- |
| P3-B1 | `ConfigEncryptionCLI` 使用 `System.out.println` 输出密钥 | `apex-components-parent/apex-auth/.../ConfigEncryptionCLI.java:77-107` | CLI 工具可接受，但确认其非 Web 运行期 Bean（应为独立 main）并在 Javadoc 注明 |
| P3-B2 | 红线脚本抽样提示手写存取方法疑似项 | `CircuitBreakerProperties`、`JwksProperties`、`GatewayRateLimitProperties`、`AuthenticatedUser`（2 处）等 | 逐一确认是否属不可变载体/`@ConfigurationProperties` 合法例外，避免长期噪声 |
| P3-B3 | `audit-backend-rules.sh` 未覆盖 `.block()` 与 `Schedulers.boundedElastic()` 硬红线 | 脚本第 1–7 项 | 新增检查项（含白名单）并接入 CI |
| P3-B4 | 前端 E2E 仅 Chromium | `playwright.config.ts:33-35` 仅 `chromium` project；最新评审已记录 Safari/Firefox 未纳入 | 至少增加 Firefox/WebKit 冒烟 job 或明确文档声明范围 |
| P3-F1 | 前端 `v-html` 1 处 | `src/views/knowledge/search/index.vue:50`，`renderHighlight` 先全量转义再仅放行 `<em>` | 当前实现安全，建议补单测锁定转义行为 |
| P3-F2 | 前端无依赖漏洞扫描产物 | `reports/audit/` 目录不存在；`npm run audit` 产物未落地 | 纳入 CI（`npm audit --omit=dev --audit-level=high`）并归档 |
| P3-F3 | 双仓工作区未提交改动 | 后端 9 项（`MEMORY-CARD.md`、`docs/08-project-management/periodic-reports/**`、`docs/reference/ai-knowledge**`）；前端 2 项（`MEMORY-CARD.md`、`docs/reference/ai-knowledge/01-current-state.md`） | 确认为他人/日报改动，不覆盖；按治理流程提交或保留并记录 |
| P3-B5 | `docs/03-api/openapi` 归档脚本未纳入定时门禁 | 见 P2-B2 | 在发布/CI 中增加 OpenAPI 快照刷新步骤 |

---

## 3. 分维度评审摘要

### 3.1 后端代码

- **通过项**：无 `@Autowired`、无字段级 `@Value`、无注解控制器（2 处 `@RestControllerAdvice` 为登记例外）、无 `BeanUtils`、生产无手动 `LoggerFactory`；多租户解析以 JWT claims 为准（`JwtAuthenticationFilter.java:333-343,455-549`），`X-Tenant-Id` 仅用于内部接口并在 `InternalAuthWebFilter` 校验；DDD 七库分层守卫与租户隔离架构测试在位。
- **整改闭环（2026-12-24）**：P1-B1（白名单+1c 阻断）、P2-B5（BE-116 拆 8 个千行类）、P3-B1（CLI Javadoc）、P3-B2（第 6 项 POJO 抽样去噪并豁免 record/@ConfigurationProperties/Lombok）、P3-B3（1c `.block()` + 1d `boundedElastic`）均已完成。

### 3.2 后端脚本与配置

- **通过项**：构建脚本统一 `init-build-env.sh` + `mvnd`，`release.sh:50` 已改为从 `pom.xml` 解析版本；`release.sh:184-205` 有敏感文件防泄露自检；`check-helm-chart.sh` 拒绝空/latest 镜像 tag；`verify-docs.sh --strict` 与 `audit-backend-rules.sh --strict` 全绿。
- **整改闭环（2026-12-24）**：P2-B4 默认凭据去硬编码；P2-B6 计划/评审/交付基线（`55392c6f`）已同步，方案状态已更新为全部闭环。

### 3.3 后端文档

- **通过项**：迁移版本实测与交付文档一致（system V94/94、auth V66/23、workflow V7/7、file V7/7、office V12/12、integration V4/4）；`docs/06-testing/2026-12-19-full-verify-report.md` 记录 6989 用例 0 失败 0 错误 34 跳过；图表基线 271 SVG/92 MMD 未漂移；断链检查通过。
- **整改闭环（2026-12-24）**：P1-D1 租户缺省值对齐；P2-B2 OpenAPI 快照刷新至 `1.3.1-2d7144ac`；P2-B6 基线回填 `55392c6f`；P2-B3 `v1.3.1` 标签已创建。

### 3.4 前端代码

- **通过项**：`tsconfig.json` 开启 `strict/noUnusedLocals/noUnusedParameters`；无 `@ts-ignore/@ts-nocheck/@ts-expect-error`；`audit-frontend-rules.sh` 无越权 Axios/会话键直读；41 个业务 API 模块 + 32 个契约测试与交付文档一致；views 73 个 `.vue` 与文档一致；单测 89 文件（含 99 个测试文件口径）/794 用例全通过；E2E 10 spec；覆盖率行 77.68%、分支 68.03%；Containerfile 多阶段构建 + 非 root/nginx 运行。
- **整改闭环（2026-12-24）**：P2-F1 ESLint/Prettier/check:comments 已接入本地与 CI；P2-F2 生产 console 清零；P2-F4 FE-041 拆分 6 个巨型文件至 508–758 行；P3-F1 `renderHighlight` 单测已补；P3-F2 `dependency-audit` job 归档 `reports/audit/audit.json`（artifact `frontend-dependency-audit`）。

### 3.5 前端脚本/配置/文档

- **通过项**：`verify-docs --strict`、`check-arch-baseline --strict`（含后端可达时校验）、红线扫描全绿；CI workflow 以 `--strict` 执行治理脚本；`.env.production` 同域相对路径默认空 `VITE_API_BASE_URL`；`.gitignore` 覆盖 `dist/reports/test-results` 等。
- **整改闭环（2026-12-24）**：P2-F3 交付基线回填 `fce820b`；P2-F5 生成物移出跟踪改 CI artifact；P3-F2 依赖审计报告入 artifact；风险登记册 R-01/R-11 已关闭。

---

## 4. 评审边界与未验证项

1. 本轮为**静态评审**：未执行 `mvnd -T4 -B clean verify`、`npm run test:report`、`npm run build`、E2E 与性能/安全扫描；后端测试结论引用 `docs/06-testing/2026-12-19-full-verify-report.md` 与前端 `reports/` 归档快照。
2. 未做真实浏览器/全栈联调、真实 MySQL 9/PostgreSQL 15 Testcontainers、K8s/Compose 部署验证。
3. 前端与后端接口契约抽样核对通过（路径前缀、响应包装、租户/认证头一致），但未逐端点全量比对。
4. 修复方案与执行顺序见配套计划文档，**待业主确认后再实施**；确认后按治理流程在任务盘登记任务并执行。
