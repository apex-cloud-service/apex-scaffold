# apex-file（文件与对象存储能力库）

> 模块坐标：`com.apex.scaffold:apex-file` · 打包：`jar` · 上级：`apex-components-parent`
> 依据：本模块 `pom.xml` 与 `src/main` 实际结构；模块清单以根 `pom.xml` 为准

## 模块定位

文件域能力库，承载文件/文档/图表的领域模型、应用服务与对象存储 SPI 适配，由 `apex-file-service` 装配启动。存储后端通过 `apex-storage-spring-boot-starter` 统一抽象，并提供 Local/MinIO/火山 TOS 等实现适配。

## 职责边界

- 维护文件、文档、图表的领域模型、枚举、仓储端口与领域服务（存储配额、租户状态等端口）。
- 编排上传、下载、分享等应用用例，提供 Assembler、DTO 与工具类。
- 实现对象存储 SPI 适配（`LocalStorageServiceImpl`、`MinioServiceImpl`、`VolcEngineStorageServiceImpl` 及统一适配器）。
- 不负责：HTTP 路由、分片上传接口与 Flyway 迁移随 `apex-file-service` 维护；本模块 `src/main/resources` 下无 `db/migration`。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 统一响应、异常、注解与工具 |
| `apex-domain` | 共享领域基类与端口契约 |
| `apex-storage-spring-boot-starter` | 对象存储策略与自动配置抽象 |

> 另直接依赖 MinIO、火山 TOS、阿里云 OSS、七牛等第三方存储 SDK。

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `file/application/service`、`assembler`、`dto`、`util` | 应用用例、对象转换、传输对象与工具 |
| `file/domain/model`、`enums`、`repository`、`service` | 领域模型、枚举、仓储端口与存储 SPI 契约 |
| `file/infrastructure/storage/service`、`config` | 各存储后端实现与存储配置 |
| `file/infrastructure/persistence`、`tenant` | 持久化适配与租户相关支撑 |
| `file/autoconfigure/FileComponentAutoConfiguration` | 组件自动装配入口 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-file -am test
```

## 相关文档

- [根 README](../../README.md)
- [能力目录](../../docs/02-architecture/capability-catalog.md)
- [配置文档](../../docs/05-operations/configuration.md)
