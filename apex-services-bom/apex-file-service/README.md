# apex-file-service（文件服务）

> 模块坐标：`com.apex.scaffold:apex-file-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.fileservice.FileServiceApplication` · 默认端口：`8085`
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

文件服务运行模块，装配 `apex-file` 业务库，使用独立 `apex_file` 库。以 `FileRouter` + Handler 提供文件上传、分片上传、下载与预览接口，存储能力由 `apex-storage-spring-boot-starter` 提供的存储 SPI 适配。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `FileServiceApplication` |
| 默认业务端口 | `8085`（`SERVER_PORT` 可覆盖） |
| 配置来源 | `src/main/resources/application*.yml`（含 basic）+ `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 有 `db/migration/{mysql,postgresql}` |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-file` | 文件业务实现与协议层、存储 SPI |
| `apex-common` | 共享基础能力 |
| `apex-domain` | 共享领域模型与端口契约 |
| `apex-job-spring-boot-starter` | XXL 执行器桥接，默认禁用 |
| `apex-seata-spring-boot-starter` | 多模式分布式事务，默认禁用 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `fileservice` | 启动类与文件服务装配 |
| `fileservice/config` | 安全、数据源等配置 |
| ~~`fileservice/interfaces`~~ | **已迁出**（2026-12-15 ADR-002 方案乙）→ 见 `apex-components-parent/apex-file` 的 `file/interfaces` |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-file-service -am package
java -jar apex-services-bom/apex-file-service/target/apex-file-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [对象存储集成](../../docs/05-operations/object-storage-integration.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
