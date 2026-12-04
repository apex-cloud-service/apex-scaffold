# apex-services-bom（运行模块聚合与 BOM）

> 模块坐标：`com.apex.scaffold:apex-services-bom` · 打包：`pom` · 上级：`apex-scaffold`
> 依据：本模块 `pom.xml` 与各子模块 `pom.xml`、`application*.yml`

## 模块定位

运行模块的聚合与依赖版本管理入口（Bill of Materials）。聚合 11 个运行模块，统一锁定内部模块版本与第三方依赖（Spring Cloud / Alibaba / MyBatis-Plus / Redis / MQ / Sentinel / Resilience4j 等）。同时担任 11 个运行模块以及 `apex-api-contract`、`apex-integration`、`apex-boot-all` 三个例外的直接 parent；本身不承载任何业务实现。分组只做聚合与版本管理，不自动注入整套设施依赖，也不激活 Boot repackage / Shade。

## 聚合子模块

| 模块 | 默认端口 | 职责 |
| --- | --- | --- |
| `apex-gateway` | 8080 | API 网关：路由 / 鉴权 / 限流 / 追踪 |
| `apex-system-service` | 8082（管理 8083） | 系统服务，独立 `apex_system` 库 |
| `apex-auth-service` | 8081 | 认证授权服务，独立 `apex_auth` 库 |
| `apex-workflow-service` | 8093 | 工作流引擎服务，独立 `apex_workflow` 库 |
| `apex-file-service` | 8085 | 文件服务，分片上传与预览，独立 `apex_file` 库 |
| `apex-office-service` | 8084 | 办公服务，三平台同步，独立 `apex_office` 库 |
| `apex-integration-service` | 8094（管理 8097） | 集成服务，连接器 + 物联网设备接入 |
| `apex-aggregation-service` | 8098 | 只读查询聚合，无数据库 |
| `apex-job-service` | 8095 | 固定 system 任务接口代理（可选） |
| `apex-masking-service` | 8096 | 无持久化脱敏接口（可选） |
| `apex-knowledge-service` | 8100 | 知识库与问答（可选运行模块） |

## 继承例外说明

11 个运行模块的聚合与继承均在本 BOM；`apex-api-contract` 聚合在 shared、`apex-integration` 聚合在 components、`apex-boot-all` 聚合在 applications，三者仅以本 BOM 为直接 parent，`relativePath` 跨两级指向本目录。不为外观一致而消除这三个例外，也不扩大服务 BOM 的继承范围。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-services-bom -am verify
```

## 相关文档

- [根 README](../README.md)
- [AGENTS.md](../AGENTS.md)
- [运行与配置](../docs/05-operations/configuration.md)
- [部署指南](../docs/05-operations/deployment.md)
- [API 路由](../docs/03-api/API_ROUTES.md)
