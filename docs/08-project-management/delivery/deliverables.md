# 交付物清单

> **版本**: v1.1
> **核对日期**: 2026-12-19
> **基线提交**: `55392c6f`（`dev`；2026-12-24 BE-116 千行大类拆分后回填）
> **维护者**: Apex Team

本文档列出一次交付应包含的产物、生成方式与校验方法。**产物必须能从仓库基线重新生成**，只存在于本地的文件不计入交付物。

---

## 1. 可执行产物

### 1.1 服务 JAR

以下八个模块构成**标准发布集合**，与 [release.sh](../../../scripts/release/release.sh) 的 `SERVICES` 数组一致。

| 产物 | 模块 | 生成命令 | 校验 |
| --- | --- | --- | --- |
| 网关 | `:apex-gateway` | `mvnd -pl :apex-gateway -am package -P<档位>` | `java -jar` 可启动，8080 返回健康检查 |
| 系统服务 | `:apex-system-service` | 同上替换模块名 | 8082 业务端口、8083 管理端口 |
| 认证服务 | `:apex-auth-service` | 同上 | 8081 |
| 工作流服务 | `:apex-workflow-service` | 同上 | 8093 |
| 办公服务 | `:apex-office-service` | 同上 | 8084 |
| 文件服务 | `:apex-file-service` | 同上 | 8085 |
| 集成服务 | `:apex-integration-service` | 同上 | 8094 业务端口、8097 管理端口 |
| 聚合服务 | `:apex-aggregation-service` | 同上 | 8098 |

三个**可选运行模块**不进入标准发布包，按需单独构建部署：

| 产物 | 模块 | 校验 |
| --- | --- | --- |
| 任务代理 | `:apex-job-service` | 8095，固定代理 system |
| 脱敏服务 | `:apex-masking-service` | 8096，无持久化 |
| 知识库服务 | `:apex-knowledge-service` | 8100，需 `apex_knowledge` 库 |

档位写入产物内的 `target/classes/apex-build.properties`，可用 `grep build.profile.id` 核对是否与构建命令一致。

> 三个档位的依赖裁剪规则由根 POM 的 `basic`/`standard`/`enterprise` profile 定义；`basic` 档以 `apex-example` 作为聚合装配模块。档位与运行时环境 profile（`dev`/`it`/`prod`）是两套配置，不能互相替代。

### 1.2 发布压缩包

由 [release.sh](../../../scripts/release/release.sh) 生成：

```bash
source scripts/build/init-build-env.sh
# 版本号可省略（读取根 POM）；显式传入时必须与 POM 版本一致
./scripts/release/release.sh <basic|standard|enterprise> [版本号]
```

输出 `dist/apex-scaffold-<版本>-<档位>.zip` 及同名 `.sha256`，脚本内组装内容为：

| 内容 | 来源 | 说明 |
| --- | --- | --- |
| 八个服务 JAR | 各服务 `target/` | 网关 + 六个业务服务 + 查询聚合服务 |
| `LICENSE` / `LICENSE-COMMERCIAL.md` / `NOTICE` | 仓库根 | 双轨授权与第三方组件声明 |
| `README.md` / `CHANGELOG.md` / `CODE_OF_CONDUCT.md` / `CONTRIBUTING.md` / `SECURITY.md` | 仓库根 | 使用入口、变更记录、行为准则、贡献指南与漏洞报告渠道 |
| `.env.example` | 仓库根 | 环境变量模板；随包 `podman-compose.yml` 的首个操作即 `cp .env.example .env` |
| `docs/` | `docs/` 全目录 | 保留子目录结构，仅复制 Markdown 与图片（不复制测试证据 json/log/jfr 等） |
| `config/` | `config/`（排除 `private.key` 与真实环境变量文件） | 配置模板、监控、Nacos、Sentinel、Seata；`*.example` 模板保留，`office-platforms.env` 等真实环境变量文件打包时剔除 |
| `podman-compose.yml` / `podman-compose.infra.yml` / `Containerfile` | 仓库根 | 容器编排与镜像定义 |
| `k8s/` | 仓库根 | 基础部署、金丝雀、PDB、NetworkPolicy、metrics-server |
| `charts/` | 仓库根 | Helm chart `apex-scaffold`（默认、dev、prod 三套 values） |
| `scripts/build` / `scripts/deploy` / `scripts/lib` | `scripts/` | 构建与部署脚本及其公共函数库 |
| `tools/local-deployment.jar` | `apex-tools-deployment/target/` | Compose `security-key-check` 离线校验工具 |

**不含**：`apex-license-tools`、`scripts/release/license`、`config/license/private.key`、真实环境变量文件（`.env`、`config/office-platforms.env` 及其 `.bak` 等变体；模板指引把 `office-platforms.env.example` 复制到 `config/` 下，该文件已被 `.gitignore` 排除，git 不会提醒）、测试源码、构建中间产物。

---

## 2. 部署与运维资产

| 资产 | 路径 | 用途 |
| --- | --- | --- |
| 容器镜像定义 | [Containerfile](../../../Containerfile) | 单服务镜像，`SERVICE_MODULE` 选择目标 |
| 快速镜像 | [Containerfile.quick](../../../Containerfile.quick) | 本地快速构建，不入包 |
| 全栈编排 | [podman-compose.yml](../../../podman-compose.yml) | 网关、六个业务服务、聚合服务、三个可选运行模块与基础设施 |
| 基础设施编排 | [podman-compose.infra.yml](../../../podman-compose.infra.yml) | MySQL、Redis、Nacos、RocketMQ、监控与链路追踪组件 |
| Kubernetes 基础 | [k8s/deployment.yaml](../../../k8s/deployment.yaml) | Namespace、Secret、Deployment、Service、Ingress、HPA |
| Kubernetes 金丝雀 | [k8s/canary-deployment.yaml](../../../k8s/canary-deployment.yaml)、[k8s/canary-ingress.yaml](../../../k8s/canary-ingress.yaml) | 按权重/请求头导流 |
| Pod 中断预算 | [k8s/pod-disruption-budget.yaml](../../../k8s/pod-disruption-budget.yaml) | 节点维护保护 |
| 网络策略 | [k8s/network-policy.yaml](../../../k8s/network-policy.yaml) | 服务间访问收窄 |
| HPA 前置组件 | [k8s/metrics-server.yaml](../../../k8s/metrics-server.yaml) | 指标采集，HPA 必装 |
| Helm chart | [charts/apex-scaffold/](../../../charts/apex-scaffold/README.md) | 参数化部署：副本、镜像、资源、安全上下文与网络策略 |
| 环境变量模板 | [.env.example](../../../.env.example) | 变量名与默认值参考 |
| 监控资产 | [config/monitoring/](../../../config/monitoring/) | Prometheus 抓取、13 条基础告警 + 8 条能力 SLO 告警规则、Grafana 大盘 |
| Nacos 配置 | [config/nacos/](../../../config/nacos/) | 公共、数据源、网关配置 |
| Sentinel 规则 | [config/sentinel/](../../../config/sentinel/) | 流控与熔断规则 |
| Seata 配置 | [config/seata/](../../../config/seata/) | TC 服务端配置与库表脚本 |

---

## 3. 数据库迁移

迁移脚本是交付物的一部分，位置与版本见 [交付范围与基线](./delivery-scope.md) §4。交付时必须同时提供 MySQL 与 PostgreSQL 两套目录，且版本集合一致。

> 迁移脚本一经在目标环境执行即不可修改。交付后如需修正，只能追加新版本（详见 [变更与配置控制](./change-control.md)）。

---

## 4. 文档交付范围

| 类别 | 文档 | 交付必要性 |
| --- | --- | --- |
| 入口 | [README.md](../../../README.md)、[文档中心](../../README.md) | 必需 |
| 快速开始 | [quickstart.md](../../00-getting-started/quickstart.md) | 必需 |
| 部署 | [deployment.md](../../05-operations/deployment.md)、[Kubernetes 清单说明](../../../k8s/README.md)、[Helm chart 说明](../../../charts/apex-scaffold/README.md) | 必需 |
| 配置 | [configuration.md](../../05-operations/configuration.md) | 必需 |
| 开发规范 | [development-standards.md](../../04-development/development-standards.md) | 必需 |
| 接口清单 | [API_ROUTES.md](../../03-api/API_ROUTES.md) | 必需 |
| 运维 | [oncall-runbook.md](../../05-operations/oncall-runbook.md)、[microservice-hardening-guide.md](../../05-operations/microservice-hardening-guide.md) | 必需 |
| 安全 | [security-protections.md](../../05-operations/security-protections.md)、[SECURITY.md](../../../SECURITY.md) | 必需 |
| 授权 | [license-management.md](../../07-commercial/license-management.md) | 商业版必需 |
| 法律与社区 | `LICENSE`、`LICENSE-COMMERCIAL.md`、`NOTICE`、`CODE_OF_CONDUCT.md`、`CONTRIBUTING.md` | 必需 |
| 交付管理 | 本目录文档集 | 必需（内部与客户交接共用） |
| 内部过程文档 | `docs/tasks/`、`docs/records/`、`docs/reviews/`、`docs/reference/`、`docs/06-testing/`、`docs/08-project-management/periodic-reports/`、`docs/archive/legacy` | **不作为客户交付文档**；`release.sh` 仅按文件名排除 `COMMERCIAL_*`/`REFACTORING_*`/`*GAP_ANALYSIS*`，其余 Markdown 随包以保持跨目录链接可解析（现状见 [风险登记册](./risk-register.md) R-13） |

> `release.sh` 按 `docs/` 子目录结构复制 Markdown 与图片，当前**不按目录排除**内部过程文档。是否收窄打包范围属于交付范围决策，须先评估跨目录链接影响并更新本节。

---

## 5. 交付物完整性校验

交付前逐项核对，全部通过方可放行。以下 10 项已脚本化：

```bash
bash scripts/release/verify-distribution.sh dist/apex-scaffold-<版本>-<档位> [basic|standard|enterprise]
```

脚本只读扫描包目录，默认警告，`--strict` 有问题退出码 1；发布流水线在打包后对三档各执行一次。

| # | 校验项 | 方法 | 判定 |
| --- | --- | --- | --- |
| 1 | 八个服务 JAR 存在且唯一 | 每个标准服务在包内恰有一个发布 `*.jar`（排除 sources/javadoc/test-support） | 通过 / 不通过 |
| 2 | 档位标识正确 | 包内携带 `apex-build.properties` 的服务 JAR 中 `build.profile.id` 与构建命令一致，一个都读不到即不通过；脚本打印实际覆盖数量（当前覆盖面见下方说明） | 通过 / 不通过 |
| 3 | 私钥未打入 | `unzip -l <交付包> \| grep private.key` 无输出 | 通过 / 不通过 |
| 4 | 授权工具未打入 | 包内无 `apex-license-tools`、无 `scripts/release/license` | 通过 / 不通过 |
| 5 | 公钥存在 | 包内 `config/license/public.key` 存在 | 通过 / 不通过 |
| 6 | 迁移双库齐全 | 每个域 `mysql` 与 `postgresql` 版本集合一致；两侧都找不到 `V<版本>__<描述>.sql`、或同一方言内版本号重复，均判不通过 | 通过 / 不通过 |
| 7 | 文档可读 | 包内关键文档与门面文件存在（本脚本检查）；仓库内文档链接可解析由 `check-doc-links.sh` 单独执行（CI 的文档链接检查），本脚本不调用它 | 通过 / 不通过 |
| 8 | 校验和 | `.zip.sha256` 存在且与重算结果一致 | 已提供 / 未提供 |
| 9 | 无构建残渣 | 无 `consumer-*.pom`、`resume.properties`、`failsafe-summary.xml` | 通过 / 不通过 |
| 10 | 无真实凭据 | 无 `.env`、`*.env`（如 `config/office-platforms.env` 及 `.bak` 等变体）、私钥、证书、真实密码；`*.example` 模板与公钥除外 | 通过 / 不通过 |

> 校验 5 的历史基线问题（公钥被 `.gitignore` 的 `*.key` 规则排除、未纳入版本控制）已于 2026-11-05 修复，`.gitignore` 现含三处 `public.key` 例外，见 [风险登记册](./risk-register.md) R-03。
>
> 校验 2 的覆盖面（2026-12-05 实测）：`apex-build.properties` 目前只有 `apex-system` 模块携带，8 个服务 JAR 中只有 `apex-system-service` 读得到档位标识，其余 7 个不在该项校验范围内。补齐其余服务的档位自证见[任务大盘](../../tasks/project-tasks.md) BE-090。

---

## 6. 交付包命名与版本

| 项 | 约定 |
| --- | --- |
| 包名 | `apex-scaffold-<版本号>-<档位>.zip` |
| 版本号 | 与根 `pom.xml` 的 `<version>` 一致 |
| 档位 | `basic` / `standard` / `enterprise` |
| 校验文件 | `apex-scaffold-<版本号>-<档位>.zip.sha256` |

> [release.sh](../../../scripts/release/release.sh) 默认读取根 POM 版本；显式传入的版本必须与 POM 一致，否则脚本直接失败（见 [风险登记册](./risk-register.md) R-04）。校验文件 `.zip.sha256` 由 release.sh 打包阶段自动生成，随包分发。

---

**维护者**: Apex Team
**下次核对**: 发布脚本或交付物结构变更时
