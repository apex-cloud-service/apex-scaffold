# apex-workflow（工作流能力库）

> 模块坐标：`com.apex.scaffold:apex-workflow` · 打包：`jar` · 上级：`apex-components-parent`
> 依据：本模块 `pom.xml` 与 `src/main` 实际结构；模块清单以根 `pom.xml` 为准

## 模块定位

工作流域能力库，承载流程定义、实例推进、任务审批与超时调度等能力，由 `apex-workflow-service` 装配启动。模块提供领域模型、仓储端口与应用用例，HTTP 路由在运行模块注册。

## 职责边界

- 维护流程定义、实例与任务等领域模型及仓储端口。
- 编排流程启动、推进、审批与查询用例，提供参数校验与 DTO。
- 提供超时扫描等应用调度逻辑。
- 不负责：Router/Handler 与 Flyway 迁移随 `apex-workflow-service` 维护；本模块 `src/main/resources` 下无 `db/migration`。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 统一响应、异常、注解与工具 |
| `apex-domain` | 共享领域基类与端口契约 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `workflow/application/service` | 流程编排与审批用例（如 `WorkflowService`） |
| `workflow/application/query`、`validation`、`scheduler` | 查询、参数校验与超时调度 |
| `workflow/application/dto` | 应用层传输对象 |
| `workflow/domain/model`、`repository` | 领域模型与仓储端口 |
| `workflow/infrastructure/persistence` | 持久化适配（PO/Converter/Mapper/Repository） |
| `workflow/autoconfigure/WorkflowComponentAutoConfiguration` | 组件自动装配入口 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-workflow -am test
```

## 相关文档

- [根 README](../../README.md)
- [工作流指南](../../docs/01-guides/workflow-guide.md)
- [能力目录](../../docs/02-architecture/capability-catalog.md)
