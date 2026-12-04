# apex-system-service（系统服务）

> 模块坐标：`com.apex.scaffold:apex-system-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.systemservice.SystemServiceApplication` · 默认端口：`8082`（管理 `8083`）
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

负责启动并装配 `apex-system` 业务库的系统管理运行模块，使用独立 `apex_system` 库。本模块不复制 system 的业务实现与迁移资源，路由与处理器仍位于 `apex-system` 的 `interfaces` 包，启动类通过显式扫描装配。承载用户、权限、菜单、字典、日志等系统能力的对外服务。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `SystemServiceApplication` |
| 默认业务端口 | `8082`；管理端口 `8083` |
| 配置来源 | `src/main/resources/application*.yml`（含 basic）+ `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 有 `db/migration/{mysql,postgresql}`，另由 `apex-system` 依赖加载生产迁移 |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-system` | 系统管理业务实现与协议层（能力由其装配） |
| `apex-common` | 响应、异常、上下文、调度等共享基础 |
| `apex-domain` | 共享领域模型与端口契约 |
| `apex-api-contract` | 跨服务内部 API 与 DTO |
| `apex-job-spring-boot-starter` | XXL 执行器桥接，默认禁用 |
| `apex-seata-spring-boot-starter` | 多模式分布式事务，默认禁用 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `systemservice` | 启动类与系统服务装配 |
| `systemservice/interfaces` | 服务侧接口适配 |
| `systemservice/SystemJobPortConfiguration` | 任务端口配置 |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-system-service -am package
java -jar apex-services-bom/apex-system-service/target/apex-system-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
