# 变更与改造记录（docs/records）

- [2027-01-01 全仓代码注释规范审计与修复（BE-125）](./2027-01-01-code-comment-audit.md) — 按 B7 与开发规范第 4 章审计主代码/测试/活跃 Shell，新增只读审计脚本与回归测试；修复标签、语言、占位符、叠块与 TODO，补齐 Shell 文件头，SQL 迁移只读未改。
- [2026-12-26 双仓「AI 项目目录规范 v2」统一重构（BE-122 / FE-043）](./2026-12-26-ai-project-layout-reorg.md) — docs 一级目录收敛为 18 个、图表按类型分子目录并重命名（SVG 271/MMD 92 计数不变）、scripts 归并为 13 组、全仓与跨仓链接改写、门禁与治理条款同步；含映射清单与验证证据。
- [2026-12-26 低代码平台评审整改记录（C 边界 + C5/C6 + D + E）](./2026-12-26-lowcode-remediation-batch-cde.md) — BE-121：C 边界（页面批量删除、字段拖拽、数据源服务端代理、Playwright 用例）、C5 表达式/i18n/响应式、C6 可视化流程设计器、D 数据模型元数据（V101）与 `apex-generator --from-lowcode`、应用模板资产包、E 指标与安全/性能基线。
- [2026-12-25 低代码平台评审整改记录（批次 C-MVP 与真实 E2E）](./2026-12-25-lowcode-remediation-batch-c.md) — BE-120：C1 动作/事件编排、C2 数据源注册/字典/远程选项、C3 节点表单与运行期只读权限、C4 物料注册中心与设计器增强、页面关联表单字段与真实全链路 E2E；含 V99/V100 双库迁移、验证结果、未验证项与回滚方式。
- [2026-12-25 低代码平台评审整改记录（批次 A + B）](./2026-12-25-lowcode-remediation-batch-ab.md) — BE-119：LC-01/02/03/04/06/07/08/10/17 与生命周期治理（发布快照/历史/差异/回滚、权限自动登记、ETag 缓存、导出导入克隆模板）；收口补齐 B3 页面菜单整合（V97）、导入导出管理页（V98）、工作流 FormRuntime 表单办理/发起、A2 运行配置；含新增接口、V95–V98 双库迁移、验证结果、未验证项与回滚方式。
- [2026-12-24 架构评审重构变更摘要（BE-118 / FE-040）](./2026-12-24-refactor-change-summary.md) — 本次重构的变更摘要：部署与配置、安全与运行时、DDD 读模型收口、聚合迁移、PostgreSQL 运行时配置化、refresh token HttpOnly Cookie、NetworkPolicy 出站收紧、容器工具链固定与 CI prebuilt；含契约变化、验证证据、未验证项与回滚方式。

- [2026-12-23 前后端全量评审整改记录（B1–B5）](./2026-12-23-full-review-remediation.md) — BE-117：`.block()` 红线白名单与守卫、AI 知识快照/归档断链/计划状态对齐、凭据去默认值、OpenAPI 1.3.1 快照与版本校验、低风险清理；BE-116 大类拆分待规划。
- [2026-12-18 低代码平台运行期元数据与表单/页面设计器后端交付](./2026-12-18-lowcode-platform-delivery.md) — BE-114：system 四层低代码 Schema 元数据（17 端点）、V93/V94 与 workflow V7 配对迁移、workflow 可空 `form_code` 关联、独立 R5 首轮 REQUEST_CHANGES 整改（by-code 仅已发布、乐观锁全链、V94 授权主键）、新的独立上下文复验 APPROVE_WITH_NITS（必须修 0 项）与单测/全量门禁证据（BE-114 已关闭）。
- [2026-12-16 Podman Compose 全栈编排实跑验证与启动缺陷修复](./2026-12-16-fullstack-compose-verification.md) — 真实 17 容器全栈（网关+6 服务+聚合/任务+Nacos+MySQL+Redis+admin-web 等，16 个带 healthcheck 容器 healthy + alloy Up）健康与端到端 HTTP 取证；修复 13 项启动/配置缺陷（含授权配置接入）（system `apex:` 缩进错位、integration 动态数据源、job 探针、compose 依赖、网关 TimeLimiter 1s、JWKS 初始重试、aggregation jwks、回填脚本 COLLATE、License 默认路径）。
- [W2：apex-generator 模板重写（2026-12-16）](./2026-12-16-w2-generator-rewrite.md) — 正式 Router/双库迁移文件直出、前端 schema 模板、默认 dry-run，生成物过 javac + ArchUnit + vue-tsc。
- [ADR-002 方案乙：五域协议层迁入业务库（2026-12-15）](./2026-12-15-adr002-interface-placement-migration.md) — auth/workflow/file/office/knowledge 共 178 个 interfaces 文件迁入业务库，修复切点硬编码与反向依赖。
- [BE-102 / BE-103 会议室预约与办公认证主体修复（2026-12-12）](./2026-12-12-be102-be103-office-identity-booking.md) — 真实包装主体、预约入库及工作区验收。
- [BE-104 办公遗留数字租户表的字符串租户收口（2026-12-12）](./2026-12-12-be104-office-legacy-tenant-code.md) — 四张表改按租户编码隔离、V12 配对迁移与双库升级回归。
- [BE-105 办公审批域操作人绑定登录用户（2026-12-12）](./2026-12-12-be105-office-approval-operator-identity.md) — 五个自助入口取登录用户，声明他人拒绝，已办缺少主体统一 401。
- [BE-052 / BE-054 / BE-057 / BE-059 解冻续作（2026-12-12）](./2026-12-12-be052-054-057-059-unfreeze.md) — 未读分页、重复验签、写入超时取证、撤销流复合游标。
- [BE-108 / BE-109 / BE-110 / BE-111 复核遗留项修复（2026-12-12）](./2026-12-12-be108-111-review-followups.md) — 平台消息写入链、审批归属校验、日历「我的」身份、死代码清理。
- [十卡关闭前独立复核与整改（2026-12-13）](./2026-12-13-close-review-ten-cards.md) — 补 R5 缺口，修复幂等键跨流程越权重放，采纳两条建议。
- [BE-098 未完成项验收复核（2026-12-11）](./2026-12-11-be098-acceptance-review.md) — 本地补测、独立复核与外部依赖的边界。
- [BE-078 日期时间改造记录](2026-12-01-be078-datetime-migration.md) — 变更、验证与发布边界。

## 子目录（历史归并）

- [fix-reports/](./fix-reports/README.md) — 原 `docs/fix-reports/`：Bug 修复报告（历史快照，只读）
- [migration/](./migration/README.md) — 原 `docs/migration/`：数据/版本迁移记录（历史归并，只读；新方案进 `docs/plans/`）

每次任务关闭、重构、缺陷修复都要留痕，供追溯与复盘。

命名：`YYYY-MM-DD-主题.md`；必含「范围 / 改动清单 / 验证证据 / 影响面 / 回滚方式」。

已登记记录：

- [2026-11-16 文档治理与目录重构](./2026-11-16-docs-governance.md)
- [2026-11-19 Podman-only 联调入口记录](./2026-11-19-podman-only-integration.md)
- [2026-11-22 设计模式 / SPI / 注释复审与整改记录](./2026-11-22-code-quality-pattern-spi.md)
- [2026-11-22 全仓对齐与图表补齐战役记录](./2026-11-22-alignment-campaign.md)
- [2026-11-22 全模块增量评审与兼容性优化](./2026-11-22-code-review-pattern-spi-lambda.md)
- [2026-11-22 全模块 Handler SpringDoc/Swagger 注解补齐](./2026-11-22-handler-annotation-completion.md)
- [2026-11-23 BE-043、BE-049 责任与租约接管](./2026-11-23-task-ownership-handoff.md)
- [2026-11-23 BE-063 Wave A 基线交接](./2026-11-23-be063-wave-a-handoff.md)
- [2026-11-23 BE-063 Wave B1 本地缓存 TTL 生命周期](./2026-11-23-be063-wave-b1-cache-ttl.md)
- [2026-11-23 BE-063 Wave B2 网关生产档熔断接线](./2026-11-23-be063-wave-b2-gateway-circuit-breaker.md)
- [2026-11-23 BE-063 Wave C1 网关断路器唯一性测试](./2026-11-23-be063-wave-c1-gateway-circuit-breaker-test.md)
- [2026-11-23 BE-063 Wave D1 Kubernetes 灰度隔离](./2026-11-23-be063-wave-d1-kubernetes-release-isolation.md)
- [2026-11-23 BE-063 Wave E 全仓门禁与报告](./2026-11-23-be063-wave-e-full-verify.md)
- [2026-11-23 BE-064 构建门禁修复](./2026-11-23-be064-build-gate-repair.md)
- [2026-11-23 BE-065 PMD 全仓规则违规修复](./2026-11-23-be065-pmd-rule-repair.md)
- [2026-11-30 BE-073 交接包（真微服务化与云原生容器化）](./2026-11-30-be073-handover.md) — S1–S5 交付清单、全部验证证据（含真实 K8s 集群与真 MySQL 92 条迁移）、未验证边界、回滚方式、R5 复核要点
- BE-063 Wave B 测试汇总与命令结果登记于 [测试索引](../06-testing/README.md)；逐波交接保留在各自记录中。

> 规则：记录只增不改；后续修正以追加段落写入，不覆盖历史结论。

| 日期 | 文档 | 说明 |
| --- | --- | --- |
| 2026-11-16 | [2026-11-16-directory-normalization.md](./2026-11-16-directory-normalization.md) | 目录规范化：docs 总览表 + 7 个 README + check-doc-layout.sh（BE-034） |
| 2026-11-16 | [2026-11-16-tech-debt-reverify.md](./2026-11-16-tech-debt-reverify.md) | BE-001/BE-017 复核（均已闭合）+ mvnd 守护进程故障与 mvn 回退 |
| 2026-11-16 | [2026-11-16-github-remote-onboarding.md](./2026-11-16-github-remote-onboarding.md) | GitHub 远端接入记录：两仓 `origin` 配置与验证 |
| 2026-11-16 | [2026-11-16-governance-alignment-remediation.md](./2026-11-16-governance-alignment-remediation.md) | 治理评审整改执行记录（BE-020 / FE-015） |
| 2026-11-16 | [2026-11-16-tech-debt-be001-be017.md](./2026-11-16-tech-debt-be001-be017.md) | 技术债收口：BE-001 图表补导出 + BE-017 日志注解化 |
| 2026-11-17 | [../specs/2026-11-17-integration-contract-repair.md](../specs/2026-11-17-integration-contract-repair.md) | BE-036 联调修复：审批 JDBC 租户传播与作用域、菜单空集合全量、授权快照未知字段容忍（受影响模块测试全绿） |
| 2026-11-18 | [2026-11-18-javadoc-review-campaign.md](./2026-11-18-javadoc-review-campaign.md) | BE-041 全仓 Javadoc 评审：doclint 78→0 告警、53 文件纯注释修复、三批测试全绿（BE-041） |
| 2026-11-18 | [2026-11-18-multi-agent-governance.md](./2026-11-18-multi-agent-governance.md) | BE-042 多智能体并行协作治理：R0 租约、并行准入、worktree 隔离、标准交接、独立复核与逐个集成；R5 增量复审通过并关闭 |
| 2026-11-19 | [2026-11-19-podman-only-integration.md](./2026-11-19-podman-only-integration.md) | BE-043 Podman-only 联调入口、前端容器健康检查及当前本机 Podman 服务阻塞 |
| 2026-11-22 | [2026-11-22-code-quality-pattern-spi.md](./2026-11-22-code-quality-pattern-spi.md) | BE-044 全仓设计模式 / SPI / 注释复审：存储与连接器 SPI 发现加固、MQ 默认处理器让位、向量响应校验、9 处失真注释修正；Wave G、独立 R5 `APPROVE` 与 45/45 全量验证完成；代码提交 `43e33baf`、治理收尾 `8d8dc31c`，任务已关闭 |
| 2026-11-22 | [2026-11-22-alignment-campaign.md](./2026-11-22-alignment-campaign.md) | BE-045~BE-048 全仓对齐与图表补齐：指南/测试文档对齐、既有图核对（无 _v2）、新增 130–145 共 16 张双源图、Javadoc 归零与规则文档/扫描脚本修复；门禁与全量 verify 见记录 §5 |
| 2026-11-22 | [2026-11-22-code-review-pattern-spi-lambda.md](./2026-11-22-code-review-pattern-spi-lambda.md) | BE-049 全模块增量评审：SSO/搜索分派收敛、内部端点错误映射去重、撤销缓存保留期修正、数据权限 OR 括起、Outbox 抢占校验、SPI 真实描述符测试、测试报告生成链修复 |
| 2026-11-23 | [2026-11-22-handler-annotation-completion.md](./2026-11-22-handler-annotation-completion.md) | BE-060 全模块 Handler SpringDoc/Swagger 注解补齐：10 模块 Router/Handler/DTO 四档覆盖率 100%、扫描脚本从单模块扩到全模块并新增写操作 requestBody 检查、4 个既有契约测试全绿、HTTP 契约零变化 |
| 2026-11-28 | [2026-11-28-be066-alignment-campaign.md](./2026-11-28-be066-alignment-campaign.md) | BE-066 全仓文档/脚本/配置/图表对齐与增强：四切片评审修复（模块/API/配置/脚本索引）、时序图 90/91 `_v2` 成对修订、9 个历史件补横幅、脚本索引补 governance、新登记工单 BE-067~070 |
| 2026-11-28 | [2026-11-28-be067-070-remediation.md](./2026-11-28-be067-070-remediation.md) | BE-067~070 跟进修复（先规格后动手）：interests 死白名单/Sentinel 死规则清理（43→42 连带同步）、aggregation todo 前缀死键迁移 + 哨兵值绑定测试、system prod 管理端口 8081→8083、根级 monitoring/ 重复目录删除；新登记 BE-071 |
| 2026-11-28 | [2026-11-28-be071-sentinel-baseline-audit.md](./2026-11-28-be071-sentinel-baseline-audit.md) | BE-071 Sentinel 静态基线全量审计：逐条路由字面量证据（流控 8 存活/34 死、降级 2/16），SentinelConfig 手术 + 模板 JSON 同步 + 计数终值 8/2 回写五处活文档 + 13/44 号图 `_v2` 成对重绘；sentinel-rules.json 种子文件列为后续观察项 |
| 2026-11-28 | [2026-11-28-be072-sentinel-seed-and-templates.md](./2026-11-28-be072-sentinel-seed-and-templates.md) | BE-072 动态种子对齐 + 模板遮蔽修正：种子重写为真路径规则；发现 `PATH_VARIABLE_TEMPLATES` 残留 9 退役模板且 {userId} 模板通配遮蔽 user/info/list 两条规则（从未可命中），裁剪模板清单并收敛为 6 限流/2 降级；fixture 按真实语义固化 |
| 2026-12-02 | [2026-12-02-be079-platform-operations-execution.md](./2026-12-02-be079-platform-operations-execution.md) | BE-079 微服务中台成熟度评审方案执行记录：P0 SLO 告警接线、P1 契约门禁前置（路径 B）、P2 版本映射与构建级演练、P3 生命周期流程落地及运行级闭环实证 |
| 2026-12-02 | [2026-12-02-be081-ci-baseline-repair.md](./2026-12-02-be081-ci-baseline-repair.md) | BE-081 CI 红基线修复：5 类既有 CI 失败（spotless/SpringDoc/网关断言/Integration 初始化 DB/OWASP）逐层修复，零门禁放宽；CI 三 job + Security Scan 全绿，NVD_API_KEY 接线闭环；独立 R5 `APPROVE_WITH_NITS`（无必须修项），任务已完成 |
| 2026-12-03 | [2026-12-03-be083-docs-config-alignment.md](./2026-12-03-be083-docs-config-alignment.md) | BE-083 文档/脚本/配置与代码实现对齐：图表基线三方统一为 2026-12-03 实测（271 SVG / 92 MMD）、services-bom 计数 10→11 运行模块 / 13→14 继承子项目五处活文档对齐、verify-docs.sh 门槛更新、ai-knowledge 私有目录指针改写；全量 verify 45/45 SUCCESS（6723 用例 0 失败）并归档新测试报告 |
| 2026-12-03 | [2026-12-03-be084-directory-compliance.md](./2026-12-03-be084-directory-compliance.md) | BE-084 目录规划合规整改：零文件移动，孤岛 498→479（登记 19 项、豁免桶逐桶举证）、目录总览/scripts/config 核查结论留证、BE-083 潜在私有路径残留 2 处白名单补登；门禁全绿（refs 0 / verify-strict 0 / layout 0 / 链接 4198 条 0 断裂） |
| 2026-12-05 | [2026-12-05-be087-delivery-compliance.md](./2026-12-05-be087-delivery-compliance.md) | BE-087 项目交付合规评审与整改：43 项不符合与缺失（P1 19）整改 42 项、1 项转 BE-088，另登记 BE-089 / BE-090；交付文档集九篇对齐、治理规范 v1.3 与门禁脚本修复（预检哈希重钉、数据所有权终态判表与注释剔除）、`release.sh` 打包缺陷与真实密钥文件剔除、交付包校验脚本、Helm 模板加固与 values-dev 修正、门面文档与 CI / GitHub 配置补齐；门禁、发布包、Helm 与全量 verify 证据见记录 §5，未验证项与复核状态见 §6 / §8（独立 R5 因额度耗尽未出结论，取证台账归档 `docs/reviews/`） |
| 2026-12-08 | [2026-12-08-be088-be090-gateway-ownership-and-build-profile.md](./2026-12-08-be088-be090-gateway-ownership-and-build-profile.md) | BE-088 网关访问日志库所有权收口 + BE-090 构建档位标识全覆盖：网关新增自有 Flyway 迁移链（与 system V60/V87 幂等并存，不删已执行迁移）、引入 JDBC + Flyway 仍保持 WebFlux、门禁登记 `sys_gateway_access_log` 共享表；档位标识下沉到 `apex-common`，发布包校验第 2 项覆盖 8/8；执行中修复 test-support JAR 携带迁移脚本撞 office 双库测试版本的回归（4/4 复绿） |
| 2026-12-08 | [2026-12-08-be095-timeout-scan-index.md](./2026-12-08-be095-timeout-scan-index.md) | BE-095 超时扫描租户枚举索引评估与落地：真实 mysql:9.0 / postgres:15 + 仓库内迁移脚本、两表各 20 万行 2000 租户、两轮数据分布 EXPLAIN 取证；`iot_command` 新增 `(tenant_id, status)`（MySQL 1820→108ms / 156→66ms，计划转 Covering index skip scan；PG 转 Index Only Scan 高占比改善、低占比持平），`wf_task` 经实测判定无需加索引（MySQL 优化器不选、PG 仅 10%）；含「第一轮 40% 分布高估 PG 收益」的方法学教训 |
| 2026-12-08 | [2026-12-08-be096-openapi-map-inference.md](./2026-12-08-be096-openapi-map-inference.md) | BE-096 修 master 镜像构建偶发失败：`OpenApiDocumentationCustomizer` 的 `Map.ofEntries` 在 61 个 `Map.entry` 下依赖目标类型传播做泛型推断，javac 在并发/不同推断顺序下退化为求最小上界，报 `Class<RoleDTO>` 与 `Class<PermissionDTO>` 冲突；同 run 内其他 job 编译同一源码成功、`rerun` 后也成功，确证为偶发。给 95 处 `Map.entry` 加显式类型参数 `Map.<String, Class<?>>entry(...)`，零语义变化；本地 enterprise 档编译 + spotless 0 违规 + 1826 用例 0 失败、CI 同版镜像 JDK 21.0.12.1 内同样通过 |
| 2026-12-09 | [2026-12-09-incident-modified-applied-migration.md](./2026-12-09-incident-modified-applied-migration.md) | **事故**：处置 R5 nit 时改写了已推送三支的 integration V4 迁移文件，Flyway checksum 漂移（PG `9061dda3→4572c733`、MySQL `a0c945bf→b042cd14`），已执行过旧字节的库升级后会 `Migration checksum mismatch` 导致 integration-service 起不来；R5 实测复现后执行者 `git checkout 5ac7512e` 逐字节回退，「PG 幂等」改为纯文档说明；治理规范 §7 新增第 6 条「已发布迁移文件视为只读（checksum 含注释）」固化教训 |
| 2026-12-10 | [2026-12-10-be064-be074-be076-rerun-evidence.md](./2026-12-10-be064-be074-be076-rerun-evidence.md) | BE-064 握手用例 1/1；BE-074 的 V92 迁移与成功启动为两次尝试；BE-076 取得组件级运行证据。后补独立裁决、锁表种子与回滚边界见 [12-11 交接](./2026-12-11-be098-acceptance-review.md)，不以局部证据关卡 |
| 2026-12-16 | [2026-12-16-fullstack-compose-verification.md](./2026-12-16-fullstack-compose-verification.md) | 全栈编排实跑验证（BE-113）：17 容器（16 个带 healthcheck 的容器 healthy + alloy Up）、Nacos 8 服务、7 库 Flyway 成功；端到端登录/菜单/工作流/待办/总览/通知/job 经网关 200；修复 9 项启动缺陷（system apex 缩进错位与 jwks、integration 动态数据源、job 健康探针、compose nacos healthy 依赖与 job 200 探针、网关 TimeLimiter 默认 30s、JWKS 初始退避重试、aggregation jwks、backfill COLLATE/库限定） |
| 2026-12-19 | [2026-12-19-be115-platform-remediation.md](./2026-12-19-be115-platform-remediation.md) | BE-115 多租户默认值与构造器注入、低代码分页租户下推、字段级 @Value 红线与 DDD 七业务库守卫（子域感知）、低代码 dataSource 白名单、交付文档/评审/全量验证报告同步（R5 首轮 REQUEST_CHANGES → 整改 → 复验 APPROVE_WITH_NITS，必须修 0） |
| 2026-12-24 | [2026-12-24-be116-split-large-classes.md](./2026-12-24-be116-split-large-classes.md) | BE-116 后端 8 个千行大类拆分（OpenAPI 配置/文档定制、GeneratorWizardService、AuthService、SamlProtocolAdapter、MonitorMetricsCollector、RemoteApiClient、TokenV42Recover）逐文件提交，公开签名与契约不变，单测/spotless/OpenAPI 语义核对通过 |
| 2026-12-29 | [2026-12-29-fullstack-e2e.md](./2026-12-29-fullstack-e2e.md) | BE-123/FE-044 全功能前后端真实联调：修复文件租户上下文、Long ID 序列化、开放应用/连接器租户、聚合权限主体、搜索租户编码、JWT/安全/会话配置 DTO 租户类型及认证中心令牌登出；隔离全栈 24 通过 / 5 外部 BLOCKED |


| 2026-12-30 | [2026-12-30-two-repo-middle-platform-refactor.md](./2026-12-30-two-repo-middle-platform-refactor.md) | BE-124 / FE-045 双仓中台化零风险重构：契约/路由快照、低代码四层边界、fail-closed 回归、前端平台内核/域路由注册表/边界与契约门禁；独立 R5 复验通过，R0 已分批集成（全仓 clean verify 45/45 通过）；含验证证据与回滚 |

## 同层文档索引（2026-12-26 补登）

- [2026-12-24-architecture-remediation.md](./2026-12-24-architecture-remediation.md)
