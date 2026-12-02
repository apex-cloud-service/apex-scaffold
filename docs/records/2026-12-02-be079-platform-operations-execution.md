# BE-079 微服务中台成熟度评审方案执行记录（2026-12-02）

> **任务**：BE-079（[规格](../specs/2026-12-02-microservice-platform-maturity-review.md)）。
> **授权**：业主 2026-12-02 指令「按照上述方案执行，同步调整相关文档、脚本、配置文件、测试代码并生成对应的测试报告」。
> **R0/执行**：Trae（串行单写）；独立 R5 待指派（本记录为执行者交接包，非独立复核结论）。
> **基线**：`dev` `22ee07a8`；2026-12-02 业主授权一类一提交集成至 `dev`（`66d931e5` P0 监控 / `226267ab` P1 门禁 / `447b8a09` P2 代码与目录 / 文档收尾提交），**未推送远端**。
> **决策点落地**：D1 配置级执行 · D2 路径 B（收窄目录口径）· D3 构建级演练 · D4 平台内部目标 · D5 实名名单待业主。

## 1. 变更清单

| 类别 | 文件 | 变更 |
| --- | --- | --- |
| P0 配置 | `config/monitoring/prometheus/capability-slo.rules.yml` | 新增：八能力 `CapabilitySloBreach*` 告警（5m 窗口 5xx 错误率 > 1−SLO，携带 `capability`/`slo` 标签） |
| P0 配置 | `config/monitoring/prometheus/prometheus.yml` | `rule_files` 增加 `capability-slo.rules.yml` |
| P0 配置 | `config/monitoring/grafana/capability-slo-dashboard.json` | 新增：能力 SLO 可用性看板（6 条表达式覆盖八能力，阈值线 0.999） |
| P0 配置 | `config/monitoring/podman-compose.yml` | grafana 挂载新增看板文件 |
| P1 脚本 | `scripts/ci/check-api-contract-gate.sh` | 新增：契约敏感变更门禁（5 类敏感路径，附随 `docs/specs/` 规格判定；默认告警，`--strict` 阻断） |
| P1 CI | `.github/workflows/ci-cd.yml` | code-quality job 新增 `API contract change gate` 步骤（`--strict`，PR/push 基线自动解析） |
| P1 索引 | `scripts/README.md` | ci 小节登记新脚本 |
| P2 代码 | `apex-system` `CapabilityCatalog.java` | 八能力目录版本 `1.0.0` → `1.3.1`（与根发布版本对齐；展示值变更，无逻辑变更） |
| P2 测试 | `apex-system` `CapabilityCatalogGovernanceContractTest.java` | 新增 3 项守护：SLO 告警规则↔目录一致性、生命周期枚举（active/deprecated/retired）、能力版本=根发布版本 |
| P2 演练 | （无文件变更） | office 单服务子集独立构建演练（见 §3.3） |
| P3/P1 文档 | `docs/02-architecture/capability-catalog.md` | 消费方口径收窄（路径 B）；§4 变更流程扩至五步；新增 §5 SLO 度量与告警、§6 生命周期与变更评审流程；版本列同步 `1.3.1` |
| 文档 | `docs/specs/2026-12-02-microservice-platform-maturity-review.md` | 状态头改为已授权执行 + 决策点落地口径 |
| 文档 | 本记录、[测试报告](../06-testing/middle-platform/20261202-be079/report.md)、任务盘 BE-079 卡、台账 #159、`docs/README.md`、`docs/specs/README.md` | 登记与索引 |

## 2. 未改动项（红线核对）

- 未改 HTTP 契约、`Result<T>`、模块坐标、parent 继承、运行模块清单、Flyway 迁移、网关路由、租户与安全语义。
- `CapabilityCatalog` 仅改展示版本字符串；订阅校验/门禁逻辑零变更。
- 既有图表资产零删改；`CapabilityCatalogDocContractTest` 未修改（其断言自然通过）。

## 3. 验证证据（真实命令与输出）

### 3.1 能力目录契约测试（含新增治理契约）

```
APEX_ROOT=/Users/work/apex-scaffold zsh -c 'source scripts/build/init-build-env.sh && \
  mvnd -T1 -B -pl :apex-system -am test -Dtest="Capability*" -Dsurefire.failIfNoSpecifiedTests=false'
→ Tests run: 28, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS
  （CapabilityCatalogDocContractTest 1/1、CapabilityCatalogGovernanceContractTest 3/3、
   CapabilityCatalogTest 8/8、CapabilityUsagePropertiesTest 3/3、CapabilityUsageServiceTest 13/13）
```

首轮运行曾失败（POM 版本正则误配依赖版本 3.5.15），修正为锚定根坐标后复跑通过；失败截图未保留，根因与修正在本节如实记录。

### 3.2 契约门禁脚本冒烟（7 用例）

| 用例 | 输入 | 结果 |
| --- | --- | --- |
| T1 | 敏感文件、无规格、默认模式 | WARN，exit 0 |
| T1s | 同上 `--strict` | exit 1（阻断） |
| T2 | 仅非敏感文件 | 通过，exit 0 |
| T3 | 敏感文件 + 同集附随 `docs/specs/*.md` | 通过，exit 0 |
| T4 | `CONTRACT_GATE_SPEC` 指向存在文件 | 通过，exit 0（修复 bash 3.2 全角字符坑后） |
| T5 | `CONTRACT_GATE_SPEC` 指向不存在文件 + `--strict` | exit 1 |
| T6/T7 | `--files` 文件缺失 / 非法参数 | exit 1 / exit 2 |

### 3.3 P2 独立发布演练（构建级）

```
mvnd -T1 -B -pl :apex-office-service -am package -DskipTests
→ BUILD SUCCESS，12 模块，29.470s（2026-12-02 12:11:38）
产物：apex-services-bom/apex-office-service/target/apex-office-service-1.3.1.jar（98,997,311 字节）
```

演练结论：单服务子集可独立于全量 reactor 构建出可发布 JAR。**演练止于构建级**：容器镜像构建/推送、`apex.sh` 子集部署与回切未执行（决策 D3 界定为构建级演练；发布/回滚按 §5 脚本口径执行，属后续真实演练项）。

## 4. 未验证边界（不得记为通过）

1. **告警/看板容器级校验已过、运行时触发未实测**：2026-12-02 以
   `podman run --rm --entrypoint promtool ... prom/prometheus:v2.53.0` 实测
   `check rules capability-slo.rules.yml` → `SUCCESS: 8 rules found`、
   `check config prometheus.yml` → valid 且两个规则文件均可达（证明挂载路径与
   `rule_files` 引用在容器内成立）；但未启动完整监控栈实测指标抓取与告警触发，
   `http_server_requests_seconds_*` 指标真实暴露仍需服务启动后验证
   （与 `docs/05-operations/reactor-netty-metrics-guide.md` 同款口径）。
2. **CI 门禁**：`ci-cd.yml` 新步骤在 GitHub Actions 真实触发未验证（本地仅 bash 冒烟）。
3. **集成状态**：独立 R5 已复核（APPROVE_WITH_NITS，MF-01~03 与 N-1 清零）并已分四笔一类一提交集成至本地 `dev`（见文件头），未推送远端；容器栈告警实测与 CI 真实触发仍未验证，任务保持待复核，不得据此关闭。
4. 既有断锚 2 处（任务盘 `07-change-memory.md#144/#148`）为基线问题，未在本轮范围内修复。

## 5. 回滚方式

全部改动未提交，直接按文件类别恢复工作区即可：

```
git checkout -- config/monitoring/prometheus/prometheus.yml config/monitoring/podman-compose.yml \
  .github/workflows/ci-cd.yml scripts/README.md \
  apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/capability/CapabilityCatalog.java \
  docs/02-architecture/capability-catalog.md \
  docs/specs/README.md docs/README.md docs/tasks/project-tasks.md \
  docs/06-testing/README.md docs/reference/ai-knowledge/07-change-memory.md
```

新增文件逐个删除（规格文档为未跟踪新文件，不走 checkout）：`config/monitoring/prometheus/capability-slo.rules.yml`、`config/monitoring/grafana/capability-slo-dashboard.json`、`scripts/ci/check-api-contract-gate.sh`、`apex-components-parent/apex-system/src/test/java/com/apex/scaffold/application/capability/CapabilityCatalogGovernanceContractTest.java`、`docs/specs/2026-12-02-microservice-platform-maturity-review.md`、本记录、`docs/06-testing/middle-platform/20261202-be079/`。提交后若需回滚改为按类分批 `git revert`（遵守 §0.6，禁 `reset --hard`）。

## 6. 独立 R5 复核与整改（2026-12-02）

- **结论**：`APPROVE_WITH_NITS`，MF-01~03 必改已全部清零；N-1（CI checkout 无 fetch-depth: 0 致 PR 门禁恒通过）已一并修复；N-3（低流量误报）已在目录 §5 边界注明；N-2/N-4/N-5 留后续处理。R5 证据：独立复跑契约测试 28/28 全绿、门禁脚本 10 项冒烟复现、PromQL 与八能力 job 映射逐项核对一致。
- **MF-01**：`podman-compose.yml` prometheus 服务补挂载 `capability-slo.rules.yml`（原仅单文件挂载，规则在容器内不存在且 Prometheus 静默跳过，告警不生效）。
- **MF-02**：规则文件头注释与目录 §5 的守护测试类名改为真实类 `CapabilityCatalogGovernanceContractTest#sloAlertRulesMatchCatalog`（原写法指向不存在的类）。
- **MF-03**：本记录 §5 回滚清单修正（规格文档移入新增文件删除清单、补 `docs/06-testing/README.md` checkout 项）。
- **N-1**：`ci-cd.yml` code-quality checkout 补 `fetch-depth: 0`，否则浅克隆下 PR 基线不可达、门禁 diff 恒空。
