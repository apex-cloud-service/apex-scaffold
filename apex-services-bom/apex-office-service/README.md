# apex-office-service（办公服务）

> 模块坐标：`com.apex.scaffold:apex-office-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.officeservice.OfficeServiceApplication` · 默认端口：`8084`
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

办公服务运行模块，装配 `apex-office` 业务库，使用独立 `apex_office` 库。承载组织、审批、日历、消息等办公能力，支持站内信 HTTP 路由与 WebSocket 握手，以及三平台同步。票据与连接注册表为单实例内存状态，不提供跨实例实时广播。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `OfficeServiceApplication` |
| 默认业务端口 | `8084`（`SERVER_PORT` 可覆盖） |
| 配置来源 | `src/main/resources/application*.yml`（含 basic）+ `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 有 `db/migration/{mysql,postgresql}` |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-office` | 办公业务实现与协议层 |
| `apex-common` | 共享基础能力 |
| `apex-domain` | 共享领域模型与端口契约 |
| `apex-api-contract` | 跨服务内部 API 与 DTO |
| `apex-job-spring-boot-starter` | XXL 执行器桥接，默认禁用 |
| `apex-seata-spring-boot-starter` | 多模式分布式事务，默认禁用 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `officeservice` | 启动类与办公服务装配 |
| `officeservice/config` | 安全、数据源、WebSocket 等配置 |
| `officeservice/infrastructure` | 服务侧基础设施适配 |
| ~~`officeservice/interfaces`~~ | **已迁出**（2026-12-15 ADR-002 方案乙）→ 见 `apex-components-parent/apex-office` 的 `office/interfaces` |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-office-service -am package
java -jar apex-services-bom/apex-office-service/target/apex-office-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [站内信说明](../../docs/05-operations/in-app-messaging.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
