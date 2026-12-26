# apex-infrastructure-integration（共享第三方集成能力）

> 模块坐标：`com.apex.scaffold:apex-infrastructure-integration` · 打包：`jar` · 上级：`apex-shared-parent`
> 依据：本模块 `pom.xml`（description：共享基础设施能力：integration）与 `src/main` 实际结构

## 模块定位
共享第三方集成能力模块，沉淀短信、微信 / 企业微信、邮件、Excel 导出、加密、审计与检索引擎 / 日志后端配置等通用适配，供业务库按需装配。

## 职责边界
- 短信：创蓝（`chuanglan`）网关、请求签名、模板 / 闪信客户端与手机号解密策略。
- 微信生态：公众号、小程序、企业微信的属性配置、网关与服务（OAuth、模板消息、素材、统计等）。
- 通用集成：邮件服务、EasyExcel 导出、`DefaultEncryptionService` 与密钥提供、默认审计日志服务。
- 外部组件配置：`MeilisearchConfig`、`LokiConfig` 与业务指标服务。
- 不负责：业务侧的调用编排与凭据策略；MQTT 设备接入属 `apex-integration` 业务库，不在本模块。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-domain` | 复用共享领域契约（如网关端口）与模型 |
| `apex-common` | 复用共享上下文、异常与工具约定 |
| `apex-infrastructure-remote` | 复用受管 WebClient 与调用日志能力发起第三方 HTTP 调用 |
| `apex-infrastructure-cache` | 仅 `test` scope，测试期使用缓存能力 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com/apex/scaffold/infrastructure/chuanglan` | 创蓝短信网关、签名、短信 / 闪信客户端与解密策略 |
| `com/apex/scaffold/infrastructure/wechat` | 公众号 / 小程序 / 企业微信配置、DTO、网关与服务 |
| `com/apex/scaffold/infrastructure/{mail,excel,encryption,audit,security}` | 邮件、Excel 导出、加密服务、审计与安全实现 |
| `com/apex/scaffold/infrastructure/{config,metrics}` | Meilisearch / Loki 配置与业务指标服务 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-infrastructure-integration -am test
```

## 相关文档

- [根 README](../../README.md)
- [基础设施组件](../../docs/02-architecture/legacy/infrastructure-components.md)
