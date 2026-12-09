# 2026-12-09 非环境原因未完成项排查与处置

## 1. 背景

上一轮把 9 张待复核卡判为「需外部环境（真实平台凭据 / 中间件容器栈 / K8s 集群）」。
业主追问：**是否还存在非环境原因导致的未完成项**。本文是全面排查结果。

## 2. 排查方法

| 步骤 | 做法 |
| --- | --- |
| 1. 任务盘 | 列出所有非「已完成/搁置」状态的卡 |
| 2. 记录扫描 | 在全仓 `docs/records/` 与 `docs/reviews/` 中 grep `未修 / 遗留 / 未处置 / 未做 / 待补 / 另立任务 / 留给后续`，逐条判断是环境原因还是可动手 |
| 3. 产物实证 | 对每条声称的代码/配置/迁移做 grep/ls 验证，不采信记录自述 |
| 4. 门禁负向验证 | 对修补的门禁做「注入缺陷应失败」测试，确认不是摆设 |

## 3. 发现并修复（5 项，全部非环境原因）

### 3.1 `BootAllApplication` javadoc 与代码行为相反

| 项 | 内容 |
| --- | --- |
| 位置 | `apex-applications-parent/apex-boot-all/.../BootAllApplication.java` |
| 原 javadoc | 「启用域由 `apex.boot-all.domains` 声明；**未声明时不启动任何域**」 |
| 实际行为 | `BootAllDomains.resolve("")` 返回 `List.of(Domain.values())`，即**返回全部域**；且 `BootAllDomainsTest` 已用 `hasSize(6)` 锁定该行为 |
| 性质 | 文档与代码**语义相反**，且 `resolve()` 自己的 javadoc 写的是「空白时返回全部域」——同一模块内两处 javadoc 互相矛盾 |
| 处置 | 改为「未声明（空白）时启用全部域」，并注明全量装配的风险与拆分部署仍是生产默认 |

> 该问题在 `docs/records/2026-11-22-alignment-campaign.md` 中记为「零代码改动红线内未修，留给后续任务」，此后无人跟进。

### 3.2 `KnowledgeServiceApplication` javadoc 端口错误

| 项 | 内容 |
| --- | --- |
| 原 javadoc | 「端口 8099」 |
| 实际配置 | `application.yml` 为 `${SERVER_PORT:${KNOWLEDGE_PORT:8100}}` |
| 根因 | 8099 被 XXL 控制台占用（仓库多处文档已注明），服务改用 8100，但类注释未同步 |
| 处置 | 改为 8100，并注明不用 8099 的原因 |

### 3.3 BE-060 遗留①：DTO 扫描器遗漏 4 个业务库

| 项 | 内容 |
| --- | --- |
| 问题 | `check-springdoc-annotations-v2.sh` 的 `MODULE_ROOTS` 未覆盖 `apex-auth`(23) / `apex-workflow`(6) / `apex-file`(20) / `apex-office`(9) 共 **58 个 DTO**。它们当时全部有 `@Schema` 故不产生红灯，但**未来回归不会被发现** |
| 处置 | 补入 4 个模块路径 |
| 效果 | DTO 统计 **212 → 270**（+58，与记录数字精确吻合），仍 100%，exit 0 |

### 3.4 BE-060 遗留②：第 4 项检查对 6 个 auth Router 完全跳过

| 项 | 内容 |
| --- | --- |
| 问题 | auth 的 `AuthenticationRouter` / `MfaRouter` / `RoleRouter` / `PermissionRouter` / `AuthConfigRouter` / `AuditLogRouter` 用「`@RouterOperation` 内联 `requestBody = @RequestBody(...)`」声明，**没有 `beanMethod` 绑定**；而脚本的 `pairs` 提取只认 `beanMethod`，导致这些 Router 的写端点整体未被检查 |
| 额外发现 | 内联声明的实际写法是 `requestBody =` 与 `@RequestBody(` **分处两行**，单行正则会漏匹配 |
| 处置 | ①新增「内联 requestBody」识别分支（跨行匹配，用 `tr '\n' ' '` 压平后匹配）；②补「纯路径参数端点」豁免——按 AGENTS 判据，像 `POST /auth/v1/logout/{userId}` 这种只取路径变量、成功返回空响应体的端点**不应**带 requestBody，不算缺失 |
| 效果 | 写端点统计 **60 → 85**（+25 个此前完全未检查），最终 **85/85 = 100%**，exit 0 |
| 负向验证 | 删掉 `MfaRouter` 的一个 `requestBody` 声明 → 门禁立即失败（84/85），恢复后通过 |

### 3.5 `LocalIdempotentCache` 三段 javadoc 标题全部重复

| 项 | 内容 |
| --- | --- |
| 位置 | `apex-shared-parent/apex-infrastructure-cache/.../LocalIdempotentCache.java` |
| 问题 | 同一 javadoc 块内连续三段 `<h2>职责范围</h2>`，但内容分别是「职责 / 适用场景 / 限制」——标题复制粘贴错误 |
| 附带发现 | 该类在生产代码中**零消费方**（全仓 grep 确认） |
| 处置 | 三个标题分别改为「职责范围 / 适用场景 / 限制」，并补「当前状态：暂无消费方，属预留降级实现」 |

另对 `office-service` 的 `MessageUtils` 补了准确的现状说明：它注释提到「由 Locale 过滤器写入 Context」，
而 `LocaleWebFilter` 实际位于 `apex-system` 模块，office-service 自身**无生产消费方**。

## 4. 发现但**不**在本轮修改（登记为 BE-097）

### Javadoc `<h2>` 标题批量重复：255 个文件、416 处

全仓扫描发现这是**系统性**问题，不止 `LocalIdempotentCache` 一处：

| 重复标题 | 涉及文件数 |
| --- | ---: |
| `设计说明` | 186 |
| `职责范围` | 97 |
| `线程安全性` | 6 |
| `使用示例` | 4 |

抽样确认属同一类复制粘贴缺陷：相邻两段标题相同但内容分属不同主题
（标「职责范围」的段落实际是核心能力或安全机制；标「设计说明」的段落实际是适用场景、字段说明或方案对比）。

**为何不当轮修**：

1. 纯注释问题，不影响功能、不违反任何门禁——doclint 只校验标签有效性（`@param`/`@throws`/引用是否存在），**不校验标题语义是否贴合内容**；
2. 416 处改写需**逐处读内容**判断「这段真正该叫什么标题」，机械正则替换必然出错；
3. 无任务卡覆盖，按 AGENTS「只修改任务相关内容」不应顺手把改动面从 3 个文件扩到 255 个。

已登记 **BE-097**（P3），处置建议：按模块分批（每批 ≤30 文件）、逐段定标题、
每批跑 `spotless:check` + `javadoc:javadoc -Ddoclint=missing` 复验，**禁止纯正则批量替换**。

## 5. 排查中排除的项（非缺陷）

| 项 | 结论 |
| --- | --- |
| `scan-javadoc-issues.sh` 默认路径失效 | **已在 BE-048 修复**（默认值改为 `apex-*/apex-*/src/main/java`），本轮不设环境变量实跑 0 问题。旧记录的「另立任务」已过时 |
| PMD 的 375 处 XPath 迭代诊断 | p3c-pmd 规则集自身使用 PMD 弃用属性的告警，改它需动上游规则源码；`BUILD SUCCESS` 不受影响 |
| PMD 门禁是否真的生效 | **有效**：注入 `Bad_Method_Name()` 后立即 `BUILD FAILURE` 并报出 `LowerCamelCaseVariableNamingRule`。此前误以为「通过」，是因为我选错了测试规则（`@Autowired` 不在 p3c 规则集内，属 `audit-backend-rules.sh` 职责） |
| BE-064 的 PMD/ASM 兼容 | 技术内容真实存在于 `pom.xml`（ASM 9.6 + `pmd.targetJdk=20`）；缺的是「任务专属集成提交 + 整包最终 R5」，属流程而非技术缺口 |

## 6. 验证

| 检查 | 结果 |
| --- | --- |
| SpringDoc 门禁 | Router 77/77、Handler 516/516、DTO **270/270**、写操作 **85/85**，全 100%，exit 0 |
| SpringDoc 门禁负向验证 | 删一个 `requestBody` → 失败（84/85） |
| PMD 门禁负向验证 | 注入命名违规 → `BUILD FAILURE` + 精确报出规则名 |
| `spotless:check`（改动模块） | 0 违规 |
| 全量 `mvnd -T4 -B clean verify` | 见 §7 |
| `verify-docs.sh --strict` / `check-doc-links.sh` | 见 §7 |

## 7. 全量门禁与 CI

| 检查 | 结果 |
| --- | --- |
| `mvnd -T4 -B clean verify` | **45 / 45 SUCCESS，0 FAILURE** |
| 测试用例 | **6732 个，0 失败 / 0 错误 / 34 跳过**（1385 份 surefire + failsafe XML） |
| SpringDoc 门禁（扩展后） | Router 77/77、Handler 516/516、DTO 270/270、写操作 85/85，全 100%，exit 0 |
| `spotless:check`（改动 4 模块） | 0 违规 |
| `verify-docs.sh --strict` | 0 项问题 |
| `check-doc-links.sh` | 4521 链接 0 断裂 |

**负向验证汇总**（证明门禁不是摆设）：

| 注入的缺陷 | 门禁反应 |
| --- | --- |
| 删 `MfaRouter` 的一个 `requestBody` 声明 | SpringDoc 门禁失败（84/85） |
| 新增 `Bad_Method_Name()` 方法（违反 lowerCamelCase） | PMD `BUILD FAILURE` + 报出 `LowerCamelCaseVariableNamingRule` 与行号 |

> 附带纠正一个我自己的误判：最初用「注入 `@Autowired` 字段」测 PMD，结果通过，一度以为 PMD 门禁失效。
> 实际是 `@Autowired` **不在 p3c 规则集内**（那是 `audit-backend-rules.sh` 的职责），换用 p3c 确实存在的
> 命名规则后立即失败。教训：负向验证必须选**该门禁真正覆盖**的缺陷类型。

## 8. 结论

**本轮排查出 5 项非环境原因的未完成项，全部处置完毕**；另有 1 项系统性问题（Javadoc 标题重复）
因改动面过大（255 文件）登记为独立任务 BE-097 而非顺手改。

余下 9 张待复核卡的阻塞**确实是环境原因**：它们要求真实平台凭据下创建日历、真实 Seata TC 写
`distributed_lock`、真实网关 18 接口联调、真实 K8s 集群演练——这些不是代码缺陷，本地无法伪造证据。

## 9. 相关

- 任务盘：[project-tasks.md](../tasks/project-tasks.md)（新增 BE-097）
- 上一轮：[2026-12-09-remaining-9-static-artifact-check.md](./2026-12-09-remaining-9-static-artifact-check.md)