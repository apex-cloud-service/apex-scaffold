# apex-system（系统能力库）

> 模块坐标：`com.apex.scaffold:apex-system` · 打包：`jar` · 上级：`apex-components-parent`
> 依据：本模块 `pom.xml` 与 `src/main` 实际结构；模块清单以根 `pom.xml` 为准

## 模块定位

系统域能力库，承载用户、组织、角色权限、租户治理、配置、日志审计、开放平台与任务管理等能力，由 `apex-system-service` 装配启动。协议层（Router/Handler）按既有裁决保留在业务库内，是本仓库的已登记例外。

## 职责边界

- 维护 system 领域模型、仓储端口与领域服务，编排 application 用例，并提供 `interfaces/router`、`interfaces/handler` 函数式接口。
- 实现 system 专属持久化（Mapper/PO/Converter）、缓存、消息、远程调用、搜索与安全适配。
- 提供分档配置模板（`application-basic/standard/enterprise/...yml`）、国际化资源与 Flyway 迁移。
- 不负责：进程启动、端口与装配清单由 `apex-system-service` 承担；本模块不重复定义该启动类。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 统一响应、异常、上下文、注解与工具 |
| `apex-domain` / `apex-api-contract` | 共享领域基类、服务端口与跨服务事件契约 |
| `apex-infrastructure-persistence` / `cache` | 持久化、数据权限、租户隔离与多级缓存 |
| `apex-infrastructure-messaging` / `remote` | 领域事件、Outbox 与受管 WebClient 远程调用 |
| `apex-infrastructure-integration` | 短信/邮件/加密/审计等第三方集成能力 |
| `apex-license-spring-boot-starter` | License 校验与 FeatureGate 功能门控 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `interfaces/router`、`handler`、`security`、`filter`、`aspect` | 函数式路由/处理器与安全配置、过滤器、切面 |
| `application/service`、`capability`、`dto`、`assembler` | 用例编排、能力目录、传输对象与对象转换 |
| `domain/model`、`repository`、`service`、`event` | 领域模型、仓储端口、领域服务与事件 |
| `infrastructure/*`、`autoconfigure` | 持久化/缓存/消息/远程/搜索等适配与自动装配 |
| `src/main/resources/i18n`、`application-*.yml` | 国际化资源与分档配置模板 |

## 数据与迁移

- 路径：`src/main/resources/db/migration/{mysql,postgresql}`
- 说明：MySQL/PostgreSQL 双库版本需配对维护，历史迁移不可修改（引用根 `AGENTS.md` 持久化章节）；版本链由 system 域独立管理。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-system -am test
```

## 相关文档

- [根 README](../../README.md)
- [API 路由清单](../../docs/03-api/API_ROUTES.md)
- [能力目录](../../docs/02-architecture/capability-catalog.md)
