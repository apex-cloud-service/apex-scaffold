# BE-079 中台能力运营落地测试报告（2026-12-02）

> **任务**：BE-079（P0 SLO 度量 / P1 契约门禁前置 / P2 版本映射与独立构建演练 / P3 生命周期流程）。
> **性质**：定向验证报告，**不等价于全仓 `mvnd clean verify` 门禁通过**；执行记录与回滚见
> [BE-079 执行记录](../../../records/2026-12-02-be079-platform-operations-execution.md)。
> **基线**：`dev` `22ee07a8`，改动已一类一提交集成至本地 `dev`（`66d931e5`/`226267ab`/`447b8a09`/文档收尾），未推送远端；独立 R5 APPROVE_WITH_NITS（MF-01~03 清零）。

## 1. Java 契约测试

命令（仓库根，固定构建环境）：

```bash
source scripts/build/init-build-env.sh
mvnd -T1 -B -pl :apex-system -am test -Dtest="Capability*" -Dsurefire.failIfNoSpecifiedTests=false
```

实测结果：**BUILD SUCCESS，Tests run: 28, Failures: 0, Errors: 0, Skipped: 0**（2026-12-02）。

| 测试类 | 用例 | 覆盖 |
| --- | --- | --- |
| `CapabilityCatalogGovernanceContractTest`（新增） | 3 | ① SLO 告警规则与能力目录一致（编码标签、组件→job 推导、SLO→阈值推导、`prometheus.yml` 加载）；② 生命周期仅允许 active/deprecated/retired；③ 能力版本=根发布版本（1.3.1） |
| `CapabilityCatalogDocContractTest`（既有，未修改） | 1 | 文档 §1 表格与代码目录十二列逐项一致（版本列已同步） |
| `CapabilityCatalogTest` / `CapabilityUsagePropertiesTest` / `CapabilityUsageServiceTest`（既有） | 8/3/13 | 目录与计量既有行为回归 |

负向验证（变异）：首轮版本映射用例曾因正则误配真实失败（expected 3.5.15 / actual 1.3.1），证明断言可拦截漂移；SLO 规则一致性断言依赖真实文件读取（`../../config/...`），文件缺失/漂移即失败（BE-072 N-5 同款"读真实产物"口径）。

## 2. 契约门禁脚本冒烟（`scripts/ci/check-api-contract-gate.sh`）

`bash -n` 语法通过；7 组用例：敏感变更无规格默认 WARN(0)/strict 阻断(1)、非敏感通过、同集附随规格通过、`CONTRACT_GATE_SPEC` 命中/缺失、`--files` 缺失(1)、非法参数(2)。明细见执行记录 §3.2。

## 3. P2 独立构建演练（构建级，决策 D3 界定）

```bash
mvnd -T1 -B -pl :apex-office-service -am package -DskipTests
# BUILD SUCCESS · 12 模块 · 29.470s
# 产物 apex-office-service-1.3.1.jar（98,997,311 字节）
```

结论：单服务可独立于全量 reactor 构建发布 JAR；容器发布与回切**未执行**，按规格 §9 回滚口径待真实演练。

## 4. 运行级告警触发实测（2026-12-02，隔离实例）

完整监控栈（5 服务）`podman-compose up -d` 后：主栈 `/api/v1/rules` 加载
`capability_slo_availability` **8 条**；隔离测试 Prometheus（同一真实规则文件）挂
伪造 5xx 指标源（5xx 占比 50%）→ 5xx ratio 0.5 → 约第 5.5 分钟
`CapabilitySloBreachIdentityAuth` **firing**（与 `for: 5m` 一致）→ 主栈 Alertmanager
`/api/v2/alerts` 收到（state=active）；Grafana 看板置备命中（uid `apex-capability-slo`）。
测试容器与宿主伪造进程已清理。**新发现**：`host.containers.internal` 解析到 Podman VM
网关而非 mac 宿主，主栈宿主端口抓取 target 全 down，host-mode 抓取口径需按部署形态澄清
（**后经 BE-080/#162 实测更正**：该地址口径无缺陷、可达 mac 宿主，target down 系当时
无业务服务运行所致，详见[执行记录 §8](../../../records/2026-12-02-be079-platform-operations-execution.md)）。

## 5. 未验证项（不得记为通过）

- 真实业务服务的 `http_server_requests_seconds_*` 指标暴露（401/启用）需业务栈启动后验证。
- GitHub Actions 契约门禁步骤真实触发未验证。
- office 独立构建演练止于构建级，容器发布与回切未执行。
