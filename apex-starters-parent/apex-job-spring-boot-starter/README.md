# apex-job-spring-boot-starter（XXL-JOB 执行器与任务桥接）

> 模块坐标：`com.apex.scaffold:apex-job-spring-boot-starter` · 打包：`jar` · 上级：`apex-starters-parent`
> 依据：本模块 `pom.xml`、`src/main/java` 与 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

## 模块定位

默认关闭的 XXL-JOB 执行器装配：显式启用后注册真实执行器并自动发现业务服务的 `@XxlJob` 方法，同时提供 system 与 workflow 两个受控任务桥接。自动配置入口为 `com.apex.scaffold.job.JobExecutorAutoConfiguration`。

## 职责边界

- `JobExecutorProperties` 承接执行器配置（注册地址、访问令牌、应用名、端口、日志路径等）。
- `SystemJobBridge` / `SystemJobPort` 代理 system 固定任务，需要 `apex.job.system.job-id`。
- `WorkflowJobBridge` / `WorkflowJobPort` 提供 workflow 超时扫描入口，需显式启用。
- `JobCompletion` 描述任务完成结果；执行器 Bean 在配置校验失败时明确报错。
- 不负责：任务数据所有权与调度中心 cron 管理，仍归 system / workflow 与 XXL 控制台。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 共享基础能力 |

外部依赖：`xxl-job-core` 为 `optional`；`spring-boot-autoconfigure`、`spring-boot-starter-validation` 为编译期依赖。

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.job` | 自动配置、执行器属性、system/workflow 任务桥接与端口 |
| `META-INF/spring/...AutoConfiguration.imports` | 注册 `JobExecutorAutoConfiguration` |

## 使用方式

引入依赖：`com.apex.scaffold:apex-job-spring-boot-starter`（版本由父 POM 统一管理）。

关键开关：`apex.job.executor.enabled=true`（缺省关闭）；执行器连接参数位于 `apex.job.executor.*`（如 `admin-addresses`、`access-token`、`app-name`、`port`，端口缺省 `9999`）；`apex.job.system.job-id` 与 `apex.job.workflow.enabled=true` 分别启用两个任务桥接。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-job-spring-boot-starter -am test
```

## 相关文档

- [根 README](../../README.md)
- [XXL-JOB 接入](../../docs/05-operations/xxl-job-integration.md)
