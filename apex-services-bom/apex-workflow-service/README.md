# apex-workflow-service（工作流服务）

> 模块坐标：`com.apex.scaffold:apex-workflow-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.workflowservice.WorkflowServiceApplication` · 默认端口：`8093`
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

工作流引擎运行模块，装配 `apex-workflow` 业务库，使用独立 `apex_workflow` 库。以 `WorkflowRouter` + Handler 暴露流程定义、实例、任务与统计接口，并通过 RocketMQ 发布流程事件、承载超时扫描任务。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `WorkflowServiceApplication` |
| 默认业务端口 | `8093`（`SERVER_PORT` 可覆盖，历史 8083 已调整以避开 system 管理端口） |
| 配置来源 | `src/main/resources/application*.yml`（含 basic）+ `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 有 `db/migration/{mysql,postgresql}` |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-workflow` | 工作流业务实现与协议层 |
| `apex-common` | 共享基础能力 |
| `apex-domain` | 共享领域模型与端口契约 |
| `apex-api-contract` | 跨服务内部 API 与 DTO |
| `apex-job-spring-boot-starter` | XXL 执行器桥接（超时扫描），默认禁用 |
| `apex-seata-spring-boot-starter` | 多模式分布式事务，默认禁用 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `workflowservice` | 启动类与工作流服务装配 |
| `workflowservice/config` | 安全、数据源等配置 |
| `workflowservice/infrastructure` | 服务侧基础设施适配 |
| ~~`workflowservice/interfaces`~~ | **已迁出**（2026-12-15 ADR-002 方案乙）→ 见 `apex-components-parent/apex-workflow` 的 `workflow/interfaces` |
| `workflowservice/WorkflowJobPortConfiguration` | 任务端口配置 |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-workflow-service -am package
java -jar apex-services-bom/apex-workflow-service/target/apex-workflow-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
