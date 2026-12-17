# apex-auth-service（认证授权服务）

> 模块坐标：`com.apex.scaffold:apex-auth-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.authservice.AuthServiceApplication` · 默认端口：`8081`
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

认证授权运行模块，装配 `apex-auth` 业务库，使用独立 `apex_auth` 库。承载 OAuth2 令牌签发/刷新、登录认证路由与处理器，并接入缓存、消息与第三方集成能力。对 `apex-system` 的依赖仅为 test scope，不构成生产耦合。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `AuthServiceApplication` |
| 默认业务端口 | `8081`（`SERVER_PORT` 可覆盖） |
| 配置来源 | `src/main/resources/application*.yml`（含 basic/dev/prod）+ `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 有 `db/migration/{mysql,postgresql}` |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-auth` | 认证授权业务实现与协议层 |
| `apex-common` | 共享基础能力 |
| `apex-domain` | 共享领域模型与端口契约 |
| `apex-api-contract` | 跨服务内部 API 与 DTO |
| `apex-infrastructure-cache` | 缓存与分布式锁能力 |
| `apex-infrastructure-messaging` | 消息与 Outbox 能力 |
| `apex-infrastructure-integration` | 第三方集成（短信、邮件等） |
| `apex-job-spring-boot-starter` | XXL 执行器桥接，默认禁用 |
| `apex-seata-spring-boot-starter` | 多模式分布式事务，默认禁用 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `authservice` | 启动类与认证服务装配 |
| `authservice/config` | 安全、数据源等配置 |
| `authservice/infrastructure` | 服务侧基础设施适配 |
| ~~`authservice/interfaces`~~ | **已迁出**（2026-12-15 ADR-002 方案乙）→ 见 `apex-components-parent/apex-auth` 的 `auth/interfaces` |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-auth-service -am package
java -jar apex-services-bom/apex-auth-service/target/apex-auth-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
