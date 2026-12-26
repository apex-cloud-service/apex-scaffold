# 交付范围与基线

> **版本**: v1.1
> **核对日期**: 2026-12-19
> **基线提交**: `55392c6f`（`dev`；2026-12-24 BE-116 千行大类拆分后回填）
> **项目版本**: 1.3.1（根 [pom.xml](../../../pom.xml)）
> **当前结构同步**: 2026-11-13（第 2 节七组/递归模块口径）；2026-11-14（第 4 节数据库基线刷新并核对版本）；2026-12-05（BE-087 复核：分支模型、叶子物理归位、七域迁移基线、可选运行依赖）；2026-12-19（BE-115：迁移基线刷新至 system V94 / workflow V7 / office V12，低代码元数据 capability、多租户缺省值与 office 显式租户例外、DDD 七业务库守卫；历史基线与验证记录不追溯改写）
> **维护者**: Apex Team

本文档定义一次交付的边界：包含哪些模块、依赖哪些运行组件、数据库处在什么版本、哪些内容**不在**本次交付内。范围和基线变化时先改本文档。

---

## 1. 交付形态

仓库同时支持三种交付形态，选择依据是构建档位与部署方式，两者相互独立（详见[部署指南](../../05-operations/deployment.md) §3.1）。

| 形态 | 构建档位 | 运行组件 | 适用场景 |
| --- | --- | --- | --- |
| 单体演示包 | `-Pbasic` / `-Pstandard`（`SERVICE_MODULE=apex-example`） | 单个可执行 jar | 本地评估、功能演示 |
| 微服务部署 | `-Penterprise` 或任意档位 + 分服务镜像 | 网关 + 六个业务服务 + 只读查询聚合服务 | 生产与私有化交付 |
| 源码交付 | 三档均支持 | 客户自行构建 | 标准版 / 企业版源码授权 |

> 档位决定功能范围与依赖裁剪，不决定服务数量。`basic` 档仍以 `apex-example` 作为聚合装配模块，不提供微服务拓扑。

---

## 2. 范围内的 Maven 模块

根 POM 直接聚合七个管理组；递归聚合 44 个模块，含根 POM 的全量 reactor 为 45 个项目（8 个 `packaging=pom`、37 个 JAR）。2026-11-14 新增知识库两模块，同日完成第二阶段叶子物理归位：37 个叶子模块目录位于各自分组父目录之下（如 `apex-components-parent/apex-system`），分组 POM 以 `<module>apex-xxx</module>` 聚合同目录叶子，模块坐标、生产依赖与打包形态不变。当前分组与父链见 [README 分组说明](../../../README.md#maven-分组与父链)。

| 管理组 | 聚合范围 | 交付影响 |
| --- | --- | --- |
| `apex-shared-parent` | 9 个共享基础/领域/契约/设施 JAR | 仅构建期依赖，无可执行产物 |
| `apex-components-parent` | 六个脚手架能力库 | 业务库与能力不变 |
| `apex-starters-parent` | 四个存储/授权/任务/事务 starter | 普通依赖 JAR |
| `apex-services-bom` | 11 个运行模块 | 标准发布仍为八服务，job/masking/knowledge 为可选模块 |
| `apex-applications-parent` | example、boot-all | 示例/组合装配行为不变，boot-all 保持薄 JAR |
| `apex-tools-parent` | license-tools、generator、tools-deployment、tools-build | 不扩大工具交付或授权范围 |
| `apex-business-parent` | 知识库 `apex-knowledge` | 项目专属业务库聚合；独立运行模块仍归 services |

七组均直接继承根 POM；22 个既有叶子的直接 parent 为所属分组，其余叶子继承 `apex-services-bom`（knowledge 落地后为 14 项：11 个运行模块 + api-contract / integration / boot-all 三个聚合例外）。分组 parent 不是运行服务，也不代表新增交付 JAR。

后续业务库只聚合并继承 business，领域专属适配留在该库，通用框架复用其他支撑模块；独立运行模块聚合并继承 services，不重复登记、不自动纳入现有八服务发布范围。模块数量依实际新增项目更新，不把 44 / 45 固定为永久门槛。

以下按模块职责列出交付口径。

| 分类 | 模块 | 是否随交付包发布 |
| --- | --- | --- |
| 共享基础 | `apex-common` | 作为依赖 |
| 共享领域 | `apex-domain` | 作为依赖 |
| 共享设施 | `apex-infrastructure-persistence`、`-cache`、`-messaging`、`-remote`、`-integration` | 作为依赖 |
| 兼容聚合 | `apex-infrastructure` | 作为依赖（旧坐标） |
| 跨服务契约 | `apex-api-contract` | 作为依赖 |
| 分组父 POM | 七个管理组 | 仅构建期，不进可执行交付清单；Maven 构件/源码交付须保留所需 parent 链 |
| 业务库 | `apex-system`、`apex-auth`、`apex-workflow`、`apex-office`、`apex-file`、`apex-integration`、`apex-knowledge` | 作为依赖 |
| 运行服务 | `apex-gateway`、`apex-system-service`、`apex-auth-service`、`apex-workflow-service`、`apex-office-service`、`apex-file-service`、`apex-integration-service`、`apex-aggregation-service` | **可执行 jar**（八服务标准集合） |
| 服务增强 | `apex-job-spring-boot-starter`、`apex-seata-spring-boot-starter` | 作为依赖 |
| 可选运行模块 | `apex-job-service`、`apex-masking-service`、`apex-knowledge-service` | **不随标准交付包发布**，按需单独构建部署 |
| 对象存储 | `apex-storage-spring-boot-starter` | 作为依赖 |
| 授权 | `apex-license-spring-boot-starter` | 作为依赖 |
| 授权工具 | `apex-license-tools` | **不发布**（卖方专属） |
| 示例与工具 | `apex-example`、`apex-generator` | 示例 jar / 构建工具 |
| 组合部署 | `apex-boot-all` | 普通薄 JAR，不是现有发布脚本的可执行服务 JAR |
| 运维工具 | `apex-tools-deployment` | 以 **`tools/local-deployment.jar`** 随既有发布脚本交付，不作为业务运行服务 |
| 构建管理 | `apex-tools-build` | **不发布**（模块注册表与构建/打包/部署编排入口，见 [构建发布管理模块方案](../plans/build-management-plan.md)） |

> 发布脚本实际打包的服务清单为网关、六个业务服务与只读查询聚合服务（`SERVICES` 数组共 8 项），见 [release.sh](../../../scripts/release/release.sh) 的 `SERVICES` 数组，并由 `BuildManifestSyncTest` 锁定与模块注册表一致。三个可选运行模块需按需单独构建部署。部署工具以 `tools/local-deployment.jar` 随包交付。

源码或未来 Maven 构件交付须包含根及所需分组 parent POM；客户源码包剥离卖方 `:apex-license-tools` 时同步 tools parent 的聚合清单，不能恢复卖方工具以满足构建。构建仍从总根加载固定环境后使用 `mvnd -pl <叶子列表> -am`。本节更新的是结构和范围，不代表新结构的构建、性能或运行验收已经通过；历史基线与旧数字保留在第 7 节记录。

---

## 3. 服务端点基线

端口取自各服务 `application.yml` 的默认值（2026-12-04 按模块逐个实测）；容器编排会做端口映射，见 [.env.example](../../../.env.example)。

| 服务 | 模块 | 业务端口 | 管理端口 | 说明 |
| --- | --- | --- | --- | --- |
| 网关 | `apex-gateway` | 8080 | 复用 8080 | 统一入口，路由见 [application.yml](../../../apex-services-bom/apex-gateway/src/main/resources/application.yml) |
| 认证服务 | `apex-auth-service` | 8081 | 未单独配置 | 服务 `/auth/v1/**`、`/oauth2/**`、`/.well-known/**` |
| 系统服务 | `apex-system-service` | 8082 | 8083 | 系统管理、监控与其余接口兜底 |
| 工作流服务 | `apex-workflow-service` | 8093 | 未单独配置 | 工作流引擎与审批（2026-11-07 起，原 8083 与 system 管理端口冲突已消除） |
| 办公服务 | `apex-office-service` | 8084 | 未单独配置 | 含站内信 HTTP 与 WebSocket |
| 文件服务 | `apex-file-service` | 8085 | 未单独配置 | 含对象存储与文件分享 |
| 集成服务 | `apex-integration-service` | 8094 | 8097 | 连接器与设备接入 |
| 聚合服务 | `apex-aggregation-service` | 8098 | 未单独配置 | 只读聚合 workflow 与 office 内部待办，无 DB/迁移/事务 |
| 任务代理 | `apex-job-service` | 8095 | — | 可选，固定 system 地址 |
| 脱敏服务 | `apex-masking-service` | 8096 | — | 可选，无持久化 |
| 知识库服务 | `apex-knowledge-service` | 8100 | — | 可选，独立 `apex_knowledge` 库 + Meilisearch 索引（宿主 8099 被 XXL 控制台占用） |

> 工作流服务业务端口为 8093（2026-11-07 调整前为 8083，与 system 管理端口同号）。

---

## 4. 数据库基线

七个业务域各自独立数据库与独立 Flyway 版本链，**不可按全仓最大版本号统一编排**。知识库域为可选模块的独立库。

| 业务域 | 数据库 | 迁移目录 | 当前最新版本 |
| --- | --- | --- | --- |
| system | `apex_system` | [mysql](../../../apex-components-parent/apex-system/src/main/resources/db/migration/mysql/) / [postgresql](../../../apex-components-parent/apex-system/src/main/resources/db/migration/postgresql/) | V94（V93/V94 为低代码表单/页面元数据表，BE-114） |
| auth | `apex_auth` | [mysql](../../../apex-services-bom/apex-auth-service/src/main/resources/db/migration/mysql/) / [postgresql](../../../apex-services-bom/apex-auth-service/src/main/resources/db/migration/postgresql/) | V66（V66 为 2026-12-01 时间列规范化） |
| workflow | `apex_workflow` | [mysql](../../../apex-services-bom/apex-workflow-service/src/main/resources/db/migration/mysql/) / [postgresql](../../../apex-services-bom/apex-workflow-service/src/main/resources/db/migration/postgresql/) | V7（工作流表单绑定，BE-114） |
| file | `apex_file` | [mysql](../../../apex-services-bom/apex-file-service/src/main/resources/db/migration/mysql/) / [postgresql](../../../apex-services-bom/apex-file-service/src/main/resources/db/migration/postgresql/) | V7 |
| office | `apex_office` | [mysql](../../../apex-services-bom/apex-office-service/src/main/resources/db/migration/mysql/) / [postgresql](../../../apex-services-bom/apex-office-service/src/main/resources/db/migration/postgresql/) | V12 |
| integration | `apex_integration` | [mysql](../../../apex-components-parent/apex-integration/src/main/resources/db/migration/mysql/) / [postgresql](../../../apex-components-parent/apex-integration/src/main/resources/db/migration/postgresql/) | V4（V4 为 iot_command 租户状态组合索引，BE-095） |
| knowledge | `apex_knowledge` | [mysql](../../../apex-services-bom/apex-knowledge-service/src/main/resources/db/migration/mysql/) / [postgresql](../../../apex-services-bom/apex-knowledge-service/src/main/resources/db/migration/postgresql/) | V2（V2 为文档删除持久清理） |

**基线注意**：上表按工作区当前文件统计（2026-12-19 复核：system V94、auth V66、workflow V7、file V7、office V12、integration V4、knowledge V2、gateway V1；各域 MySQL 与 PostgreSQL 版本文件数量一致，合计 150 + 150 = 300 个迁移）。已执行迁移禁止修改或重排，破坏 Flyway checksum 会导致存量环境启动失败。

---

## 5. 运行依赖基线

| 组件 | 必需性 | 说明 |
| --- | --- | --- |
| MySQL 8.x 或 PostgreSQL | 必需 | 按迁移目录选择，各业务域数据库独立（system/auth/workflow/file/office/integration；启用知识库时另需 `apex_knowledge`） |
| Redis 6.2+ / 7.x | 必需（认证、系统、网关） | 会话、缓存、限流、幂等键 |
| Nacos | 可选 | 关闭时须把网关 `lb://` 路由改为明确 HTTP 地址 |
| RocketMQ | 可选 | 默认关闭，企业版消息能力 |
| Sentinel | 可选 | 限流规则可由 Nacos 下发 |
| XXL-JOB | 可选 | 执行器默认禁用 |
| Seata TC | 可选 | 分布式事务默认关闭 |
| 对象存储 | 可选 | 默认 Local，支持 MinIO / TOS / OSS / 七牛 |
| Keycloak | 可选 | OIDC 登录，默认关闭 |
| Meilisearch | 可选（知识库） | 混合检索与向量化索引；索引、向量化、问答三项能力各自独立开关，未接入时按能力降级 |
| EMQX（MQTT Broker） | 可选（设备接入） | 生产由外部 EMQX 提供接入；MQTT 客户端依赖为 optional，本地无 broker 时须显式关闭 MQTT |

> “可选”指服务可在不接入时启动，不等于该能力已交付。启用条件与拒绝行为以对应运维文档为准。

---

## 6. 明确不在本次交付范围

以下内容在仓库中**不存在实现**或**不作为交付物**，对外承诺时不得列入：

1. **管理后台前端源码**。仓库不包含 `apex-admin-web`；Compose 中的前端是独立镜像。
2. **License 发放能力**。`scripts/release/license`、`apex-license-tools` 为卖方专属，不进入发行包。
3. **管理 parent 的可执行服务产物**。七个管理组只提供 POM，既有部署工具仍以 `tools/local-deployment.jar` 随包交付，不是新增业务服务。
4. **私钥与真实凭据**。`config/license/private.key` 被 `.gitignore` 排除；交付包只允许出现公钥。
5. **未提交的本地改动**。工作区中未提交的代码、迁移与配置不属于任何交付基线。

### 6.1 需求条目的实现边界

[功能增强需求方案](../function-enhancement-requirements.md) 中部分条目**尚未落地**，交付说明与验收时须按未实现处理：

| 需求条目 | 现状 |
| --- | --- |
| BIZ-003 统一状态机 | 仅工作流定义图校验与租户状态机存在，无通用状态机组件 |
| BIZ-004 批量操作与异步任务 | 无统一批量请求/结果结构；任务类异步能力分散在生成器与健康导出 |
| BIZ-005 导入导出中心 | 只有 `ExcelExportService` 与服务用户导出，无导入、无预览校验、无错误行回传 |
| SYS-001 岗位/职级模型 | 有用户、部门、角色；无岗位、职级实体 |
| SYS-003 字典多语言 | 字典类型/数据 CRUD 存在，未发现多语言字段 |
| COMP-001 通知中心 | 有站内信与 SSE 通知，无统一通知中心编排 |
| INT-002 国产化适配 | 未发现达梦、人大金仓、openGauss 等适配代码 |
| INT-004 规则引擎集成 | 未发现 Drools、EasyRules 或规则引擎接入 |

完整逐条判定见 [需求追踪矩阵](./requirements-traceability.md)。

---

## 7. 基线与变更记录

| 日期 | 基线 | 变更 |
| --- | --- | --- |
| 2026-10-30 | `b8e5733` + 工作区未提交 V70～V72 | 建立本文档；登记数据库基线缺口 |
| 2026-11-12 | 工作区（未提交） | 新增只读查询聚合服务 `apex-aggregation-service`（端口 8098，无 DB）；模块数 35→36，`SERVICES` 数组 7→8 |
| 2026-11-13 | 第一阶段分组实施（未提交） | 根直接 36 项收拢为七组，新增六个 parent，递归 42 模块/含根 43 项，原 35 个 JAR 与八服务发布集合不变；同步当前说明，验证结果另据实际执行 |
| 2026-11-14 | `bba338e5`（`main`） | 分组实施入库（`63e858b1`/`bba338e5`，2026-11-13 23:13）；第 4 节数据库基线刷新为六域（system V90、auth V64、workflow V6、file V7、office V10、integration V3）；R-01 关闭（V70～V72 已于 2026-10-31 `0e9dba36` 提交） |
| 2026-12-05 | `4469936e`（`dev`） | BE-087 复核：分支模型改为 `dev` / `master` / `test`（`main` 已于 2026-11-16 删除）；第 2 节按第二阶段叶子物理归位与 44 / 45 口径重写，可选运行模块单列；第 4 节迁移基线刷新为七域（system V92、auth V66、office V11、knowledge V2，双库 288 个文件配对）；第 5 节补充知识库与设备接入可选依赖 |
| 2026-12-08 | `34671d31`（`dev`） | BE-088/BE-090/BE-095：网关新增自有迁移链 V1（`apex_gateway` 库），integration 域增至 V4（`iot_command` 租户状态组合索引）；第 4 节同步为七域双库 290 个文件配对 |

---

**维护者**: Apex Team
**下次核对**: 交付前或基线提交变化时
