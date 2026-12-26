# 2026-12-23 前后端全量评审整改优化方案

> **状态**：**已确认并全部闭环**（2026-12-23 完成 B1–B5、F1–F3；2026-12-24 完成 BE-116 后端千行大类拆分与 FE-041 前端巨型 SFC 拆分/WebKit 浏览器矩阵，并补齐 P3-B2/B3 审计脚本与 P3-F2 审计报告归档）
> **执行状态**：后端 B2 `1864d48e` → B1 `3bcfaec2` → B4 `2d7144ac` → B3 `3d46b02e` → B5 `c20ad3c8` → BE-116 `da2d2a5a`..`55392c6f`；前端 F1/F2/F3 见 FE-040 记录，FE-041 `165aa29`..`fce820b`；证据汇总见 [12-23 整改记录](../records/2026-12-23-full-review-remediation.md) 与 [BE-116 记录](../records/2026-12-24-be116-split-large-classes.md)
> **来源评审**：[2026-12-23 前后端全量评审报告](../reviews/2026-12-23-full-repo-review.md)
> **范围**：后端 `apex-scaffold`（`dev` @ `b5927de1`）+ 前端 `apex-admin-web`（`dev` @ `78a995e`）
> **原则**：先清 P1，再收敛 P2 工程债，最后处理 P3 卫生项；分批提交、每批可独立验证与回滚；不改变接口契约与业务语义

---

## 0. 目标与验收基线

| 目标 | 当前 | 目标值 |
| --- | --- | --- |
| 生产主体未登记 `.block()` | 34 处 | 0 处未登记（白名单外） |
| AI 知识快照与代码事实 | 租户缺省值冲突 | 全部一致 |
| OpenAPI 归档快照 | 1.2.0（2026-10-01） | 与当前 `1.3.1` 一致 |
| 版本可追溯 | 无 Git tag | 至少 `v1.3.1` 标签（需业主授权） |
| 前端 lint 门禁 | 无 | ESLint + Prettier + `npm run lint` 接入 CI |
| 前端生产 console | 65 处 | 0 处（统一 logger / DEV 开关） |
| 前后端交付文档基线 | 旧哈希 | 与当前 HEAD 一致 |
| 门禁 | 现有全部绿 | 现有全部绿 + 新增检查全绿 |

---

## 1. 批次划分

### 批次 B1（后端 P1）：`.block()` 红线收口与守卫

**改动范围**
- 请求链/核心链整改（改为响应式组合或显式调度到 `BlockingIoSchedulers`）：
  - `apex-services-bom/apex-auth-service` 的 `JwtKeyBootstrapRunner`（启动阶段：登记例外）
  - `apex-components-parent/apex-system/.../application/service/login/LoginResponseHelper.java:189`
  - `apex-components-parent/apex-system/.../application/service/SubscriptionService.java:213,230`
  - `apex-shared-parent/apex-infrastructure-cache/.../TokenServiceImpl.java:682,702`
  - `apex-shared-parent/apex-infrastructure-messaging/.../MqProducerService.java:280,283`
  - `apex-components-parent/apex-system/.../infrastructure/mq/listener/UserMessageListener.java`（7 处）
  - 其余适配器/后台任务：确认运行线程后，保留者登记白名单，能改则改。
- 守卫：
  - `scripts/governance/audit-backend-rules.sh` 新增「未登记 `.block()`」检查（白名单文件+行/原因清单）；
  - 新增 ArchUnit 测试（与 `NoAutowiredArchTest` 同风格）扫描 `src/main/java` 中 `.block()` 调用，白名单精确到文件，防止扩散；
  - `AGENTS.md` 0.5 补充例外登记表（仅后台任务/启动/CLI）。

**验证命令**
```bash
source scripts/build/init-build-env.sh
bash scripts/governance/audit-backend-rules.sh --strict
mvnd -T4 -B -pl :apex-system,:apex-auth,:apex-infrastructure-cache,:apex-infrastructure-messaging -am test
bash scripts/governance/verify-docs.sh --strict
```
**回滚**：单提交 `git revert`；白名单与守卫同批提交。

### 批次 B2（后端 P1）：AI 知识快照与文档事实对齐

**改动范围**
- `docs/reference/ai-knowledge/02-apex-scaffold-current-state.md:44` 改为缺省 `true`，与 `configuration.md:834`、`requirements-traceability.md` TENANT-003、`MybatisPlusConfig.java:70` 一致；
- 同步更新 `docs/reference/ai-knowledge/01-project-map.md` 中相关配置口径；
- 复核确认 `docs/08-project-management/delivery/risk-register.md` R-04（`release.sh` 默认版本）已标注已修复且脚本已从 `pom.xml` 解析版本，无需改动；
- `docs/plans/README.md` 中 BE-044/BE-084/BE-087 状态按实际情况收口或注明剩余项；
- 后端交付文档基线哈希回填为当前 HEAD（提交后由 R0 回填）。

- 修复 `scripts/ci/check-doc-links.sh` 的 23 条 `docs/archive/legacy` 断链（历史归档路径已迁入业务库 `interfaces`）：改为行内代码或加注历史归档说明，必要时在脚本中维护精确的归档白名单并说明理由；确保退出码 0。

**验证命令**
```bash
bash scripts/governance/verify-docs.sh --strict
bash scripts/governance/check-doc-layout.sh --strict
bash scripts/governance/check-doc-refs.sh --strict
bash scripts/ci/check-doc-links.sh && echo LINKS_OK
```
**回滚**：文档提交整体 `git revert`。

### 批次 B3（后端 P2）：OpenAPI 快照、版本标签与生成物

**改动范围**
- 使用现有 OpenAPI 生成入口（`scripts/dev/openapi/` 或 CI 脚本）重生成 `openapi-latest.{json,yaml}` 与 `openapi-1.3.1-<sha>.{json,yaml}`，更新 `MANIFEST.md`（归档时间/版本/提交）；
- 发布标签：在确认发布基线后由业主授权创建 `v1.3.1`（`git tag` 不自动执行，需确认）；
- 在 `.github/workflows/release.yml` 或发布脚本中增加「OpenAPI 快照刷新/存在性校验」步骤；
- 清理工作区 `dist/apex-scaffold-1.3.1-standard/`（构建产物，可删除，不入库）。

**验证命令**
```bash
bash scripts/governance/verify-docs.sh --strict
bash scripts/governance/check-doc-refs.sh --strict
bash scripts/dev/apex-preflight.sh --fast
```
**回滚**：归档文件按版本提交，可整提交 `git revert`。

### 批次 B4（后端 P2）：默认凭据与模板加固

**改动范围**
- `scripts/deploy/service/start-local.sh`：只从 `.env`/环境变量读取凭据，缺失时给出生成提示或明确仅 dev 的显式 flag（`ALLOW_DEV_DEFAULTS=1`）；JWT secret 落 `.env`（不进库）；
- `k8s/deployment.yaml:71-90`：敏感值改为 `secretKeyRef`（配套 `charts/apex-scaffold/templates/secret.yaml` 或以文档说明）；模板中保留明确占位并加强 `check-helm-chart.sh` 检查（生产 values 中占位值即失败）；
- `config/monitoring/podman-compose.yml:62`、`podman-compose.infra.yml:395`、`config/monitoring/kibana/kibana.yml:20`：改为 `${GRAFANA_ADMIN_PASSWORD:?}` 等强制变量，`.env.example` 补声明；
- 预检脚本增加「非 dev profile 检测到默认口令拒绝启动」的提示项。

**验证命令**
```bash
bash scripts/governance/check-helm-chart.sh
bash scripts/dev/apex-preflight.sh --fast
grep -rn 'changeme\|GF_SECURITY_ADMIN_PASSWORD: admin' k8s config podman-compose*.yml | grep -v example
```
**回滚**：单批次 `git revert`；模板变量需同步 `.env.example`。

### 批次 B5（后端 P2/P3）：大类拆分与检查脚本补齐

**改动范围**
- 优先拆分服务类：`GeneratorWizardService`（1423）、`AuthService`（1070）、`RemoteApiClient`（1188）、`SamlProtocolAdapter`（1046）、`MonitorMetricsCollector`（1040）；`RouterOpenApiConfig`/`OpenApiDocumentationCustomizer` 按域拆分配置类；
- 拆分必须保持现有测试与 OpenAPI 产物 diff 为空（行为不变）；
- `audit-backend-rules.sh` 第 6 项对抽样疑似项输出人工确认清单（或忽略注解合法载体）；
- `ConfigEncryptionCLI` 确认非 Web Bean 并在 Javadoc 标注；
- 可选：`Hikari`/基础设施无变更。

**验证命令**
```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-system,:apex-infrastructure-remote -am verify
bash scripts/governance/audit-backend-rules.sh --strict
```
**回滚**：按拆分文件分提交，可单独 revert；不做接口签名变更。

### 批次 F1（前端 P2）：代码风格门禁（ESLint / Prettier）

**改动范围**
- 新增 `eslint.config.mjs`（`eslint-plugin-vue` + `@typescript-eslint`，flat config），`prettier` 配置；
- `package.json` 新增 `lint`、`lint:fix`、`format:check` 脚本；
- CI `.github/workflows/ci.yml` 增加 lint job；对存量问题先 `warn` 分级或一次性自动修复，禁止 `eslint-disable` 全量糊；
- 修复 `no-unused-vars`、Vue 模板规范问题。

**验证命令**
```bash
npm run lint
npm run build
npx vitest run
bash scripts/governance/verify-docs.sh --strict
```
**回滚**：配置与修复分提交；如 lint 规则导致大量改动，可先只启用推荐规则子集再逐步加严。

### 批次 F2（前端 P2）：日志收敛与 `console` 清理

**改动范围**
- 新增 `src/utils/logger.ts`（仅在 DEV 输出、统一前缀，生产 no-op 或可配置级别）；
- 替换 `useFormDraft.ts`、`useTableConfig.ts`、`mock/index.ts`、`error-handler.ts`、`request-cache.ts` 等 65 处 `console.log/debug`（保留 `console.error` 仅错误边界/未捕获异常）；
- 用 `grep -rn 'console\.' src --exclude='*.spec.ts'` 验收。

**验证命令**
```bash
grep -rn 'console\.' src --include='*.ts' --include='*.vue' | grep -v '\.spec\.\|\.test\.\|__tests__' | wc -l
npm run build && npx vitest run
```
**回滚**：纯替换，整批 `git revert`。

### 批次 F3（前端 P2/P3）：交付文档回填、报告产物与测试补齐

**改动范围**
- `docs/delivery/*.md` 回填基线哈希为当前 HEAD（提交后 R0 回填），核对日期与版本；
- 生成型报告（`reports/unit/*`、`reports/coverage/coverage-summary.json`、`reports/e2e/e2e-results.xml`）改为 CI artifact 或归档到带日期的快照并在文档引用；不再跟踪裸生成物；
- `playwright.config.ts` 补 Firefox/WebKit 项目或明确文档声明仅 Chromium 范围（二选一，默认建议补一个 Firefox 冒烟 project）；
- 新增 `npm run audit` CI job 产出漏洞报告；
- 为 `renderHighlight` 补单测；对巨型 SFC 制定按组件拆分清单（`dashboard/index.vue`、`generator/index.vue`、`FileUploadEnhanced.vue` 等），先抽离纯逻辑 composable。

**验证命令**
```bash
npm run build
npm run test:report
npx playwright test
bash scripts/governance/verify-docs.sh --strict
bash scripts/governance/check-doc-refs.sh --strict
```
**回滚**：文档与配置分批提交，可独立 revert。

### 批次 F4（前端 P2）：巨型组件拆分（可选第二批）

**改动范围**
- 按 `src/components/pro/` 既有模式抽离：仪表盘面板组件、生成器步骤组件、上传子组件、低代码设计器子面板；
- 拆分后快照/单测保持不变，E2E 全绿；
- 仅做结构拆分，不改交互与路由。

**验证命令**：`npm run build && npx vitest run && npx playwright test`。
**回滚**：按文件分提交。

---

## 2. 执行顺序与依赖

```text
B2（文档事实对齐，最快） → B1（.block() 收口+守卫） → B4（凭据加固） → B3（OpenAPI/版本）
F1（lint 门禁） → F2（console 清理） → F3（交付文档与测试） → F4（巨型组件拆分，可选）
B5（后端大类拆分，低优先级，可与 F 系列并行）
```

- 所有批次遵循 `AGENTS.md` 0.6/0.8：先登记任务盘与变更记忆台账，一类改动一次提交（`fix(...)`/`chore(...)`/`docs(...)` 分离）。
- 涉及接口契约/配置默认值变更须先在 `docs/specs/` 出方案（本方案 B1/B4 如仅内部实现与模板变量，不改变对外契约）。
- 每批结束运行对应门禁；后端完整回归建议 `mvnd -T4 -B clean verify`（约 25 分钟，`-T1` 用于 flake 复核）。

## 3. 风险与待业主确认项

1. **是否授权创建 Git 标签 `v1.3.1`**（B3），以及是否统一前后端版本号（1.3.1 vs 1.3.0）。
2. **`.block()` 整改范围**：仅处理请求/事件循环主链 + 其余登记白名单（推荐，低风险），还是全部改为响应式（改动大、回归面广）。
3. **B5/F4 大类拆分**是否本轮做，或仅登记任务后续迭代。
4. **前端 lint 规则强度**：推荐规则集起步（`warn` 对存量）还是一次性全量修复。
5. `reports/` 生成物是否允许从版本库移除（F3）——部分交付流程可能依赖入库快照，需确认。
