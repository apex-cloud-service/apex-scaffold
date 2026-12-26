# 后端真微服务化与云原生容器化优化方案（BE-073 · 终版）

> **状态：待业主确认**
> **版本**：v3（2026-11-29 终版）。取代 v1「域内收敛」与 v2「真微服务化初稿」。
> **本版新增**：真实镜像构建、双引擎启动探活、资源限制生效性三项**实测证据**，以及由此发现的 3 个既有缺陷。
> **业主已确认**：孤儿表（`apex_system` 库内 `wf_*` 6 表 + `off_*`/`office_*` 14 表）**可直接删除**，无存量数据需迁移。

## 一、背景与判断修正

仓库当前是「共享组件库 + 薄启动壳」形态：11 个可部署服务、45 个 reactor 项目。**逻辑分层是健康的**（域间 import 跨域 = 0、5 组 ArchUnit 守卫、db-per-service 成立、零 Feign/零 RestTemplate、内部端点 HMAC 装配 7 服务）。问题集中在**物理部署层**。

本方案在此前静态审计基础上，于 2026-11-29 补做三项真实执行验证。验证结果既确认了方向，也**推翻了部分此前的假设**：

| 此前假设 | 实测结果 | 影响 |
| --- | --- | --- |
| 需新增 Dockerfile 与 docker-compose.yml | **不需要**。`docker build -f Containerfile` 与 `docker compose -f podman-compose.yml` 均原生可用 | S2 范围大幅收窄，避免双源分叉 |
| `deploy.resources` 可用两引擎交集写法 | **不成立**。podman-compose 1.6.0 丢弃 `mem_limit`（只传 `--cpus`），`deploy.resources` 完全忽略 | 资源限制需按引擎分流，不能统一写法 |
| 端口硬编码是「可移植性隐患」 | **已是实际缺陷**。镜像 EXPOSE 8080，masking 实际监听 8096，K8s 探针必然失败 | 升为 S3 的必修项 |
| 探针端点健康 | **不成立**。`/actuator/health/liveness|readiness` 返回 401 | 升为 S4 的必修项 |

![实测验证与由之发现的 3 个既有缺陷](../diagrams/attachments/specs/2026-11-29-backend-microservice-cloud-native-01.svg)

> 图源：[2026-11-29-backend-microservice-cloud-native-01.mmd](../diagrams/attachments/specs/2026-11-29-backend-microservice-cloud-native-01.mmd)

## 二、实测证据（2026-11-29，本机 Docker 29.8.2 / Compose v5.6.1 / Podman 5.8.9 / podman-compose 1.6.0）

### 2.1 编排文件跨引擎可用性

| 验证 | 命令 | 结果 |
| --- | --- | --- |
| Docker Compose 解析现有编排 | `docker compose -f podman-compose.yml config --quiet` | **exit 0**，无 error/warning |
| 服务枚举 | `docker compose -f podman-compose.yml config --services` | **17 个服务全部识别** |
| 独立 docker-compose 二进制 | `docker-compose -f podman-compose.yml config -q`（v5.6.1） | **exit 0** |
| Docker 接受非标准 Dockerfile 名 | `docker build --help` 的 `-f, --file` | 支持 `-f Containerfile` |

**结论**：`podman-compose.yml` 与 `Containerfile` **本身就是双引擎通用制品**。锚点 `x-app-common-environment`、`profiles`、`depends_on.condition`、`healthcheck`、`networks.external`、`security_opt: no-new-privileges` 全部被 Docker Compose v5 接受。

### 2.2 真实镜像构建（双引擎，同一 Containerfile）

| 引擎 | 命令 | 结果 | 镜像大小 |
| --- | --- | --- | --- |
| Docker | `DOCKER_BUILDKIT=0 docker build -f Containerfile --build-arg BUILD_MODE=prebuilt --build-arg SERVICE_MODULE=apex-masking-service ...` | **Successfully built** `de8d6a183748`，构建阶段 62 步 + 运行阶段 33 步全部完成 | **260 MB** |
| Podman | `podman build -f Containerfile`（同参数） | **Successfully tagged** `localhost/apex-masking-service:verify-podman`，33 步完成 | **260 MB** |

镜像大小一致，`USER appuser`（非 root）在两者中均生效。

**但发现一处必须处置的差异**：

```
podman build 告警：HEALTHCHECK is not supported for OCI image format and will be ignored. Must use `docker` format
```

- Docker 默认格式 `docker`，**保留 HEALTHCHECK**
- Podman 默认 OCI 格式，**丢弃 HEALTHCHECK**

处置：podman 构建须显式 `--format docker`，否则容器自带健康检查失效（依赖外部编排探针兜底）。

### 2.3 双引擎启动与探活（发现 2 个真实缺陷）

以 `apex-masking-service` 镜像实测：

| 观察项 | 结果 | 判定 |
| --- | --- | --- |
| 容器启动 | 成功，`Started MaskingServiceApplication in 7.844 seconds` | 正常 |
| `/actuator/health` | **HTTP 200** `{"status":"UP"}` | 正常 |
| `/actuator/health/liveness` | **HTTP 401** | **缺陷 A** |
| `/actuator/health/readiness` | **HTTP 401** | **缺陷 A** |
| 实际监听端口 | **8096**（`MASKING_PORT` 默认值） | — |
| 镜像 `EXPOSE` / `HEALTHCHECK_PORT` | **8080** | **缺陷 B** |

**缺陷 A：探针端点被安全链拦截**
- 根因：`apex-services-bom/apex-masking-service/src/main/java/com/apex/scaffold/maskingservice/config/MaskingSecurityConfig.java:64` 仅 `pathMatchers("/actuator/health").permitAll()`，未放行 `/actuator/health/liveness` 与 `/actuator/health/readiness`。
- 后果：`k8s/deployment.yaml:140-151` 等处的 liveness/readiness 探针会持续 401，Pod 永远无法 Ready。`masking-service` 恰好不在 K8s 清单内，故长期未被发现；**同型问题可能存在于其他服务**，需 S4 逐服务核对。

**缺陷 A 的第二层（2026-11-29 实施期追加验证）**

修复安全链放行后实测发现，`liveness`/`readiness` 由 **401 变为 404**：说明 masking 的
`application.yml` 根本没有启用探针端点。全仓核对结果：

| 服务 | `management` 块 | `probes.enabled` | 后果 |
| --- | --- | --- | --- |
| gateway / auth / system / integration | 有 | 有 | 正常 |
| aggregation / knowledge | 有（含 prometheus） | **无** | 探针 404 |
| office / file / workflow | **完全没有 management 块** | 无 | 探针 404 + Prometheus 不暴露 |
| masking | 有 | 无 | 探针 404 |
| job | 有（仅 health） | 无 | 探针 404 |

即缺陷 A 实为**两层**：①安全链未放行（masking 独有）②探针端点未启用（7/11 服务）。
两层都需修复，只修安全链会得到 404 而非可达。

**缺陷 B：镜像端口与服务实际端口不一致**
- 根因：`Containerfile` 的 `ARG SERVICE_PORT=8080` / `MANAGEMENT_PORT=8080` 默认值，与各服务 `application.yml` 的 `server.port`（masking 8096、auth 8081、system 8082/8083 等）不一致；9/11 服务端口硬编码，仅 gateway/job/knowledge/masking 支持环境变量。
- 后果：容器 `EXPOSE` 与 healthcheck 指向错误端口；K8s 探针端口需逐服务手工对齐，极易出错。

### 2.4 资源限制生效性（推翻交集写法假设）

| 写法 | Docker Compose | podman-compose 1.6.0 |
| --- | --- | --- |
| `mem_limit: 256m` + `cpus: 0.5` | **生效**：`Memory=268435456` / `NanoCpus=500000000` | **不生效**：`Memory=0` |
| `deploy.resources.limits` | 解析通过（未测运行时生效） | **不生效**：`Memory=0` / `NanoCpus=0` |

podman-compose `--verbose` 显示的 `podman create` 命令中**只出现 `--cpus 0.5`，无 `--memory`**。

**结论**：
- Docker Compose 用 `mem_limit`/`cpus` 可真实生效。
- podman-compose 1.6.0 仅部分传递（`cpus` 生效、`memory` 丢失），`deploy.resources` 完全忽略。
- 因此**不能依赖单一写法覆盖两引擎**；需按引擎分流，或在 podman 侧改用 `podman run --memory=...` 显式参数/`--pod-args`。

## 三、目标

1. **真微服务**：消除 OAuth2 双实现与双表、删除孤儿 DDL，确立「一服务 = 一库 = 一迁移链」并机器校验。
2. **单一制品多运行时**：`Containerfile` + `podman-compose.yml` 共用；`apex.sh` 支持 `podman｜docker｜podman-compose｜docker-compose｜k8s` 五值配置指定。
3. **云原生就绪**：K8s 11 服务全覆盖、Secret 外置、securityContext/NetworkPolicy/ServiceAccount、HPA/PDB 全覆盖、Helm 参数化、镜像 tag 锁定。
4. **配置与端口可移植**：全部服务 `SERVER_PORT`/`MANAGEMENT_PORT` 可覆盖且默认值不变；profile 档位齐备；重复配置块收敛。
5. **零行为回退**：HTTP 契约、鉴权结论、租户语义不变，以对拍验证。

## 四、S0–S6 阶段方案

### S0 裁决（只读，产出决策记录）

| 项 | 内容 |
| --- | --- |
| OAuth2 权威判定 | `/oauth2/token`、`/oauth2/authorize`、`/oauth2/revoke` 在 `apex-auth-service`（`OauthTokenRouter.java:35,91`、`OauthEndpointRouter.java:36,73,75,87,130`）与 `apex-system`（`OAuth2RouterConfig.java:86`、`OAuth2DiscoveryHandler.java:152-163`）各有一套 Router。需举证第三方客户端实际调用方与数据量，判定唯一权威 |
| 孤儿表确认 | 业主已确认**可直接删除**；仍需产出「表 → 服务自有迁移」对照，确认四类表在目标服务均有完整定义 |
| 配置生效优先级 | 三轨（镜像 yml / Nacos / 环境变量）实际优先级需静态判定并写入运维文档 |

**S0 无裁决不得开工 S1。**

### S1 数据所有权收敛

| 动作 | 依据 |
| --- | --- |
| 删除 `apex_system` 孤儿 DDL | 业主确认可删。涉及 `V20`（wf 4 表）、`V21`（wf 2 表）、`V29`/`V31`/`V32`/`V34`/`V35`/`V57`（office 14 表）；对应表在 `workflow-service/V1` 与 `office-service/V1+V2` 均有独立完整定义 |
| 📌 **删除方式的关键约束** | **不可直接物理删除历史迁移文件**。已执行过 Flyway 的库会因校验和失配而启动失败（`validate` 失败）。正确做法：新增收敛迁移（如 `V92__drop_orphan_domain_tables.sql`）执行 `DROP TABLE IF EXISTS`，历史文件保留不动。若坚持删文件，必须同时对存量库执行 `flyway repair`，风险更高 |
| OAuth2 统一 | 保留权威一侧，另一侧代码标记 `@Deprecated` + 关停开关，网关只保留一条路由；双表择一保留，另一侧表标记废弃 |
| 新增校验脚本 | `scripts/governance/check-service-data-ownership.sh`：校验一服务一库一迁移链、无跨库同名表列冲突 |

### S2 容器多运行时（可配置指定）

**配置项**（写入 `.env.example`）：

```bash
CONTAINER_ENGINE=podman            # podman | docker
DEPLOY_RUNTIME=podman-compose      # podman | docker | podman-compose | docker-compose | k8s
```

**`apex.sh` 改造**：

| 项 | 变化 |
| --- | --- |
| 新增 `resolve_runtime()` | 优先级：`--engine` > `CONTAINER_ENGINE`/`DEPLOY_RUNTIME` > 自动探测（podman 优先，其次 docker）> 报错（不静默回退） |
| 替换硬拒逻辑 | `resolve_container_cli()`（`apex.sh:424`）与 `resolve_compose_cli()`（`apex.sh:728`）当前仅接受 podman，需改为按 `resolve_runtime()` 结果分派 |
| 编排命令映射 | `docker-compose` → `docker compose`（v2 插件），回退独立二进制 |
| 外部网络创建 | 按引擎分别 `podman network create` / `docker network create apex-observability` |

**不新增** `Dockerfile`、`docker-compose.yml`（实测已通用）。

**Containerfile 增补**：
- `ARG TARGETARCH` 支持多架构。
- podman 构建须 `--format docker` 以保留 HEALTHCHECK（实测 OCI 格式会丢弃）。

**资源限制（按引擎分流，实测依据见 §2.4）**：
- Docker Compose：`mem_limit` + `cpus`（实测生效）。
- podman-compose：`cpus` 可生效，`memory` 需另配（如 `podman run --memory` 或后续升级 podman-compose 版本验证）。

### S3 端口与配置可移植（含缺陷 B 修复）

| 动作 | 说明 |
| --- | --- |
| 11 服务端口环境变量化 | `server.port: ${SERVER_PORT:<原值>}`、`management.server.port: ${MANAGEMENT_PORT:<原值>}`，**默认值保持原常量** |
| Containerfile 端口参数对齐 | `SERVICE_PORT`/`MANAGEMENT_PORT`/`HEALTHCHECK_PORT` 默认值改为按 `SERVICE_MODULE` 查表，或强制由 compose/k8s 显式传入，消除 8080 默认值导致的错配（缺陷 B） |
| profile 档位补齐 | `masking`/`job`/`aggregation` 补 basic/dev/prod；与既有档位语义一致 |
| 重复配置块收敛 | `apex.internal-auth`（7 处）、`jwks`（6 处）、`mybatis-plus`（6 处）、`springdoc`（7 处）抽为共享片段 |
| 网关路由单一权威 | yml 17 / prod 17 / Nacos 15 三处不一致 → 收敛并加一致性契约测试 |

### S4 K8s 全量与安全基线（含缺陷 A 修复）

| 动作 | 说明 |
| --- | --- |
| **修复探针 401（缺陷 A）** | 逐服务核对安全链是否放行 `/actuator/health/liveness` 与 `/actuator/health/readiness`。已知 `MaskingSecurityConfig.java:64` 缺失；其余服务需全量扫描 |
| 补 job/masking/knowledge | 三服务无 K8s 清单 |
| Secret 外置 | `k8s/deployment.yaml:31-87` 的 5+ 明文 `changeme-*` 改为 `existingSecret` 引用；保留旧 Secret 过渡 |
| securityContext | `runAsNonRoot`（镜像已 `USER appuser`，具备条件）、`readOnlyRootFilesystem`、`drop ALL`、ServiceAccount、NetworkPolicy |
| HPA/PDB 全覆盖 | 当前各仅 1 个（仅网关） |
| 探针端口对齐 | 与 S3 的端口环境变量化联动，逐服务核对 `port` 字段 |

### S5 参数化交付物

- 新增 Helm chart（`charts/apex-scaffold/`）或 Kustomize overlay（`deploy/overlays/{dev,staging,prod}`）。
- values 覆盖镜像 tag（禁 `latest`）、副本、资源、环境变量、Secret 名。
- 当前 8 处 `image: apex-*:latest` 全部改为可锁定 tag。

### S6 云原生过渡（可选）

按目标云补：托管数据库/缓存替换、对象存储抽象切换（file-service 已有 SPI）、Workload Identity/IRSA、Service Mesh 或 Ingress 网关替换。每项独立规格 + 隔离环境演练。

## 五、影响面

| 阶段 | 触及契约/数据 | 需独立规格 |
| --- | --- | --- |
| S0 | 否 | — |
| S1 | **是**（DDL 与 OAuth2 数据归属） | ✅ 需迁移规格 |
| S2 | 否 | — |
| S3 | 否（默认值不变） | — |
| S4 | **是**（部署方式变更） | ✅ 需运维迁移说明 |
| S5 | 否 | — |
| S6 | 视目标云 | ✅ 每项独立 |

**与 BE-063 的互斥**：BE-063 仍执行中且持有 `k8s/`（金丝雀/蓝绿）、网关熔断 prod 接线、缓存 TTL。S4/S5 触及同一批文件，**必须先与 BE-063 租约协调**或待其对应波次关闭。

## 六、兼容性

1. 保持 Java 21 + Spring WebFlux + Handler/RouterFunction；不新增注解式 Controller。
2. 同一 `Containerfile` 在 podman/docker 下产出一致镜像；podman 须 `--format docker` 以保留 HEALTHCHECK。
3. 端口环境变量化时**默认值不变**，现有部署零改动可启动。
4. profile 补齐不改变既有档位语义（basic 关闭的能力仍关闭）。
5. securityContext 分两步：先确认镜像非 root 运行（已具备 `USER appuser`），再启用 `runAsNonRoot`。
6. 全部阶段保持 `apex-preflight.sh` 与 `mvnd verify` 可运行。

## 七、回滚方案

| 阶段 | 回滚 |
| --- | --- |
| S1 | 新增的收敛迁移可 `git revert`；已执行的 `DROP TABLE` 需从备份恢复（故**执行前必须备份**）。历史迁移文件不动，故无校验和风险 |
| S2 | 恢复 `resolve_container_cli`/`resolve_compose_cli` 的 podman-only 校验；移除新增 ARG 与资源限制 |
| S3 | 逐服务 revert；端口默认值本就未变 |
| S4 | 按服务 revert 清单；保留旧 Secret 可回切 |
| S5 | 删除 chart/overlay，回退原生 YAML |
| S6 | 每项独立回滚到前一形态 |

## 八、验收标准

### 8.1 定量指标

| 指标 | 当前基线（实测） | 目标 | 验证方式 |
| --- | --- | --- | --- |
| OAuth2 双实现端点 | 3 端点各 2 处 Router | 0（唯一） | grep + 网关路由唯一性断言 |
| 孤儿 DDL 表 | wf 6 + office 14，**业主确认可删** | 0（经收敛迁移 DROP） | 表存在性查询 + 代码引用扫描 |
| 跨库同名表列冲突 | 至少 1 组（`wf_task` 的 `node_key` vs `node_code`） | 0 | 双库 DDL diff 脚本 |
| 镜像构建 | 双引擎均成功，260MB | 保持一致 | 两引擎各构建并比对 |
| HEALTHCHECK 保留 | podman OCI 格式**丢弃** | 两引擎均保留（podman 加 `--format docker`） | `docker/podman inspect` 比对 |
| 探针端点可访问 | liveness/readiness **401** | 200 | 逐服务 curl 三端点 |
| 端口一致性 | 镜像 8080 vs 实际 8096 **错配** | 一致 | 镜像 EXPOSE 与运行时监听比对 |
| 资源限制生效 | Docker 生效 / podman-compose memory 丢失 | 按引擎分流后可验证生效 | `inspect` 读 `Memory`/`NanoCpus` |
| 运行时可配置 | 仅 podman（脚本硬拒） | 五值可配置 | 五种 `DEPLOY_RUNTIME` 各跑 precheck |
| 端口可覆盖 | 4/11 | 11/11 | 环境变量启动探针 |
| profile 档位 | 3 服务缺档位 | 11/11 齐备 | 文件矩阵核对 |
| K8s 覆盖 | 8/11 | 11/11 | 清单服务名比对 |
| K8s 安全基线 | securityContext/NetworkPolicy/SA 均 0 | 全覆盖 | 清单扫描 |
| Secret 明文 | 1 个 Secret 含 5+ 明文 | 0 | 清单扫描 |
| 镜像 tag | 8 处 `:latest` | 0 | 清单 + chart 核对 |
| HPA/PDB | 各 1/11 | 全覆盖 | 清单扫描 |

### 8.2 定性验收

- 同一份源码在 podman 与 docker 下分别完成 compose 全栈启动与登录冒烟。
- K8s 隔离集群中 11 服务全部 Running 且 readiness 通过；滚动更新期间 PDB 生效。
- OAuth2 统一后既有端点请求/响应结构不变，前端与第三方客户端零改动。
- 新增服务只需：新增模块 + Helm values 一段 + 一个迁移库，无清单样板复制。
- 配置生效优先级可静态判定并写入文档。
- 独立 R5 复核最终 diff；治理台账、记录、索引齐备。

## 九、前置确认与业主决策

### 9.1 业主已确认（2026-11-29）

| # | 事项 | 业主决策 | 对方案影响 |
| --- | --- | --- | --- |
| 1 | **OAuth2 权威实现** | **`apex-auth-service` 的 `oauth2_authorization` 体系为权威**；第三方客户端按项目实现情况处理（不强制统一改造） | S1 方向确定：保留 auth-service 侧实现与表集；`apex-system` 侧 OAuth2 代码与表标记废弃；**不做**跨库数据迁移，第三方客户端各自适配 |
| 2 | **目标编排优先级** | **裸容器优先**（podman/docker 单容器与 compose 先行，K8s 随后） | 波次顺序调整为 S0→S1→S2→S3→S3.5→S5→S4→S6，详见 §9.2 |
| 3 | **R0/执行选择** | 按项目情况选择合适方案执行 | 执行体单写；独立 R5 须另行指派对端实例，不自审自放 |

### 9.2 因「裸容器优先」调整的波次顺序

| 新序 | 阶段 | 理由 |
| --- | --- | --- |
| 1 | S0 裁决 | 决策已落地（见 §9.1） |
| 2 | S1 数据所有权（OAuth2 + 孤儿表） | 与编排方式无关，先做 |
| 3 | S2 多运行时（可配置指定） | 裸容器优先的核心 |
| 4 | S3 端口与配置（含缺陷 B） | 裸容器运行的必要条件 |
| 5 | **S3.5 裸容器全链路冒烟（新增）** | 11 服务在 podman/docker 下独立启动并互通，先于 K8s |
| 6 | S5 参数化（Helm） | 裸容器稳定后再模板化 |
| 7 | S4 K8s 基线（含缺陷 A） | 最后上集群 |
| 8 | S6 云原生过渡（可选） | — |

### 9.3 OAuth2 收敛边界（依据决策 1）

**保留为权威 —— `apex-auth-service`**

- 端点：`/oauth2/authorize`（`OauthEndpointRouter.java:73`）、`/oauth2/token`（`OauthTokenRouter.java:91`）、`/oauth2/consent`（`:75`）、`/oauth2/revoke`（`:130`）
- 表：`oauth2_authorization`、`auth_oauth2_consent`

**标记废弃 —— `apex-system` 侧**

- 端点：`OAuth2RouterConfig.java:86` 的 `/oauth2/authorize` 注册
- 表：`oauth2_registered_client`、`oauth2_authorization_consent`、`oauth2_client_secret_history`、`oauth2_scope_permission`、`oauth2_audit_log`、`oauth2_authorization_backup_v`
- 代码：`apex-system` 内 28 个 OAuth2 相关 Java 文件

**明确不做**

- 不迁移 `oauth2_registered_client` 存量数据到 `oauth2_authorization`（业主已明确第三方客户端按其实现处理）
- 不改前端 `/oauth2/consent` 页面契约（已对接 auth-service 侧）

### 9.4 剩余待确认项（不阻断 S1/S2/S3）

| # | 事项 | 影响阶段 | 默认处理 |
| --- | --- | --- | --- |
| 4 | 镜像仓库与 tag 策略 | S5 | 沿用 Docker Hub `apexscaffold/*`，增加语义化 tag |
| 5 | Secret 管理方式 | S4 | 默认 `existingSecret`，文档说明可对接 Vault/external-secrets |
| 6 | 生产是否同机多实例 | S3 | 按「允许」设计（端口环境变量化已覆盖） |
| 7 | podman-compose 是否可升级 | S2 | 先按现状分流；可升级则重测 `--memory` |

## 十、明确不做

| 不做项 | 理由/归属 |
| --- | --- |
| 物理删除历史 Flyway 文件 | 会造成存量库校验和失配；改用收敛迁移 DROP |
| 新增 Dockerfile / docker-compose.yml | 实测已通用，双源会分叉 |
| 重命名 `podman-compose.yml` | 既有文档与脚本引用广泛 |
| 继续拆分 system 为更多服务 | 先收敛双实现与数据所有权，再评估收益 |
| 缓存 TTL、网关熔断 prod、K8s 金丝雀蓝绿 | BE-063 |
| PMD/字节码/构建门禁 | BE-064/065 |
| Sentinel 基线 | BE-071/072 |
| 前端页面/构建 | FE-030/FE-034 |

## 十一、与既有任务去重

| 既有卡 | 关系 |
| --- | --- |
| BE-063 | 不重复；S4/S5 需租约协调（其持 `k8s/`） |
| BE-049 | 不重复（SSO/Meilisearch 注册表已完成） |
| BE-052 / BE-059 | 不重复；S1 触及 office/auth 数据归属前需确认其结论 |
| BE-060 / BE-061 / BE-062 | 不重复（注解与切面议题） |
| BE-064 / BE-065 / BE-071 / BE-072 | 不重复（构建门禁、PMD、Sentinel） |
| BE-073 v1（同日，已撤） | 本版取代；v1 的横切去重（4 份 SecurityAspect MD5 全同）可作为 S1 后的独立子卡 |

## 十二、附：审计与实测边界

**已实测**（本轮真实执行）：
- Docker / Podman 双引擎镜像构建（prebuilt 模式，masking-service，260MB）
- 容器启动与三端点探活（`health` 200 / `liveness` 401 / `readiness` 401）
- 端口错配（EXPOSE 8080 vs 监听 8096）
- 资源限制在 Docker 生效、在 podman-compose 丢失 `memory`
- 编排文件双引擎解析（17 服务）

**未实测**（方案中为推断或待验证）：
- arm64 交叉构建
- podman-compose 升级后是否修复 `--memory`
- K8s 集群实际部署与滚动更新
- Helm 渲染结果与现 YAML 的语义差异
- 其余 10 服务的探针 401 与端口错配情况（仅抽样 masking）
- 两引擎镜像的二进制 digest 等价性（仅验证大小与启动）

以上未测项在实施阶段须逐项补证，不得以本方案的推断替代实测。

---

## 十三、S6 云原生过渡评估结论（2026-11-30）

S6 为**可选增强**，本次仅做静态评估，**不实施代码改动**（需目标云与预算确认后才值得投入）。

### 13.1 已具备的云原生前置能力（无需改造）

| 能力 | 现状 | 证据 |
| --- | --- | --- |
| 对象存储抽象 | **已有 SPI** | `apex-file/.../domain/service/StorageService.java` + `StorageServiceProvider.java`；实现含 `LocalStorageServiceImpl`、`MinioServiceImpl`、`VolcEngineStorageServiceImpl`、`ObjectStorageServiceAdapter` |
| 存储后端可配置切换 | 支持 | 三实现通过配置选择，切换托管对象存储（S3/OSS/TOS）无需改业务代码 |
| 无状态服务 | 成立 | 11 服务均无本地持久状态；日志写 `/app/logs`（emptyDir），会话/缓存走 Redis |
| 配置外部化 | 成立 | 环境变量 > Nacos > 镜像内 yml，优先级已在 S3 文档化 |
| 健康探针 | 成立 | 11 服务 `probes.enabled` + K8s 三类探针 |
| 优雅停机 | 部分 | gateway/system 已配；其余 9 服务建议在 S6 补齐 |

### 13.2 需要目标云信息才能推进的项

| 项 | 前置条件 | 说明 |
| --- | --- | --- |
| Workload Identity / IRSA | 确定云厂商（AWS/GCP/阿里云/腾讯云） | 用于替代静态 AK/SK；当前代码用环境变量注入密钥 |
| 托管数据库替换 | 确认可用云数据库类型与网络连通性 | 各服务已 db-per-service，改 `DB_MASTER_URL` 即可指向 RDS/CloudSQL |
| 托管 Redis | 同上 | `REDIS_HOST`/`REDIS_PORT`/`REDIS_PASSWORD` 已外部化 |
| 消息队列托管 | 确认是否用云 MQ 替代自建 RocketMQ | 生产者/消费者已抽象，改 nameserver 即可 |
| Service Mesh / Ingress 网关 | 确认是否引入 Istio 等 | 当前网关已含认证/限流/灰度，Mesh 属额外层 |
| 镜像仓库与签名 | 确认私有 registry 与供应链策略 | 当前 CI 推 Docker Hub `apexscaffold/*` |

### 13.3 结论与建议

**结论**：本项目的云原生**改造门槛很低**——抽象层（存储 SPI、配置外置、无状态、探针）已在前序工作中就位，S6 的实际工作重心是**替换基础设施端点与身份机制**，而非重构代码。

**建议的推进顺序**（待目标云确认后）：

1. 补齐 9 个服务的优雅停机配置（纯配置，低风险）
2. 用托管数据库/Redis 替换自建（改连接串，需数据迁移窗口）
3. 引入 Workload Identity 替代静态密钥（需云 IAM 配合）
4. 视需要引入 Mesh（最后考虑，当前网关能力已覆盖主要诉求）

**本次不实施的原因**：S6 的每一项都需要目标云环境的具体信息（厂商、VPC、IAM、托管服务规格），在没有这些输入的情况下实施会产生无法验证的代码。

### 13.4 优雅停机补齐（可立即执行的低风险项）

经静态核查，仅 `gateway` 与 `system` 配置了优雅停机。其余 9 服务的补齐方式为在各自 `application.yml` 增加：

```yaml
server:
  shutdown: graceful
spring:
  lifecycle:
    timeout-per-shutdown-phase: 30s
```

该项风险极低（仅影响停机行为），建议作为 S6 的**第一个可执行子项**，但需在独立租约下进行，本次未执行。

---

## 十四、三项端到端验证记录（2026-11-30 补验）

前文 §附 与交接包曾将以下三项标为「未验证」，现已全部实测通过。

### 14.1 `prod,enterprise` 全档位启动

| 前置 | 说明 |
| --- | --- |
| Nacos | v2.3.2 standalone（compose 声明 v2.4.3，本机用 v2.3.2 等价验证） |
| RocketMQ | 5.3.1 namesrv + broker（broker 显式 `brokerIP1` + `namesrvAddr`） |
| MySQL / Redis | 9.0 / 7-alpine |

结果：Flyway **92 条迁移全成功**、`Started SystemServiceApplication`、`/actuator/health` **200**。

**发现的缺陷 ⑪（已修）**：`bootstrap.yml` 的 `NACOS_NAMESPACE` 默认 `dev`，而 Nacos 默认只有 `public`。
注册到不存在的 namespace 时 **Nacos 静默丢弃**——日志仍打印 `register finished`，
但 `/v2/ns/instance/list` 返回的 `hosts` 为空，网关 `lb://` 因而找不到实例。
**8 个服务的 bootstrap.yml 全部如此**，已统一改为 `public`。

**发现的缺陷 ⑫（已记录）**：网关 `application.yml` 使用已废弃配置键
`spring.cloud.gateway.httpclient.*`（Spring Cloud 新版为
`spring.cloud.gateway.server.webflux.httpclient.*`），启动时输出 PropertiesMigrationListener 告警。
不影响当前功能，但升级后可能失效。

### 14.2 跨服务调用链路

| 路径 | 结果 |
| --- | --- |
| 直连 system-service `:18082/api/v1/auth/captcha` | **200** |
| 经网关 `:18080/api/v1/auth/captcha`（`ROUTE_SYSTEM_URI=http://...`） | **200**（captchaId 独立生成） |
| 经网关 + `ROUTE_SYSTEM_URI=lb://apex-system-service`（Nacos 服务发现） | **连续 5 次 200**（首次 503 为发现缓存冷启动） |

**网关启动的前置条件（部署须知）**：
- `CORS_ALLOWED_ORIGINS` 必须配置（`cors.allow-all-origins=false` 时未配即拒绝启动，fail-closed 设计）
- `GATEWAY_DB_URL` / `GATEWAY_DB_USERNAME` / `GATEWAY_DB_PASSWORD`，且 `apex_gateway` 库需先建
- 网关使用 **R2DBC 真实写访问日志**（`R2dbcAccessLogRepository`），与 system-service 不同，不能排除 R2DBC
- Redis 连接（health 含 redis 组件）

**DDL 归属问题的实证**：`sys_gateway_access_log` 的建表语句仍在
`apex-system/.../db/migration/mysql/V60__create_gateway_access_log.sql`，
网关模块自身无 Flyway 链——本次须手工在 `apex_gateway` 库执行该 DDL 才能启动。
这与前文 §13.2 记录的 DDL 归属缺陷一致，建议在后续独立任务中修正。

### 14.3 HPA 扩缩容曲线

前置：metrics-server v0.7.2（含 APIService，`--kubelet-insecure-tls`），`kubectl top nodes` 可用。
**2026-11-30 已内置**：`k8s/metrics-server.yaml`（9 个资源）+ `charts/apex-scaffold/templates/metrics-server.yaml`
（`metricsServer.enabled` 默认 `true`），不再作为外部前置依赖。内置过程实证发现并修正三处缺陷：
① 缺 `--cert-dir` 在只读根文件系统下 `mkdir apiserver.local.config` 直接 panic；
② `containerPort` 误写 10250（kubelet 端口）导致命名端口探针连错、CrashLoop；
③ 缺 APIService 时 `kubectl top` 报 Metrics API not available。
修正后实测：Pod `1/1 Running` 0 重启、APIService `Available=True`、`kubectl top nodes/pods` 返回真实数据。

| 阶段 | 观测 |
| --- | --- |
| 初始 | `min=1 / max=5 / target=50%`，副本 1，CPU 0% |
| 压测（4 个 CPU 忙循环） | Pod 实测 **501m**（限额 500m），HPA 约 80s 内 **1→5**，`TARGETS=cpu:100%/50%` |
| 停压 | CPU 降至 0%，副本保持 5 —— 默认 `scaleDown.stabilizationWindowSeconds=300` 的预期行为（`Reason=ScaleDownStabilized`）|
| 缩短窗口至 60s | **5→2→1**，回到 minReplicas |

**补齐的配置缺口**：`k8s/deployment.yaml` 的 **11 个 HPA 原本均无 `behavior`**，
生产上扩容会受默认保守策略拖慢。已统一补：
- `scaleUp`：`stabilizationWindowSeconds: 0`，Percent 100%/15s + Pods 2/15s，`selectPolicy: Max`
- `scaleDown`：`stabilizationWindowSeconds: 300`，Percent 25%/60s

Helm chart 同步：`values.yaml` 增 `autoscaling.behavior`，`templates/deployment.yaml` 渲染该字段；
`helm template` 输出 11 处 `behavior`，`helm lint` 通过。

### 14.4 全栈业务与可选中间件验收口径

- 网关配置迁移到 Spring Cloud Gateway 4.3 的 `spring.cloud.gateway.server.webflux`，保留路由顺序、谓词和熔断配置。通过网关验证统一认证、系统菜单和配置写读链路；配置不存在时保留业务码 `4721`，HTTP 状态按配置接口契约为 404。
- 系统服务只使用已经验签的认证中心令牌租户装配账户查询上下文。租户缺失或账户租户不匹配时不得进入业务链；不信任请求头宣称的租户。
- Seata TC 主机侧使用独立命名的配置文件，容器内仍挂载到原路径。AT 验收使用独立 TC、两个数据库和测试应用，不开启生产 AT、不新增生产双写。
- Keycloak 启用后经网关验证全量同步的鉴权、目标租户落库和重跑幂等性；HTTP 200 但存在 `failed` 项不计作成功。
- 办公文档查询的静态路径 `/my`、`/folder` 必须优先于 `/{documentId}` 匹配；不改变接口路径和各自的权限码。两条查询必须按验签后的当前租户限制 SQL；`ownerId` 和 `folderId` 仍仅用作当前租户内的筛选条件，缺少有效租户时拒绝查询。

### 14.5 Office 文档租户存储与切换

- 文档以已验证的认证上下文中的原始租户编码为隔离键，区分大小写与前导零；不从请求字段或旧数字列推断。所有文档查询、更新和逻辑删除显式带该条件；创建、上传、复制在平台调用前取得可信编码。
- Office V11 增加 `tenant_code`，保留原 `tenant_id` 数值，允许新文档不写旧列。历史行未有可核对的归属证据时不自动回填，普通文档业务不读取租户编码未绑定的行。
- 文档响应增加 `tenantCode` 字符串；旧 `tenantId` 保留数字或 `null`，不用于授权。路由、权限码及租户内 owner/folder 筛选条件不变。
- 切换需停旧写入、留存备份并核对历史归属，禁止新旧 Office 实例混跑；生产回填单独授权，默认前向修复，不回滚到无租户条件的旧版本。
