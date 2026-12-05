# Apex Scaffold Helm Chart

把 `apex-scaffold` 的 Kubernetes 部署参数化：一个 chart 渲染 11 个服务的 Deployment、Service、HPA、PDB，以及 Namespace、ServiceAccount、Ingress、NetworkPolicy 与 metrics-server。

**边界**：chart 只做「部署参数化」，不承载业务配置。业务配置仍由各服务 `application-*.yml` + 环境变量 + Nacos 决定；chart 仅负责副本数、镜像 tag、资源、安全上下文与网络策略。原生清单的部署步骤、灰度放量与回滚见 [k8s/README.md](../../k8s/README.md)。

## 前置条件

| 项 | 要求 |
| --- | --- |
| Helm | 3.x（`helm lint` / `helm template`）；本机没有 helm 时可用 `bash scripts/governance/check-helm-chart.sh` 做静态校验，该脚本会明确标注语义渲染「未验证」 |
| 集群 | 可用的 kubeconfig；metrics-server 为 HPA 硬前置，chart 默认随装（`metricsServer.enabled`） |
| 镜像 | 服务镜像须已推送到 `image.registry` 下的 `<服务名>:<tag>`；`image.tag` **不允许为空或 `latest`**，`image.registry` 不允许为空，违反时渲染直接失败（见 `templates/_validate.tpl`） |
| Secret | 默认引用已存在的 Secret `apex-secrets`（`secret.create=false`），由 external-secrets、Vault 或流水线下发；键名为各服务配置引用的环境变量名，可参照仓库根的 [.env.example](../../.env.example) 与[配置说明](../../docs/05-operations/configuration.md) |
| Ingress | 启用 `ingress` 时集群须有对应的 IngressClass（默认 `nginx`）与 TLS Secret |

## 常用命令

以下命令从仓库根目录执行。

```bash
# 离线渲染检查（不需要集群）
helm template apex charts/apex-scaffold -f charts/apex-scaffold/values-prod.yaml
helm lint charts/apex-scaffold

# 无 helm 二进制时的静态校验（Chart.yaml 必备字段、values 可解析、tag 与 registry 约束、
# 模板引用的顶层键存在、k8s/ 原生清单无 :latest）
bash scripts/governance/check-helm-chart.sh

# 安装（生产：tag 用 Git SHA 或语义化版本，由流水线注入）
helm install apex charts/apex-scaffold -n apex-scaffold --create-namespace \
  -f charts/apex-scaffold/values-prod.yaml --set image.tag=<git-sha>

# 升级与回滚
helm upgrade apex charts/apex-scaffold -n apex-scaffold \
  -f charts/apex-scaffold/values-prod.yaml --set image.tag=<git-sha>
helm history apex -n apex-scaffold
helm rollback apex <revision> -n apex-scaffold

# 真实集群校验：对渲染产物做服务端 dry-run（集群不可达时输出「未验证」）
bash scripts/governance/check-k8s-cluster.sh --dry-run-only
```

## Values 文件

| 文件 | 用途 |
| --- | --- |
| `values.yaml` | 默认值：11 个服务全部启用，HPA / PDB / NetworkPolicy / Ingress / metrics-server 开启 |
| `values-dev.yaml` | 本地调试覆盖：11 个服务逐个单副本（`services.<名称>.replicas: 1`），关闭 HPA / PDB / NetworkPolicy / Ingress，独立命名空间 `apex-scaffold-dev` |
| `values-prod.yaml` | 生产覆盖：HPA / PDB / NetworkPolicy / Ingress 全开，镜像 tag 由流水线以 `--set image.tag=<git-sha>` 注入 |

> 环境文件只写**需要覆盖的键**。Helm 对 map 逐键递归深合并：只写 `services.<名称>.replicas` 时，`values.yaml` 中该服务的 `port` / `managementPort` / `resources` 仍然保留（`values-dev.yaml` 就是这么做的）；list 类型的子键（如 `services.<名称>.env`）会整体替换，覆盖时须写全。临时调整副本可直接 `--set services.<名称>.replicas=<n>`。

## 参数

顶层键（共 15 个，`check-helm-chart.sh` 会校验模板引用的顶层键均在 `values.yaml` 中存在）：

| 键 | 说明 | 默认值 |
| --- | --- | --- |
| `nameOverride` | 资源名前缀覆盖 | `""`（资源名直接取服务名） |
| `namespace` | 部署命名空间 | `apex-scaffold` |
| `namespaceCreate` | 是否由 chart 创建 Namespace（带 Pod Security 标签） | `true` |
| `image.registry` / `image.tag` / `image.pullPolicy` | 全局镜像仓库、标签、拉取策略 | `docker.io/apexscaffold` / `"1.3.1"` / `IfNotPresent` |
| `imagePullSecrets` | 私有仓库拉取凭证 | `[]` |
| `secret.name` / `secret.create` | 引用的 Secret 名称；`secret.create` 目前**没有模板消费**（chart 从不创建 Secret，`templates/infra.yaml` 只引用 `secret.name`），保留该键仅为未来扩展与 values 兼容 | `apex-secrets` / `false` |
| `serviceAccount.name` / `serviceAccount.create` | 工作负载 ServiceAccount（不自动挂载 token） | `apex-workload` / `true` |
| `podSecurityContext` | Pod 级安全上下文 | 非 root，UID/GID `10001`，`RuntimeDefault` seccomp |
| `containerSecurityContext` | 容器级安全上下文 | 禁止提权，丢弃全部 capabilities |
| `services` | 服务清单，见下表 | 11 个服务 |
| `ingress` | 统一入口（后端为 `apex-gateway`） | 启用，`nginx`，`apex-scaffold.example.com` |
| `autoscaling` | HPA：`minReplicas`、`maxReplicas`、`targetCPUUtilizationPercentage`、`behavior` | 2–10 副本，CPU 70% |
| `podDisruptionBudget` | `enabled`、`minAvailable` | 启用，`1` |
| `networkPolicy` | 默认拒绝 + 工作负载互通 + DNS/中间件 egress 白名单 | 启用 |
| `metricsServer` | 随 chart 渲染 metrics-server（部署到 `kube-system`） | 启用，`v0.7.2` |

`services.<名称>` 的子键：

| 子键 | 说明 |
| --- | --- |
| `enabled` | 是否渲染该服务；可选模块（任务代理、脱敏、知识库）可按需关闭 |
| `port` | 业务端口（容器端口与 Service 端口） |
| `managementPort` | 管理端口；设置后探针改走该端口 |
| `replicas` | 副本数；`autoscaling.enabled=true` 时由 HPA 接管，不渲染该字段 |
| `env` | 额外环境变量（追加在 `envFrom` 的 Secret 之后） |
| `resources` | 资源请求与限制 |

默认启用的服务与端口：

| 服务 | 业务端口 | 管理端口 |
| --- | --- | --- |
| `apex-gateway` | 8080 | — |
| `apex-auth-service` | 8081 | — |
| `apex-system-service` | 8082 | 8083 |
| `apex-workflow-service` | 8093 | — |
| `apex-office-service` | 8084 | — |
| `apex-file-service` | 8085 | — |
| `apex-integration-service` | 8094 | 8097 |
| `apex-aggregation-service` | 8098 | — |
| `apex-job-service`（可选） | 8095 | — |
| `apex-masking-service`（可选） | 8096 | — |
| `apex-knowledge-service`（可选） | 8100 | — |

## 模板文件

| 文件 | 渲染内容 |
| --- | --- |
| `templates/_validate.tpl` | 渲染前的 values 约束校验：拒绝空或 `latest` 的 `image.tag`、空的 `image.registry` |
| `templates/deployment.yaml` | 按 `services` 逐个渲染 Deployment（三类探针、滚动更新 `maxUnavailable: 0`、`/app/logs` emptyDir）与 ClusterIP Service；按开关渲染 HPA、PDB |
| `templates/infra.yaml` | Namespace、ServiceAccount、Ingress、NetworkPolicy |
| `templates/metrics-server.yaml` | metrics-server（与 `k8s/metrics-server.yaml` 同源，改动需两侧同步） |

## 验证边界

静态校验与渲染检查不等于集群验收。真实集群的探针、securityContext、PDB 与滚动更新需要在目标环境实测；历史实测记录与覆盖范围见[治理脚本说明](../../scripts/governance/README.md)中 `check-k8s-cluster.sh` 一节。
