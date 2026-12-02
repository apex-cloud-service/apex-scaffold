# BE-073 / BE-063 / BE-078 合入后复核报告（2026-12-02）

> **性质声明**：本报告由**执行者自身**完成，属「自审」而非治理要求的独立 R5。
> 依据 AGENTS.md §0.9.5，独立 R5 必须由**未参与执行的实例**出具；本报告可作为
> 独立复核者的输入材料，**不能替代** R5 结论，任务卡状态保持「待复核」。
> **范围**：`apex-scaffold` `4eeda335..7748370b`（BE-073 数据收敛与云原生、BE-063 韧性、BE-078 时间迁移）。

## 1. 复核项与结论

| # | 复核项 | 方法 | 结论 |
| --- | --- | --- | --- |
| 1 | V92 两方言删除清单是否一致 | 统计 `DROP TABLE/VIEW IF EXISTS` | **通过**：MySQL 32 表 + 1 视图，PostgreSQL 32 表 + 1 视图，完全一致 |
| 2 | 历史迁移是否被改写 | `git diff --name-status` 过滤 `db/migration/**` | **通过**：仅新增（V66/V92/V11），无 `M`/`D` |
| 3 | office V11 两方言成对 | 列目录 | **通过**：mysql/postgresql 各一份 |
| 4 | 文档仓储是否全部过租户边界 | 逐个读 `DocumentInfoRepositoryImpl` | **通过**：所有方法经 `scoped()`，内部强制 `DocumentTenant.requireCurrent()`，缺失即 `FORBIDDEN`（fail-closed） |
| 5 | 被删表是否仍被代码消费 | 31 张表逐表 grep `@TableName`/字符串 | **通过**：仅 `oauth2_registered_client`、`oauth2_authorization_consent` 两处，均在 `apex.features.system-oauth2-endpoints` 默认关闭的端点组内 |
| 6 | `features.cache=false` 是否缺 Bean | 逐类查 `@ConditionalOnProperty` + 强依赖点 | **发现缺陷并已修**：`CacheService`/`CacheConsistencyPort`/`AuthorizationCache` 三处强依赖，已补 NoOp 实现（`626f1ea0`、`7748370b`） |
| 7 | `MailService` 构造点是否适配 | 全仓 `new MailService(` | **通过**：仅 `ChuanglanSmsConfig` 一处，已在 `009dafc9` 对齐 `ObjectProvider` |
| 8 | K8s securityContext | 读 `deployment.yaml` | **通过**：`runAsNonRoot`/`runAsUser:10001`/`allowPrivilegeEscalation:false`，无 privileged |
| 9 | K8s NetworkPolicy | 读 `network-policy.yaml` | **发现限制并已记录**：egress 基础设施段只限端口不限目标；已在文件内注明生产收紧方式（namespaceSelector 或 ipBlock） |
| 10 | 敏感信息入库 | 扫 diff 中的 password/secret/私钥 | **通过**：唯一命中为集成测试自签口令 `"integration-only"` 与脚本占位符 |
| 11 | `DocumentTenant` 正则是否与 system 侧一致 | 对比 `TenantAspect` | **差异已记录**：office 侧不收点号（更严格，仅做等值匹配）；已在代码注释说明放宽条件与回归要求 |

## 2. 测试证据（本次实际执行）

| 测试 | 结果 |
| --- | --- |
| `SystemV92ConvergenceIntegrationTest` | 4/4（MySQL 9 + PG 15，V91→V92 与空库直达、checksum 前缀不变、重复 migrate 零动作） |
| `AuthConfigRouterTest` | 2/2（主路由含 12 条端点、别名独立受开关） |
| `OpenAppAdminServiceTest` | 15/15 |
| `CacheDisabledFallbackTest` | 2/2 |
| `NoOpAuthorizationCacheTest` | 2/2 |
| `mvnd -pl :apex-system,:apex-auth-service -am package` | BUILD SUCCESS |
| `verify-docs.sh --strict` | 0 项 |

## 3. 建议独立 R5 重点复核的三项

1. **V92 是否应拆分**：当前把「删业务孤儿表」与「删旧 OAuth2 表」放在同一版本。若某环境需要保留 OAuth2 表但清理 workflow/office 孤儿表，则需拆成 V92 + V93。当前无此需求，但属可预见的分歧点。
2. **`DocumentTenant` 正则收紧**：确认未来不会引入含点号的租户编码；若引入需同步放宽并补回归。
3. **K8s egress 收紧**：需按实际基础设施拓扑补 `namespaceSelector` 或 `ipBlock`，并在真实集群验证「可连通 DB/Redis/Nacos、不可访问未授权网段」。

## 4. 未验证边界

- 真实 K8s 集群：`check-k8s-cluster.sh` 报集群不可达（context `orbstack`），Helm/NetworkPolicy 未实机验证。
- 生产库 V92 执行：本地无生产凭据，见 [生产发布手册](../05-operations/system-v92-production-runbook.md)。
