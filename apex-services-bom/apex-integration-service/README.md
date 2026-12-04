# apex-integration-service（集成服务）

> 模块坐标：`com.apex.scaffold:apex-integration-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.integrationservice.IntegrationServiceApplication` · 默认端口：`8094`（管理 `8097`）
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

集成服务运行模块，装配 `apex-integration` 业务库，使用独立 `apex_integration` 库。覆盖 connector（连接器/租户凭据/出站调用/入站 webhook）与 device（设备注册/影子/遥测/命令/规则）两个子域。对外集成与设备接入统一使用 `WebClient`（HTTP），不引入 Feign；MQTT 客户端为 optional，生产由外部 EMQX 接入。协议层位于业务库 `connector/interfaces`、`device/interfaces`，由开关守护，本模块只承载安全与装配。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `IntegrationServiceApplication` |
| 默认业务端口 | `8094`；管理端口 `8097` |
| 配置来源 | `src/main/resources/application*.yml`（含 basic）+ `bootstrap.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 无本模块 `db/migration`（生产迁移由 `apex-integration` 组件提供） |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-integration` | 集成与设备接入业务实现、协议层、迁移 |
| `apex-common` | 共享基础能力 |
| `apex-domain` | 共享领域模型与端口契约 |
| `apex-job-spring-boot-starter` | XXL 执行器桥接，默认禁用 |
| `apex-seata-spring-boot-starter` | 多模式分布式事务，默认禁用 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `integrationservice` | 启动类与集成服务装配 |
| `integrationservice/config` | 安全、数据源等配置 |
| `integrationservice/interfaces` | 服务侧接口适配（业务协议层在 `apex-integration`） |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-integration-service -am package
java -jar apex-services-bom/apex-integration-service/target/apex-integration-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [集成 IoT API](../../docs/03-api/integration-iot-api.md)
