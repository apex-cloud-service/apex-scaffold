# apex-infrastructure-remote（共享远程调用能力）

> 模块坐标：`com.apex.scaffold:apex-infrastructure-remote` · 打包：`jar` · 上级：`apex-shared-parent`
> 依据：本模块 `pom.xml`（description：共享基础设施能力：remote）与 `src/main` 实际结构

## 模块定位

共享远程调用能力模块，基于 WebFlux `WebClient` 提供受管客户端工厂、连接池与超时配置、调用日志与熔断，以及日志脱敏和混沌注入等可观测性与稳定性支撑。

## 职责边界

- 受管 `WebClient`：工厂、初始化、连接池与远程 API 属性、调用日志配置。
- 远程调用：`RemoteApiClient`、`RemoteRequest` 与调用策略 `RemoteCallPolicy`。
- 调用日志：`ApiCallLogFilter`、`ApiCallLogService` / `ApiCallLogSink` / `ApiCallObservation` 契约与属性。
- 稳定性与可观测：基于 Resilience4j 的 `CircuitBreakerService`、`ChaosInjectionService`、日志采样与敏感数据脱敏。
- 不负责：具体第三方协议的适配（由 `apex-infrastructure-integration` 或业务库实现）。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-domain` | 复用共享领域契约与端口定义 |
| `apex-common` | 复用共享上下文、异常与工具约定 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com/apex/scaffold/infrastructure/remote/config` | 受管 WebClient 工厂、连接池、远程 API 与日志配置 |
| `com/apex/scaffold/infrastructure/remote/{service,filter}` | 远程调用客户端、调用策略、请求模型与调用日志过滤器 |
| `com/apex/scaffold/infrastructure/remote/logging` | 调用日志服务、落库 Sink、观测契约与配置属性 |
| `com/apex/scaffold/infrastructure/{circuitbreaker,chaos,logging}` | 熔断、混沌注入、日志采样与敏感数据脱敏 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-infrastructure-remote -am test
```

## 相关文档

- [根 README](../../README.md)
- [基础设施组件](../../docs/02-architecture/legacy/infrastructure-components.md)
