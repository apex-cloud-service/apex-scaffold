# 能力目录（中台能力运营）

本页是中台"能力目录"的**文档侧呈现**，与代码侧单一数据源
[CapabilityCatalog](../../apex-components-parent/apex-system/src/main/java/com/apex/scaffold/application/capability/CapabilityCatalog.java)
以契约测试对齐（`CapabilityCatalogDocContractTest`：本页能力表与代码登记的能力编码、
归属中心、提供组件、负责人、版本、消费方、SLO、生命周期及开放 scope 必须完全一致，任一侧变更未同步即测试失败）。

## 1. 能力清单

租户可订阅的能力以套餐 `features` JSON 声明（见租户套餐管理）。全量订阅只由
`unbounded=true` 表达；`unbounded=false` 且 `features` 为空表示**未订阅任何能力**，
不以空集合兜底为全量（配置缺失时按拒绝处理并在网关与服务侧记录告警日志）。开放 scope
属技术授权范围，与套餐订阅同时生效（scope 允许 + 租户已订阅能力，调用才成功），见
[开放平台接入契约](../03-api/open-platform-integration.md)。

> **消费方口径（BE-079，2026-12-02）**：本目录当前为**平台内部能力目录**——§1 表格
> "消费方"列登记的是平台自身运行模块（内部复用），截至 2026-12-02 仓内**无独立/外部
> 消费者接入记录**；开放 scope 门禁机制已就绪，但外部消费实证待业务侧真实接入后补登
> （方案决策 D2 走路径 B：先收窄口径，避免文档夸大中台定位）。

| 能力编码 | 能力名称 | 归属中心 | 提供组件 | 负责人 | 版本 | 消费方 | SLO | 生命周期 | 开放 scope | 计量维度 | 说明 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| identity-auth | 统一认证与授权 | 认证授权中心 | apex-auth | 认证授权负责人 | 1.3.1 | apex-gateway, apex-auth-service | 99.9% 可用性 | active | open:user:read | 调用次数 | 登录、令牌签发/轮换/撤销、OAuth2 授权、consent、MFA |
| user-org | 用户与组织 | 用户组织中心 | apex-system | 用户组织负责人 | 1.3.1 | apex-system-service | 99.9% 可用性 | active | open:user:read | 调用次数 | 用户、部门、岗位、角色与菜单权限 |
| workflow | 工作流 | 工作流中心 | apex-workflow | 工作流负责人 | 1.3.1 | apex-workflow-service | 99.9% 可用性 | active | open:workflow:read, open:workflow:write | 调用次数 | DAG 流程定义、实例推进、任务审批 |
| file-storage | 文件与对象存储 | 文件中心 | apex-file | 文件中心负责人 | 1.3.1 | apex-file-service | 99.9% 可用性 | active | open:file:read, open:file:write | 调用次数, 存储用量 | 上传/分片/下载、分享、五后端存储 |
| office-message | 统一消息与协同 | 消息中心 | apex-office | 消息中心负责人 | 1.3.1 | apex-office-service | 99.9% 可用性 | active | open:message:send | 调用次数, 消息量 | 站内信、办公平台 IM、通知模板与投递 |
| tenant-governance | 租户治理 | 租户治理中心 | apex-system | 租户治理负责人 | 1.3.1 | apex-system-service | 99.9% 可用性 | active | 无 | 调用次数 | 租户目录/生命周期/套餐/配额/租户级配置 |
| integration-connector | 系统集成连接器 | 集成中心 | apex-integration | 集成中心负责人 | 1.3.1 | apex-integration-service | 99.9% 可用性 | active | 无 | 调用次数 | 外部系统连接器、凭据、出站重试、入站 webhook |
| iot-device | 物联网设备接入 | 集成中心 | apex-integration | 集成中心负责人 | 1.3.1 | apex-integration-service | 99.9% 可用性 | active | 无 | 调用次数, 设备数 | 设备注册/认证、遥测上行、命令下行、规则引擎 |

## 2. 计量维度口径

用量查询 API：`GET /api/v2/capability-usage`（权限码 `capability:usage:read`，
见 `CapabilityUsageHandler`）。各维度数据来源：

| 维度 | 来源 | 说明 |
| --- | --- | --- |
| 调用次数 | `sys_operation_log` 按 `request_uri` 前缀聚合 | 时间段指标；前缀映射见 `apex.capability-usage.mappings` |
| 存储用量 | file 内部端点 `/internal/v1/file/stats` | 存量指标（当前值，非时间段） |
| 设备数 | integration 内部端点 `/internal/v1/iot/devices/stats` | 存量指标；需显式 `tenantId` 参数 |
| 消息量 | office 内部端点 `/internal/v1/office/messages/stats` | 存量指标；需显式 `tenantId` 参数 |

- 存量维度仅在查询指定**单个租户**时填充；平台全量视角（不指定租户）仅返回调用次数。
- 存量维度数据源不可达时对应字段返回 `null`（按源降级，不影响调用次数）。
- 只读计量，不做计费（方案 D2/D4 明确不做项）。

## 3. 能力与组件的关系

- 每个能力由一个组件（业务库）承载，组件经 C7 组件化入口
  （`*ComponentAutoConfiguration` + `apex.component.<name>.enabled`）可拔插，
  组合部署与拆分部署拓扑见[部署架构](./architecture-overview.md)。
- 一个组件可承载多个能力（如 `apex-integration` 同时提供
  `integration-connector` 与 `iot-device`，两者可独立订阅）。
- 能力的开放 scope 登记在认证中心
  [OpenAppScopes](../../apex-components-parent/apex-auth/src/main/java/com/apex/scaffold/auth/openplatform/OpenAppScopes.java)；
  网关按路由元数据 `metadata.open-api.capability` 做租户订阅门禁，服务侧按同一
  `CapabilityGate` 判定做二次校验。

## 4. 变更流程

新增/调整能力时同步修改三处，契约测试保证一致：

1. 代码侧目录：`CapabilityCatalog#buildCatalog` 登记一行；
2. 本页 §1 表格同步一行；
3. 涉及开放能力时在 `OpenAppScopes` 登记对应 scope，并在网关
   `/open-api/**` 路由元数据声明 capability 与 read/write-scopes；
4. 涉及 SLO 数值变更时同步告警阈值文件 `config/monitoring/prometheus/capability-slo.rules.yml`（见 §5）；
5. 能力版本必须与根 POM 发布版本一致（单 reactor 单版本模型），生命周期仅允许
   `active`/`deprecated`/`retired`（语义见 §6）；以上两项由
   `CapabilityCatalogGovernanceContractTest` 守护，文档 §1 表格与代码目录同样由
   `CapabilityCatalogDocContractTest` 守护。

## 5. SLO 可用性度量与告警（BE-079）

§1 表格中的 SLO 数值从"文档声明"接线为可计算、可告警：

- **数据源**：各服务 `/actuator/prometheus` 暴露的 `http_server_requests_seconds_*`
  （Spring Boot/Micrometer 标准指标，按 `job` 区分服务，抓取配置见
  `config/monitoring/prometheus/prometheus.yml`）。
- **能力 → 服务映射**：能力告警 job = 提供组件 + `-service`
  （如 identity-auth → `apex-auth-service`；tenant-governance 与 user-org 同属
  `apex-system-service`；iot-device 与 integration-connector 同属
  `apex-integration-service`）。
- **告警规则**：`config/monitoring/prometheus/capability-slo.rules.yml` —— 每能力一条
  `CapabilitySloBreach*` 告警，5m 窗口 5xx 错误率超过 `1 - SLO`（99.9% → 0.001）持续
  5m 触发，携带 `capability`/`slo` 标签。无 5xx 序列时无告警（静默 = 健康）。
- **看板**：Grafana 看板 `capability-slo-dashboard.json`（容器栈随
  `config/monitoring/podman-compose.yml` 自动挂载置备）。
- **守护**：`CapabilityCatalogGovernanceContractTest#sloAlertRulesMatchCatalog` 校验规则文件与能力目录的编码、job、
  阈值三者一致，任一侧变更未同步即测试失败。
- **边界**：规则为配置级接线；真实 `/actuator/prometheus` 端点的指标暴露需服务启动后
  验证（见 `docs/05-operations/reactor-netty-metrics-guide.md` 的同款口径）。低流量场景下
  5m 窗口少量失败请求即可触发告警（当前无最小样本量护栏），接入真实流量后按需评估。

## 6. 生命周期与变更评审流程（BE-079）

**生命周期取值**（由 `CapabilityCatalogGovernanceContractTest` 守护）：

| 取值 | 语义 | 目录呈现 |
| --- | --- | --- |
| `active` | 正常提供，可订阅可调用 | 当前八项能力 |
| `deprecated` | 仍可调用但不再演进，必须提供替代指引与退役日期 | 保留展示 + 标注替代能力编码 |
| `retired` | 已下线，拒绝订阅与调用 | 从可订阅列表移除，保留历史条目至少一个发布周期 |

**变更评审流程**（任何能力新增/SLO 调整/生命周期流转）：

1. 变更发起人（能力负责人）在 `docs/specs/` 出规格（影响能力、SLO 依据、消费者影响、回滚方式）；
2. 评审通过后按 §4 变更流程同步代码目录、文档表格、scope 与告警阈值四处；
3. 契约测试（文档契约 + 治理契约）全绿后随所属发布波次发布；
4. `retired` 流转必须在规格中列明存量订阅租户清单与迁移完成证据。

> **负责人实名化（决策 D5）**：§1 "负责人"列暂为角色占位名（如"认证授权负责人"），
> 实名名单待业主提供后替换，本节流程中的"能力负责人"以实名名单为准。
