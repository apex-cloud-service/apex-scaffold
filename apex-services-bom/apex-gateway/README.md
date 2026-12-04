# apex-gateway（API 网关）

> 模块坐标：`com.apex.scaffold:apex-gateway` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.gateway.GatewayApplication` · 默认端口：`8080`
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

基于 Spring Cloud Gateway（WebFlux）的统一入口，承担请求路由、JWT 验签、用户上下文注入、全局限流与 TraceId 透传。网关不承载业务四层实现，也不引入 Servlet 栈，只做协议层与横切能力。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `GatewayApplication` |
| 默认业务端口 | `8080`（`SERVER_PORT` / `GATEWAY_PORT` 可覆盖） |
| 配置来源 | `src/main/resources/application*.yml`（含 dev/prod）+ `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 无 `db/migration` |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | `Result` / `ResultCode` / `JwtUtil` / `TraceIdUtil` / `BlockingIoSchedulers` 等共享基础 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `gateway` | 启动类与网关装配 |
| `gateway/capability` | 网关能力开关与装配 |
| `gateway/config` | 路由、CORS、序列化等配置 |
| `gateway/fallback` | 熔断降级响应 |
| `gateway/filter` | 全局过滤器（鉴权、上下文注入等） |
| `gateway/lb` | 负载均衡相关扩展 |
| `gateway/log` | 访问日志与链路追踪 |
| `gateway/ratelimit` | 全局限流（Redis 令牌桶） |
| `gateway/security` | 安全处理器与鉴权规则 |
| `gateway/support` | 通用支撑工具 |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-gateway -am package
java -jar apex-services-bom/apex-gateway/target/apex-gateway-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
