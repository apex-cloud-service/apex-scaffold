# apex-infrastructure-persistence（共享持久化能力）

> 模块坐标：`com.apex.scaffold:apex-infrastructure-persistence` · 打包：`jar` · 上级：`apex-shared-parent`
> 依据：本模块 `pom.xml`（description：共享基础设施能力：persistence）与 `src/main` 实际结构

## 模块定位

共享持久化能力模块，统一装配 MyBatis-Plus、数据权限与多租户隔离、乐观锁、分页、慢 SQL 监控与数据源指标，为业务库的仓储实现提供基础配置与拦截器。

## 职责边界

- MyBatis-Plus 配置、自动填充（`MyMetaObjectHandler`）、分页（PageHelper）与数据库属性。
- 数据权限与租户隔离：`DataScopeInnerInterceptor`、SQL 重写与条件构建、`DefaultTenantLineHandler`、`MdcDataScopeProvider`。
- 乐观锁更新切面与通用仓储基类 `BaseRepositoryImpl`、分页工具 `PageUtil`。
- 慢 SQL 拦截与指标、Druid 数据源指标绑定；`spy.properties` 供 p6spy 使用。
- 不负责：业务 Mapper / PO 与领域仓储实现（留在各业务库 `infrastructure` 层）；不得通过 `@InterceptorIgnore` 绕过租户隔离。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-domain` | 复用共享领域契约与仓储端口定义 |
| `apex-common` | 复用共享上下文（租户 / 数据权限）、异常与工具约定 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com/apex/scaffold/infrastructure/persistence/config` | MyBatis-Plus、自动填充、分页、慢 SQL 与数据库属性配置 |
| `com/apex/scaffold/infrastructure/persistence/datapermission` | 数据权限拦截、SQL 重写与多租户行级隔离 |
| `com/apex/scaffold/infrastructure/persistence/{aspect,repository,util}` | 乐观锁切面、通用仓储基类与分页工具 |
| `com/apex/scaffold/infrastructure/metrics` | `DruidDataSourceMetricsBinder` 数据源指标 |
| `META-INF/spring/...AutoConfiguration.imports`、`spy.properties` | 自动配置注册与 p6spy 配置 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-infrastructure-persistence -am test
```

## 相关文档

- [根 README](../../README.md)
- [多租户隔离架构](../../docs/02-architecture/legacy/multi-tenant-isolation-architecture.md)
