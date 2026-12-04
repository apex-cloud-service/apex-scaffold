# apex-office（办公协同能力库）

> 模块坐标：`com.apex.scaffold:apex-office` · 打包：`jar` · 上级：`apex-components-parent`
> 依据：本模块 `pom.xml` 与 `src/main` 实际结构；模块清单以根 `pom.xml` 为准

## 模块定位

办公协同域能力库，覆盖组织架构、审批、日历、会议室、站内信/消息与钉钉/飞书/企业微信三平台同步，由 `apex-office-service` 装配并对外提供 HTTP、WebSocket 路由。库内提供领域模型、应用用例与办公平台适配。

## 职责边界

- 编排组织同步、审批、日历、会议室、文档与消息等应用用例。
- 维护办公领域模型、OAuth 客户端与仓储/端口契约。
- 实现钉钉、飞书、企业微信平台客户端、OAuth state 安全校验与消息投递渠道。
- 提供 `notify`（通知模板与投递）、`off`（站内信/组织同步）与 `meetingroom` 三个子域。
- 不负责：HTTP 请求路由与 WebSocket 握手路由由 `apex-office-service` 注册；本模块 `src/main/resources` 下无 `db/migration`。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 统一响应、异常、注解与工具 |
| `apex-domain` | 共享领域基类与端口契约 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `office/application` | 组织同步、审批、日历、会议室、消息、文档与后台管理等应用服务 |
| `office/domain` | 审批/日历/文档/消息模型、办公平台与 OAuth 模型、端口 |
| `office/infrastructure/client`、`security`、`spi` | 钉钉/飞书/企业微信客户端、OAuth state 安全与平台 SPI |
| `office/infrastructure/persistence`、`po`、`mapper` | 持久化适配与 MyBatis-Plus Mapper |
| `office/notify`、`office/off`、`office/meetingroom` | 通知、站内信与会议室子域（application/domain/infrastructure） |
| `office/autoconfigure/OfficeComponentAutoConfiguration` | 组件自动装配入口 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-office -am test
```

## 相关文档

- [根 README](../../README.md)
- [办公平台对接指南](../../docs/01-guides/office-platform-integration-guide.md)
- [能力目录](../../docs/02-architecture/capability-catalog.md)
