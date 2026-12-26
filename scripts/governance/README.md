# 治理脚本说明（apex-scaffold）

本目录脚本是「项目任务管理规范」的执行工具，**只读扫描、不改代码、默认只警告**。
规范正文见 `docs/specs/project-governance.md`。

## 1. verify-docs.sh — 文档治理自检

```bash
bash scripts/governance/verify-docs.sh            # 警告模式，永远 exit 0
bash scripts/governance/verify-docs.sh --strict   # 有问题 exit 1（可接 CI）
```

检查项：

| # | 检查 | 判据 |
| --- | --- | --- |
| 1 | 六标准目录与索引 | `docs/{tasks,specs,plans,records,reviews,notes}` 及各自 `README.md` 存在 |
| 2 | 任务大盘口径 | `docs/tasks/project-tasks.md` 含 `P0–P3`、`待规划`、`BE-` |
| 3 | 治理规范 | `AGENTS.md` 含第 0 章与图表保护条款；`docs/README.md` 含治理索引 |
| 4 | 私有目录边界 | `.trae/documents`、`.workbuddy/knowledge`、`.zcode/plans`、`.qoder`、`.codex`、`.freebuff`、`.claude`、`.agents`、`.ai` 不得存放 >12 行的业务正文（`MIGRATED.md` 与迁移后留下的短指针除外）。AI 工具自动缓存的会话计划同样适用：正文迁入 `docs/plans`，原位留带 SHA-256 的短指针 |
| 5 | 文档与图表规模 | 输出 `docs` 文件数、md/svg/mmd 数量；**门槛 svg ≥ 271、mmd ≥ 92**（基线采集 2026-12-03，低于基线即告警；与 `scripts/dev/apex-preflight.sh` 的门槛同步维护） |
| 6 | MMD ↔ SVG 配对 | 列出缺同名 `.svg` 的 `.mmd`（存量缺口 0；新增图必须成对提交） |
| 7 | 迁入索引可达 | `docs/plans/archived-ai-sessions/README.md` 存在 |
| 8 | 活文档私有路径与断链 | 调用 `check-doc-refs.sh`（见 §5），问题数计入结果 |
| 9 | 目录结构规范化 | 调用 `check-doc-layout.sh`（见 §8），有问题计入结果 |

## 2. audit-backend-rules.sh — 后端红线扫描

```bash
bash scripts/governance/audit-backend-rules.sh            # 默认警告
bash scripts/governance/audit-backend-rules.sh --strict    # 有阻断项 exit 1
```

检查项（**行首精确注解匹配**，避免把 Javadoc 里的说明文字误报）：

| # | 检查 | 说明 |
| --- | --- | --- |
| 1 | `@Autowired` | `^[[:space:]]*@(org.springframework...)?Autowired`；0 命中即合规 |
| 1b | 字段级 `@Value` | 配置注入须走构造器/参数，生产代码 0 命中 |
| 1c | 生产代码 `.block()` | 仅允许 `scripts/governance/block-allowlist.txt` 登记的后台/启动/消费/同步边界，文件级上限校验 |
| 1d | `Schedulers.boundedElastic()` | 生产代码直接调用即阻断（统一使用 `BlockingIoSchedulers` 专用池） |
| 2 | `@Controller` / `@RestController` | 仅匹配带 `(` 的真实注解；`@RestControllerAdvice` 不算 |
| 3 | `@RestControllerAdvice` | 例外清单，仅展示不阻断（BE-004） |
| 4 | `BeanUtils.copyProperties` | 违规即阻断 |
| 5 | 生产代码手写 Logger | `private static final Logger ...` 且路径不含 `/test/`；测试单列展示不阻断 |
| 6 | Lombok 覆盖抽样 | 仅抽查 `dto/vo/bo/entity/po` 包与 `*DTO/*VO/*BO/*Entity/*PO/*Query` 文件；豁免 `record`、`@ConfigurationProperties`、Lombok 注解类，非 POJO 服务/工具类不纳入 |
| 7 | 构建环境 | `.sdkmanrc` 存在、根 POM 有 WebFlux、无 MVC starter |

已知结论（2026-12-24 `--strict` 实测）：无阻断项。`.block()` 32 处均在白名单内、`boundedElastic` 生产调用 0、POJO 手写存取抽样 0；`@RestControllerAdvice` 两处例外按 BE-004 仅展示不阻断。

## 3. 与 pre-commit 的关系

`.githooks/pre-commit` 在提交涉及 `docs/`、`AGENTS.md`、`scripts/governance`、`.githooks/` 时自动跑 `verify-docs.sh`，
另做「图表删除告警」与「>5MB 大文件提醒」。**永不阻断提交**。

```bash
git config core.hooksPath .githooks   # 每人执行一次
git config --unset core.hooksPath     # 临时关闭
```

## 4. 约定

1. 脚本不得修改仓库文件；只允许读与打印。
2. 新增检查项必须同步更新本 README 与 `docs/specs/project-governance.md` §8。
3. macOS 自带 bash 3.2：脚本内避免 `case ... ;;` 嵌在命令替换里，变量紧跟中文标点时用 `${VAR}`。
## 5. `check-doc-refs.sh`（活文档指针自检，2026-11-16 新增）

| 项 | 说明 |
| --- | --- |
| 检查 1 | 受控 Markdown 中是否仍指向 AI 私有目录（`.workbuddy/knowledge|reports/`、`.zcode/plans/`、`.trae/documents/`） |
| 检查 2 | Markdown 相对链接是否可达（目标是 `.md` 文件的相对链接） |
| 豁免 | ① `docs/archive/legacy` 前缀整体豁免（历史归档不改正文）② `doc-refs-allowlist.txt` 列出的文件 ③ 该行显式标注「原文未入库」 |
| 接入 | `verify-docs.sh` 第 8 项，结果计入 FAIL（默认仍只告警） |
| 严格模式 | `bash scripts/governance/check-doc-refs.sh --strict` 有问题是退出码 1 |

```bash
bash scripts/governance/check-doc-refs.sh            # 明细 + 结果计数
bash scripts/governance/check-doc-refs.sh --strict   # CI / 复审用
```

**为什么新增**：治理评审（2026-11-16）发现 25 篇活文档在迁移后仍指向私有目录，旧自检无法发现。
白名单只允许「历史归档 + 迁移说明 + 评审取证」三类，**不得豁免 `docs/` 下的现行规范与索引**。


## 6. `check-memory-sync.sh`（记忆台账同步校验，2026-11-16 新增）

| 项 | 说明 |
| --- | --- |
| 目的 | 强制「任何改动都写入记忆台账」，落实规范 §5.4 |
| 查什么 | ① 本次暂存改动里是否包含记忆台账 `docs/reference/ai-knowledge/07-change-memory.md`（前端仓为 `04-change-memory.md`，脚本自动探测）② 提交信息是否带 `memory:` 标记 |
| 阻断 | 默认**只告警**（exit 0），`--strict` 才 exit 1 |
| 接入点 | `.githooks/pre-commit` 第 0 步（所有提交都跑）+ `.githooks/commit-msg`（校验提交信息） |
| 例外 | 纯机械改动（格式化、改错字）在提交信息写 `memory: n/a（原因）` |

```bash
bash scripts/governance/check-memory-sync.sh                     # 检查已暂存改动
bash scripts/governance/check-memory-sync.sh --msg "$(cat .git/COMMIT_EDITMSG)"   # 连提交信息一起查
bash scripts/governance/check-memory-sync.sh --strict            # CI 用，缺登记即失败
```

输出示例：

```text
[memory] ⚠️ 本次提交共 3 个文件改动，但未暂存记忆台账 07-change-memory.md
[memory]    规则（规范 §5.4）：任何改动都要在台账追加一条，六字段 = 日期/类型/摘要/提交/证据/影响面
[memory] 结果：警告（不阻断提交）
```

## 7. `report-doc-orphans.sh`（文档孤岛盘点，2026-11-16 新增）

| 项 | 说明 |
| --- | --- |
| 目的 | 盘点「存在但没有任何索引链接指向」的文档，为后续归位/归档提供依据（对应任务卡 BE-002） |
| 口径 | **被引用** = 出现在 `docs/README.md` 或任一目录 `README.md` 的相对链接中；其余 md 计为孤岛（README 自身不计入被引用） |
| 只读 | **不移动、不删除、不改写任何文档**；仅打印 Markdown 清单，重定向到 `docs/notes` 即为盘点报告 |
| 输出 | ① 口径说明 ② 按目录汇总表（含建议归属/处置建议）③ 孤岛明细（按路径字母序） |

```bash
bash scripts/governance/report-doc-orphans.sh                      # 打印清单到标准输出
bash scripts/governance/report-doc-orphans.sh > docs/notes/2026-11-16-doc-orphans.md
```

输出示例（2026-11-16 实测，仓库规模：md 772 篇含 README 38 篇）：

```text
md 总数 772（README 38）· 被索引引用 374 · 孤岛 527
```

## 8. `check-doc-layout.sh`（目录结构规范化自检，2026-11-16 新增）

| 项 | 说明 |
| --- | --- |
| 目的 | 让「目录规划」可执行、可回归：目录不再一人一套 |
| 断言 1 | `docs/` 下**每个一级目录都有 `README.md`**（25 个，含 `_archive/`） |
| 断言 2 | 一级目录必须在脚本 `EXPECTED` 白名单内（新增目录要同步脚本） |
| 断言 3 | `docs/README.md` 的「🗂 目录总览」表必须覆盖全部一级目录 |
| 断言 4 | 仓库根目录不得散落业务 Markdown（白名单：门面 + 许可 + 2 个历史指针文件；2026-12-04 补 `SECURITY.md`） |
| 阻断 | 默认警告（exit 0），`--strict` 有问题 exit 1 |
| 接入 | `verify-docs.sh` 第 9 项 |

```bash
bash scripts/governance/check-doc-layout.sh            # 明细
bash scripts/governance/check-doc-layout.sh --strict   # CI
```

## 9. `check-service-data-ownership.sh`（服务数据所有权自检，BE-073 S1 新增）

| 项 | 说明 |
| --- | --- |
| 目的 | 守住「一个可部署服务 = 一个数据库 = 一条 Flyway 迁移链」 |
| 检查 1 | 每个服务能定位到 Flyway 迁移目录（壳模块或所属组件库）；有数据源却无迁移目录即告警 |
| 检查 2 | 各服务在 `application*.yml` 中声明的库名（jdbc URL 的 `/dbname`） |
| 检查 3 | 跨服务同名表检测：同一表名出现在两个服务迁移链即报告（白名单：`sys_domain_event_outbox`、`undo_log`、`flyway_schema_history`） |
| 已知盲区 | 仅扫 `apex-services-bom`；表名取自 `CREATE TABLE` / `DROP TABLE` 字面量，动态建表不识别；只判断「是否被定义」不判断「是否在使用」。语句解析的已知限制（2026-12-05 七域迁移实测均未出现）：不识别 `RENAME TABLE`；`DROP TABLE a, b` 只识别第一张表（其余保守多计）；带 schema 前缀的 `CREATE TABLE db.t` 会把 schema 当成表名。注释已由 `strip_sql_comments()` 统一剔除：行注释（`--`、行首 `#`）与可跨行的块注释（`/* … */`）内的建表、删表都不计入；不识别字符串字面量里的 `/*` 与 `--`（七域迁移中无此写法） |
| 判定口径 | 按**迁移链终态**判定：每个方言目录按版本顺序归并 `CREATE TABLE` / `DROP TABLE`，取每张表最后一次操作，两种方言取并集。版本号按「.」分段逐段数值排序，`V1.10` 排在 `V1.9` 之后。同一链内先建后删的表（如 system V92 清理的 31 张孤儿域表）不计为该服务定义，2026-12-05 实测 system 70 张、七个服务合计 142 行、去重后 135 张参与比对 |
| 已登记例外 | `apex-gateway` 声明了 R2DBC 数据源但无迁移目录，以 `[KNOWN]` 展示不阻断（BE-088：访问日志表仅由 system 迁移链 V60 创建）。例外须附任务卡，关闭后移除；不得新增无任务卡的例外 |
| 防空保护 | 迁移目录存在却提取不到任何表时判为失败，避免表名提取逻辑失效后「空集合通过」。它无法区分「提取失效」与「迁移链终态合法为空」（某服务的表被全部删尽）；当前仓库无此情形，出现时需要显式豁免 |
| 阻断 | 默认警告（exit 0），`--strict` 有问题 exit 1 |

```bash
bash scripts/governance/check-service-data-ownership.sh
bash scripts/governance/check-service-data-ownership.sh --strict
```

## 10. `check-helm-chart.sh`（Helm chart 静态校验，BE-073 S5 新增）

| 项 | 说明 |
| --- | --- |
| 目的 | 在无 helm 二进制的环境也能守住 chart 的关键约束 |
| 检查 1 | `Chart.yaml` 必备字段（apiVersion=v2/name/version/appVersion） |
| 检查 2 | 所有 `values*.yaml` 可被 YAML 解析 |
| 检查 3-4 | `image.tag` 不得为空或 `latest`；`image.registry` 不得为空（回滚可追溯性） |
| 检查 5 | `templates/*` 引用的 `.Values.<顶层键>` 在 `values.yaml` 中存在 |
| 检查 6 | `k8s/` 原生清单不得残留 `:latest` 镜像引用 |
| 检查 6.5 | 原生 k8s 清单**跨文件引用一致性**（`helm-structure-check.py --join`）：Deployment↔Service↔PDB↔HPA↔Ingress 的 selector/端口引用必须自洽 |
| 检查 7 | **环境装有 helm 时**追加 `helm lint` 与 `helm template`（三套 values）+ **渲染产物结构与跨资源校验** + **`image.tag=latest` 必须被拒绝**；**未装时明确输出「未验证」**，不以静态检查冒充语义渲染 |
| 阻断 | 默认警告（exit 0），`--strict` 有问题 exit 1 |

```bash
bash scripts/governance/check-helm-chart.sh
bash scripts/governance/check-helm-chart.sh --strict
# helm 可用时的完整验收：
helm lint charts/apex-scaffold
helm template apex charts/apex-scaffold -f charts/apex-scaffold/values-prod.yaml
```

### `helm-structure-check.py`（配套校验器）

两层校验：

| 层 | 内容 |
| --- | --- |
| A 单资源 | 必需字段；**apiVersion ↔ kind 合法性**（防用已移除 API）；Deployment 的 selector / pod+container securityContext / 三类探针 / 镜像 tag 非 latest / `part-of` 标签 / 容器端口声明；各资源的 selector 非空 |
| B **跨资源引用** | Deployment selector 能匹配自身 pod labels；Service selector 能选中 Pod、`targetPort` 落在容器端口集合（含命名端口）；HPA `scaleTargetRef` 指向存在的 Deployment 且 `max >= min >= 1`、有 metrics；PDB selector 能选中 Pod；Ingress 后端 Service 与端口存在 |

用法：

```bash
# 单文件作用域（helm 渲染产物，每个文件自包含）
python3 scripts/governance/helm-structure-check.py render-prod.yaml prod

# 跨文件联合作用域（原生清单：Deployment 与 PDB/NetworkPolicy 分文件）
python3 scripts/governance/helm-structure-check.py --join \
  k8s/deployment.yaml deploy \
  k8s/pod-disruption-budget.yaml pdb \
  k8s/network-policy.yaml np
```

**为什么不按单文件校验原生清单**：原生清单把 Deployment 与 PDB 拆开，单文件作用域下
PDB 的 selector 找不到 Pod，会产生假阳性（本仓实测 11 项）。

**边界（重要）**：本脚本**不替代** kubeconform 的完整 JSON Schema 校验。
其 schema 源（`github.com/yannh/kubernetes-json-schema`）需经 github raw 下载，
本机网络下 github raw / goproxy.cn / npm / gitee 四渠道均不可达（2026-11-29 逐一实测），
故以「项目安全基线 + 跨资源引用」替代。有网络环境请补跑：`kubeconform -strict -summary <渲染文件>`。

## 11. `check-k8s-cluster.sh`（真实集群校验，BE-073 S4 新增）

| 项 | 说明 |
| --- | --- |
| 目的 | 把「清单能否被 K8s 接受」从静态推断升级为 **apiserver 实证** |
| 检查 1 | 集群可达性；**不可达时明确输出「未验证」并退出 0**，不冒充通过 |
| 检查 2 | 目标 namespace 是否已存在（服务端 dry-run 不会创建 Namespace 本身） |
| 检查 3 | 对 Helm 渲染产物执行服务端 dry-run；渲染失败或 kubectl 返回非零即失败。未安装 Helm 只记为未验证 |
| 检查 4 | 四份必需原生清单分别执行 `kubectl apply --dry-run=server -f <清单> -o name`；缺失、空输出、非零退出均不通过，打印成功时返回的资源名称 |
| 与 `check-helm-chart.sh` 分工 | 后者离线静态校验（无集群可跑）；本脚本需真实集群。**两者互补**，任一不可用须标注未验证 |
| 前置 | `kubectl` 已配可用 context；本地可用 `orb start k8s` / `kind create cluster` / `minikube start` |

```bash
bash scripts/governance/check-k8s-cluster.sh                    # 完整（含 namespace 检查）
bash scripts/governance/check-k8s-cluster.sh --dry-run-only     # 只做 dry-run
bash scripts/governance/check-k8s-cluster.sh --namespace foo    # 指定 namespace
```

### 实测记录（2026-11-29，OrbStack 内置 K8s v1.36.5）

| 验证 | 结果 |
| --- | --- |
| Pod 状态 | `1/1 Running`，`Ready=True`，`restartCount=0` |
| 容器身份 | `uid=10001(appuser) gid=10001(appgroup)`（与 K8s `runAsUser` 对齐） |
| 日志目录 | `/app/logs` 可写（UID 对齐的闭环证据） |
| 探针（Pod 内 wget） | `/actuator/health`→UP（含 liveness/readiness groups）、`/liveness`→UP、`/readiness`→UP |
| securityContext 生效 | `runAsUser=10001`、`fsGroup=10001`、`seccomp=RuntimeDefault`、`capabilities.drop=["ALL"]` |
| PDB | `ALLOWED DISRUPTIONS=1`（2 副本，minAvailable=1） |
| 滚动更新 | 全程 ready pod 数未降到 0，最终 `successfully rolled out` |
| 服务端 dry-run | helm 渲染 50/50 资源被 apiserver 接受；原生清单 3 文件通过 |

**注意**：该实测仅覆盖单服务（`apex-masking-service`，无 DB 依赖）。
需要数据库的服务全栈部署需先起 MySQL/Redis 等基础设施，未在本次范围内。
