# 需求与技术方案（docs/specs）

存放需要评审后再实施的设计类文档：接口契约、模块与坐标调整、运行拓扑、数据库迁移、网关路由、跨服务改造。

命名：`YYYY-MM-DD-主题.md`；必须包含「背景 / 目标 / 影响面（模块+接口+数据）/ 兼容性 / 回滚方案 / 验收标准」六节。

> 规则：涉及模块坐标、parent 继承、运行模块清单、数据库迁移、网关路由的改动，必须先在此出方案，评审通过后再动代码。
>
- [2026-12-30 跨域内部契约矩阵](2026-12-30-cross-domain-contract-matrix.md) — BE-124 W1：25 条内部路径、消费者、租户/签名语义与共享 DTO 字段基线。
- [2026-12-30 双仓中台化零风险重构方案](2026-12-30-two-repo-middle-platform-refactor.md) — BE-124 / FE-045：逻辑中台化、契约与边界门禁、W0–W6 分波回滚；不改 URL/端口/数据库/部署拓扑。
- [2026-12-18 低代码平台运行期元数据（表单/页面 Schema + workflow 关联表单）](2026-12-18-lowcode-platform-runtime-metadata.md) — BE-114：system 四层低代码 Schema 元数据与 17 端点、V93/V94 配对迁移、workflow `form_code` 可空列与弱校验；影响面/兼容性/回滚/验收见正文。
- [2026-12-01 BE-078 日期时间接口与 MySQL 列迁移](2026-12-01-be078-datetime-migration.md) — auth 正向迁移、API 兼容和双库演练。
- [2026-12-02 BE-081 SpringDoc 覆盖率整改规格](2026-12-02-be081-springdoc-coverage-repair.md) — ConfigHandler 错误映射提取为独立组件，零语义变更。
- [2026-12-07 BE-092 租户上下文跨调度器传播规格](2026-12-07-be092-tenant-context-propagation.md) — 受保护接口纯 403 根因收口方案；**待评审**。两版切面补丁端到端均未通过，含 A/B/C 候选方案与「单测假阳性」教训。
- [2026-12-08 BE-088 网关访问日志库数据所有权收口方案](2026-12-08-be088-gateway-access-log-ownership.md) — 业主采纳方案 A；§4.1 记录落地裁决：**保留 system V60/V87 不删**（删除已执行迁移会让存量 `apex_system` 库 Flyway validate 失败、服务起不来），网关新增自有迁移链 V1，两侧幂等并存。
- [2026-12-08 BE-095 超时扫描租户枚举索引评估与落地](2026-12-08-be095-timeout-scan-index-evaluation.md) — 真实 mysql:9.0/pg:15 + 20 万行双轮分布 EXPLAIN 取证：`iot_command` 加 `(tenant_id, status)`（MySQL 1820→108ms / 156→66ms），`wf_task` 实测判定不加。

> 历史方案仍在既有目录：`docs/08-project-management/plans/`（迁移方案、整改方案）与 `docs/02-architecture/`，不搬迁。

## 联调修复方案

- [2026-12-11 basic 构件 Sentinel 适配器装配](2026-12-11-be074-basic-sentinel-archive.md) — BE-074，仅调整基本档打包，不改变两处异常处理器源码。
- [2026-12-11 日历时间范围的可信租户边界](2026-12-11-be099-calendar-tenant-range.md) — BE-099，日历的数值租户、SQL 约束与历史数据边界。
- [2026-12-12 办公遗留数字租户表的字符串租户收口](2026-12-12-be104-office-legacy-numeric-tenant-tables.md) — BE-104，日历、审批、撤销编排、平台消息四张表改按租户编码等值隔离，追加 V12 迁移，历史数值行不自动回填。
- [2026-12-12 办公审批域操作人绑定登录用户](2026-12-12-be105-office-approval-operator-identity.md) — BE-105，五个自助入口取登录用户，声明他人 403，已办缺少主体 401。
- [2026-12-12 撤销流复合游标](2026-12-12-be059-revocation-feed-cursor.md) — BE-059，`(revoked_at, id)` 续批，省略 `sinceId` 保留旧时间游标语义，无迁移。
- [2026-12-12 未读分页与重复验签解冻规格](2026-12-12-be052-be054-unfreeze.md) — BE-052 新增未读仓储端口（契约新增），BE-054 复用已验签声明；BE-057 核对为已修复。

- [2026-11-17 办公日历端口扩展与组织者身份换算](2026-11-17-calendar-port-extension.md) — BE-038，端口契约变更与映射换算，待独立复核。
- [2026-11-17 根治 office/auth 字段自动填充失效](2026-11-17-meta-field-fill.md) — BE-040，模块内装配审计字段填充器，待独立复核。
- [2026-11-17 前后端联调后端修复方案](2026-11-17-integration-contract-repair.md) — BE-036，既有改动补记及后续回归边界，待独立复核；非事前审批。
- [2026-11-18 前后端全量联调与 Podman 基线方案](2026-11-18-fullstack-integration.md) — FE-029 / BE-043，待独立方案评审。
- [2026-11-23 全仓中台韧性、DDD 与发布能力优化规格](2026-11-23-platform-resilience-ddd-release.md) — BE-063，定义证据基线、兼容性边界与分波次验收。
- [2026-11-23 BE-063 网关生产档韧性规格](2026-11-23-be063-gateway-prod-resilience.md) — Wave B2 补齐 auth/workflow 生产熔断接线，不改路由与阈值。
- [2026-11-23 BE-063 Kubernetes 网关灰度隔离规格](2026-11-23-be063-kubernetes-release-isolation.md) — Wave D1 规格获独立 R5 `APPROVE_WITH_NITS`；稳定/金丝雀 Service 与 PDB 隔离、安全迁移和 fail-closed 放量门禁。
- [2026-11-24 BE-063 网关蓝绿切换规格](2026-11-24-be063-gateway-blue-green.md) — Wave D2 独立于金丝雀，固定 Service 归属及有前置条件的切流和回切。
- [2026-11-23 BE-064 构建门禁修复规格](2026-11-23-be064-build-gate-repair.md) — 保持 PMD 门禁强度，修复 Java 21 字节码兼容及握手超时测试稳定性。
- [2026-11-23 BE-065 PMD 全仓规则修复规格](2026-11-23-be065-pmd-rule-repair.md) — 按模块修复兼容性恢复后显现的违规，不扩大排除规则。
- [2026-11-28 BE-067~070 跟进修复联合规格](2026-11-28-be067-070-followup-remediation.md) — BE-066 对齐战役评审发现的四项代码层缺陷（interests 死白名单、Sentinel 死规则、aggregation 前缀死键、system prod 管理端口错配）的联合修复规格。
- [2026-12-02 微服务中台成熟度评审与分阶段优化方案](2026-12-02-microservice-platform-maturity-review.md) — BE-079 **已获业主 2026-12-02 授权执行**；微服务化基本成立（证据+缺口），中台运营未成立（消费实证/SLO 度量/独立演进/运营归属四缺口）；P0 SLO 告警接线、P1 契约门禁前置（路径 B）、P2 版本映射与构建级演练、P3 生命周期流程已落地，执行记录见 records。
- [2026-11-29 后端真微服务化与云原生容器化规格](2026-11-29-backend-microservice-cloud-native.md) — BE-073 **终版**，**待业主确认**；含 2026-11-29 真实构建/启动/资源限制实测证据，并据此发现 3 个既有缺陷（探针 401、端口错配、资源限制跨引擎不一致）。消除 OAuth2 双实现、孤儿表经收敛迁移删除、五值运行时可配置、K8s 基线、Helm 参数化、云原生过渡。与 BE-063/BE-049/BE-052/BE-059/BE-060~065/BE-071/BE-072 逐项去重见其 §11。

## AI 智能体角色规范（跨工具通用）

`docs/specs/ai-agents/` 存放角色卡正文，可直接粘贴给 Trae / WorkBuddy / Qoder / Codex / ZCode 等工具：

| 角色 | 文件 |
| --- | --- |
| 主控编排与最终集成 | [r0-orchestrator.md](./ai-agents/r0-orchestrator.md) |
| 需求拆解与任务卡 | [r1-task-planner.md](./ai-agents/r1-task-planner.md) |
| 后端实现（WebFlux） | [r2-backend-implementer.md](./ai-agents/r2-backend-implementer.md) |
| 接口契约守门 | [r3-contract-guard.md](./ai-agents/r3-contract-guard.md) |
| 测试与回归 | [r4-test-runner.md](./ai-agents/r4-test-runner.md) |
| 评审与红线扫描 | [r5-reviewer.md](./ai-agents/r5-reviewer.md) |

## 规范正文登记

| 文档 | 内容 | 状态 |
| --- | --- | --- |
| [project-governance.md](project-governance.md) | 项目任务管理规范完整正文（任务租约、并行准入、worktree 隔离、标准交接、独立复核、任务体系、文档收口、后端 10 条红线、验收清单） | v1.2 · 2026-11-18 生效 |


## 同层文档索引（2026-12-26 补登）

- [2026-12-08-be090-build-profile-coverage.md](./2026-12-08-be090-build-profile-coverage.md)
- [2026-12-24-aggregation-boundary-and-runtime-db.md](./2026-12-24-aggregation-boundary-and-runtime-db.md)
