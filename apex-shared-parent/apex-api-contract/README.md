# apex-api-contract（跨服务内部 API 契约）

> 模块坐标：`com.apex.scaffold:apex-api-contract` · 打包：`jar` · 上级：`apex-services-bom`
> 依据：本模块 `pom.xml` 与 `src/main` 实际结构；模块清单以根 `pom.xml` 为准

## 模块定位

跨服务内部调用的契约模块，沉淀服务之间约定的传输对象与领域事件，供网关、业务库与运行模块共享，避免各服务重复定义同构结构。模块由 `apex-shared-parent` 聚合，但 parent 保持 `apex-services-bom`（例外，用于沿用既有依赖管理）。

## 职责边界

- 定义跨服务内部 DTO，如部门树、字典项、用户快照、租户状态、令牌校验与待办聚合响应。
- 定义跨服务领域事件，如任务分派 / 完成、租户变更、用户变更与流程实例启动。
- 仅含契约声明与 `@Schema` 元数据，不承载业务实体、持久化映射或业务逻辑。
- 不负责：具体业务实现与仓储；不得反向依赖任何业务库。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 复用共享基础类型与通用约定，保持契约与 SDK 一致 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com/apex/scaffold/contract/dto/internal` | 内部调用 DTO：部门树、字典项、用户/租户快照、令牌校验、开放应用注册与统一待办等 |
| `com/apex/scaffold/contract/event` | 跨服务领域事件：任务、租户、用户与工作流实例事件 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-api-contract -am test
```

## 相关文档

- [根 README](../../README.md)
- [AGENTS.md](../../AGENTS.md)
