# apex-masking-service（数据脱敏服务）

> 模块坐标：`com.apex.scaffold:apex-masking-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.maskingservice.MaskingServiceApplication` · 默认端口：`8096`
> 依据：本模块 `pom.xml`、`application.yml` 与 `src/main` 实际结构

## 模块定位

独立、无持久化的数据脱敏服务：不持有数据库，脱敏策略为启动配置，无 CRUD 与热刷新；租户来自已验证 JWT。以 Handler + RouterFunction 暴露脱敏接口，仅直接依赖 `apex-common`，属可选运行模块，不扩大标准发布集合。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `MaskingServiceApplication` |
| 默认业务端口 | `8096`（`SERVER_PORT` / `MASKING_PORT` 可覆盖） |
| 配置来源 | `src/main/resources/application.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 无 `db/migration`（无持久化） |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 脱敏策略、响应与共享基础能力 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `maskingservice` | 启动类与脱敏服务装配 |
| `maskingservice/config` | 脱敏策略与安全配置 |
| `maskingservice/interfaces` | 脱敏路由与处理器 |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-masking-service -am package
java -jar apex-services-bom/apex-masking-service/target/apex-masking-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [数据脱敏说明](../../docs/05-operations/data-masking.md)
