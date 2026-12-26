# BE-073 真微服务化与云原生容器化分阶段计划（终版）

> 关联规格：[../specs/2026-11-29-backend-microservice-cloud-native.md](../specs/2026-11-29-backend-microservice-cloud-native.md)
> **状态：待业主确认，未执行**
> 本版基于 2026-11-29 的真实构建/启动/资源限制实测证据编写。

## 原则

1. **先裁决后动手**：S0 只读，无「OAuth2 权威判定」则 S1 不得开工。
2. **不物理删除历史迁移**：孤儿表经新增收敛迁移 `DROP TABLE IF EXISTS` 删除；历史 Flyway 文件保留，避免存量库校验和失配。
3. **一份制品多引擎**：`Containerfile` + `podman-compose.yml` 共用；实测已通用，不新增副本。
4. **按引擎分流**：资源限制两种引擎行为不同（实测），不强行统一写法。
5. **默认值不变**：端口/profile 改造只增环境变量覆盖能力。
6. **构建环境固定**：`source scripts/build/init-build-env.sh`，JDK `21.0.13.0+9-tem` + `mvnd 2.0.0-rc-3`。

![阶段依赖、门禁与前置确认](../diagrams/attachments/plans/2026-11-29-backend-microservice-cloud-native-01.svg)

> 图源：[2026-11-29-backend-microservice-cloud-native-01.mmd](../diagrams/attachments/plans/2026-11-29-backend-microservice-cloud-native-01.mmd)

## 实测基线（2026-11-29）

| 验证 | 命令 | 结果 |
| --- | --- | --- |
| Docker Compose 解析 | `docker compose -f podman-compose.yml config --quiet` | exit 0，17 服务 |
| Docker 构建 | `docker build -f Containerfile ...` | Successfully built，260MB |
| Podman 构建 | `podman build -f Containerfile ...` | Successfully tagged，260MB |
| Podman 格式差异 | podman build 日志 | HEALTHCHECK 被 OCI 格式忽略 |
| 端点探活 | curl 三端点 | health 200 / liveness 401 / readiness 401 |
| 端口一致性 | inspect + 容器内 netstat | EXPOSE 8080 vs 监听 8096 |
| 资源限制 Docker | `mem_limit`+`cpus` | Memory=256MB / NanoCpus=0.5 生效 |
| 资源限制 podman | 同上 / `deploy.resources` | memory 丢失，cpus 部分生效 |

## 阶段

| 阶段 | 改动范围 | 验证命令 | 回滚 |
| --- | --- | --- | --- |
| **S0 裁决（只读）** | 产出决策记录：①OAuth2 权威实现判定（含第三方客户端调用举证）；②孤儿表 → 目标服务迁移对照（wf 6 表对 `workflow-service/V1`，office 14 表对 `office-service/V1+V2`）；③配置三轨实际生效优先级 | 仅文档；`bash scripts/governance/verify-docs.sh --strict`；`git diff --check` | 删除决策记录 |
| **S1 数据所有权** | ①新增 `V92__drop_orphan_domain_tables.sql`（`DROP TABLE IF EXISTS wf_*` / `off_*` / `office_*`），历史迁移文件不动；②OAuth2 统一到权威一侧，另一侧 `@Deprecated` + 开关，网关只留一条路由；③新增 `scripts/governance/check-service-data-ownership.sh` | ①**执行前全库备份**；②`check-service-data-ownership.sh` pass；③受影响模块 `mvnd -pl :apex-system,:apex-auth-service -am test`；④网关路由唯一性用例 | 收敛迁移可 revert；已 DROP 的表需从备份恢复 |
| **S2 多运行时（可配置指定）** | ①`apex.sh` 新增 `resolve_runtime()`，支持 `podman｜docker｜podman-compose｜docker-compose｜k8s`；替换 `apex.sh:424`/`:728` 的 podman-only 硬拒；②Containerfile 增 `ARG TARGETARCH`；③podman 构建链路加 `--format docker`；④资源限制按引擎分流（Docker: `mem_limit`+`cpus`；podman: 验证 `cpus` + 另配 memory）；⑤`.env.example` 增 `CONTAINER_ENGINE`/`DEPLOY_RUNTIME`；⑥CI 增 Docker 侧构建与解析验证 | 五种 `DEPLOY_RUNTIME` 各跑 `deploy <rt> precheck`；两引擎各构建同一镜像并比对大小；`podman build --format docker` 后 `inspect` 确认 HEALTHCHECK 存在；`bash -n apex.sh` | 恢复 podman-only 校验；移除新增 ARG 与资源限制 |
| **S3 端口与配置（含缺陷 B）** | ①11 服务 `server.port`/`management.port` 改 `${SERVER_PORT:<原值>}`/`${MANAGEMENT_PORT:<原值>}`；②**Containerfile 端口 ARG 默认值改为按 `SERVICE_MODULE` 查表或强制显式传入**，消除 8080 错配；③补齐 masking/job/aggregation 的 basic/dev/prod；④收敛 `internal-auth`(7)/`jwks`(6)/`mybatis-plus`(6)/`springdoc`(7) 重复块；⑤网关路由三处收敛 | 逐服务 `SERVER_PORT=<非默认>` 启动并 curl 实际端口；镜像 EXPOSE 与监听端口比对脚本；`GatewayRouteProfileConfigTest` + 一致性用例 | 逐服务 revert |
| **S4 K8s 全量与安全（含缺陷 A）** | ①**逐服务修复探针 401**：确认安全链放行 `/actuator/health/liveness` 与 `/actuator/health/readiness`（已知 `MaskingSecurityConfig.java:64` 缺失）；②补 job/masking/knowledge 清单；③Secret 改 `existingSecret`；④securityContext（镜像已 `USER appuser`，可直接 `runAsNonRoot`）+ ServiceAccount + NetworkPolicy；⑤HPA/PDB 全覆盖；⑥探针 port 与 S3 对齐 | 逐服务三端点 curl 均 200；`kubectl apply --dry-run=server`（或 kubeconform）；清单扫描脚本 | 按服务 revert；保留旧 Secret |
| **S5 参数化** | Helm chart 或 Kustomize overlay；values 覆盖 tag/副本/资源/环境变量/Secret；镜像 tag 禁 `latest`（当前 8 处） | `helm template` 三套环境并与现 YAML 语义 diff；`helm lint` | 删除 chart/overlay |
| **S6 云原生过渡（可选）** | 托管 DB/缓存、对象存储切换、Workload Identity、Mesh/Ingress | 视目标云；每项独立演练 | 每项独立回滚 |

## 每阶段验收门槛

```bash
source scripts/build/init-build-env.sh
mvnd -pl :<受影响模块> -am test        # 全绿
bash scripts/governance/verify-docs.sh --strict
bash scripts/governance/check-doc-refs.sh --strict
bash scripts/governance/audit-backend-rules.sh
git diff --check
```

涉及构建/清单变更时追加：`mvnd -T4 -B clean verify`（环境允许）+ 镜像构建 + 启动探活。无法执行时明确标注「未验证」。

## 关键实现细节

### S1 孤儿表删除的正确做法

```sql
-- 新增 V92__drop_orphan_domain_tables.sql
-- 背景：这些表在单体时代由 apex_system 库创建，现已由 workflow-service / office-service 各自迁移链维护。
-- 业主 2026-11-29 确认无存量业务数据，可直接删除。
DROP TABLE IF EXISTS wf_task;
DROP TABLE IF EXISTS wf_task_history;
DROP TABLE IF EXISTS wf_rollback_history;
DROP TABLE IF EXISTS wf_process_instance;
DROP TABLE IF EXISTS wf_workflow_definition;
DROP TABLE IF EXISTS wf_approval_record;
DROP TABLE IF EXISTS office_platform_app;
DROP TABLE IF EXISTS office_identity_binding;
DROP TABLE IF EXISTS office_organization_mapping;
DROP TABLE IF EXISTS office_sync_task;
DROP TABLE IF EXISTS office_message;
DROP TABLE IF EXISTS office_approval_process;
DROP TABLE IF EXISTS office_calendar_event;
DROP TABLE IF EXISTS office_document_info;
DROP TABLE IF EXISTS off_message_template;
DROP TABLE IF EXISTS off_message;
DROP TABLE IF EXISTS off_message_recipient;
DROP TABLE IF EXISTS off_department;
DROP TABLE IF EXISTS off_employee;
DROP TABLE IF EXISTS off_sync_history;
```

**禁止**直接删除 `V20/V21/V29/V31/V32/V34/V35/V57` 历史文件——会导致已迁移库 `flyway validate` 校验和失配。

### S2 运行时解析伪代码

```bash
resolve_runtime() {
  local explicit="${1:-}"
  local rt="${explicit:-${DEPLOY_RUNTIME:-}}"
  if [[ -z "$rt" ]]; then
    if command -v podman >/dev/null 2>&1; then rt="podman-compose"
    elif command -v docker >/dev/null 2>&1; then rt="docker-compose"
    else log_error "未检测到 podman 或 docker，请安装其一"; exit 1; fi
  fi
  case "$rt" in
    podman|podman-compose) CONTAINER_CMD=(podman); COMPOSE_CMD=(podman-compose) ;;
    docker|docker-compose)  CONTAINER_CMD=(docker)
                            if docker compose version >/dev/null 2>&1; then COMPOSE_CMD=(docker compose)
                            else COMPOSE_CMD=(docker-compose); fi ;;
    k8s) require_command kubectl "kubectl" ;;
    *) log_error "未知运行时: $rt"; exit 1 ;;
  esac
}
```

### S2/S3 资源限制与端口分流

| 引擎 | 资源限制写法 | 端口 |
| --- | --- | --- |
| Docker Compose | `mem_limit` + `cpus`（实测生效） | `SERVER_PORT` 环境变量 |
| podman-compose | `cpus`（生效）+ 显式 `--memory` 或升级 podman-compose 后重测 | 同上 |
| K8s | `resources.requests/limits` | `SERVER_PORT` + 探针 port 对齐 |

## 明确不做

| 不做项 | 归属 |
| --- | --- |
| 物理删除历史 Flyway 文件 | 本方案禁止 |
| 新增 Dockerfile / docker-compose.yml | 实测已通用 |
| 重命名 podman-compose.yml | 引用广泛 |
| 继续拆分 system 为更多服务 | 先收敛再评估 |
| BE-063/064/065/071/072 范围 | 各自独立 |

## 前置确认项

1. **OAuth2 权威实现**（最关键）：system 的 `oauth2_registered_client` 体系 vs auth-service 的 `oauth2_authorization` 体系？
2. 目标编排优先级与云厂商（决定 S4/S5/S6）。
3. 镜像仓库与 tag 策略。
4. Secret 管理方式（Vault / 云 SM / external-secrets）。
5. 生产是否允许同机多实例。
6. podman-compose 是否可升级（1.6.0 丢失 `--memory`）。

## 风险登记

| 风险 | 影响 | 缓解 |
| --- | --- | --- |
| OAuth2 判错权威方 | 第三方登录中断 | S0 举证调用方与数据量；统一期保留开关，双实现共存一个发布周期 |
| DROP 孤儿表影响存量数据 | 数据丢失 | 业主已确认无存量；执行前全库备份；`DROP IF EXISTS` 幂等 |
| podman OCI 格式丢 HEALTHCHECK | 容器健康检查失效 | 构建加 `--format docker`，并在 CI 断言 |
| podman-compose 资源限制丢失 memory | 本地栈无法模拟生产约束 | 按引擎分流 + 记录差异；或用 `podman run --memory` 显式指定 |
| 探针 401 未全量排查 | K8s Pod 永不 Ready | S4 逐服务 curl 三端点，纳入验收门槛 |
| 端口改环境变量被误用 | 服务发现错乱 | 默认值不变；启动日志打印实际端口 |
| 非 root 启用后日志目录无权限 | CrashLoop | 镜像已 `USER appuser`；先验证写权限再启用 `readOnlyRootFilesystem` |