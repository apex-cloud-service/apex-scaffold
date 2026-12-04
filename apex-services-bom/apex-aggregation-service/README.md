# apex-aggregation-service（只读查询聚合服务）

> 模块坐标：`com.apex.scaffold:apex-aggregation-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.aggregationservice.AggregationServiceApplication` · 默认端口：`8098`
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

只读查询聚合运行模块：无数据库、无迁移、无本地事务，仅通过 `WebClient` 调用 workflow 与 office 的内部接口做跨源只读聚合。对外提供聚合查询视图，不持有任何业务数据。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `AggregationServiceApplication` |
| 默认业务端口 | `8098`（`SERVER_PORT` 可覆盖） |
| 配置来源 | `src/main/resources/application.yml` + `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 无 `db/migration`（无数据库） |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 共享基础能力 |
| `apex-api-contract` | 跨服务内部 API 与 DTO（聚合调用契约） |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `aggregationservice` | 启动类与聚合服务装配 |
| `aggregationservice/application` | 聚合用例编排 |
| `aggregationservice/config` | WebClient、安全等配置 |
| `aggregationservice/interfaces` | 聚合查询路由与处理器 |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-aggregation-service -am package
java -jar apex-services-bom/apex-aggregation-service/target/apex-aggregation-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
