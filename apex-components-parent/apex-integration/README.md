# apex-integration（对外集成与设备接入能力库）

> 模块坐标：`com.apex.scaffold:apex-integration` · 打包：`jar` · 上级：`apex-services-bom`
> 依据：本模块 `pom.xml` 与 `src/main` 实际结构；模块清单以根 `pom.xml` 为准

## 模块定位

对外集成与物联网设备接入能力库，包含 `connector`（连接器/租户凭据/出站调用/入站 webhook）与 `device`（设备注册/影子/遥测/命令/规则）两个包结构隔离子域，由 `apex-integration-service` 装配启动。本模块为自含组件试点：协议层位于库内，经开关守护。

## 职责边界

- connector 子域：连接器定义与加载、租户凭据加解密、出站调用日志与入站事件处理。
- device 子域：设备注册与密钥、设备影子、遥测上行、命令下行与规则引擎。
- 协议层位于 `connector/interfaces`、`device/interfaces`，分别由 `apex.component.integration.interfaces-enabled` 与 `apex.component.integration.device.interfaces-enabled` 守护（默认 `true`）。
- MQTT 接入通过 optional 的 `hivemq-mqtt-client` 提供，classpath 无该依赖时零 Bean，生产由外部 EMQX 承载。
- 不负责：服务安全与运行装配由 `apex-integration-service` 承担；对外集成与设备接入统一走 WebClient，不引入 Feign。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 统一响应、异常、注解与工具 |
| `apex-domain` | 共享领域基类与端口契约 |
| `apex-infrastructure-persistence` | 持久化、租户隔离与数据权限 |
| `apex-infrastructure-remote` | 受管 WebClient 与远程调用 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `integration/connector/{application,domain,infrastructure,interfaces}` | 连接器用例、模型/端口、适配与协议层 |
| `integration/device/{application,domain,infrastructure,interfaces}` | 设备用例、模型/端口、适配与协议层 |
| `integration/device/mqtt` | MQTT 属性、会话与命令下行桥接 |
| `integration/*/autoconfigure` | 连接器、设备与 MQTT 自动装配入口 |
| `META-INF/services/...IntegrationConnector` | 连接器 SPI 注册 |

## 数据与迁移

- 路径：`src/main/resources/db/migration/{mysql,postgresql}`
- 说明：现有 `V1__init_integration_schema`、`V2__init_iot_device_schema`、`V3__create_seata_undo_log`；MySQL/PostgreSQL 双库版本需配对维护，历史迁移不可修改（引用根 `AGENTS.md` 持久化章节）。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-integration -am test
```

## 相关文档

- [根 README](../../README.md)
- [能力目录](../../docs/02-architecture/capability-catalog.md)
- [部署文档](../../docs/05-operations/deployment.md)
