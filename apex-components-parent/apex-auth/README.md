# apex-auth（认证授权能力库）

> 模块坐标：`com.apex.scaffold:apex-auth` · 打包：`jar` · 上级：`apex-components-parent`
> 依据：本模块 `pom.xml` 与 `src/main` 实际结构；模块清单以根 `pom.xml` 为准

## 模块定位

认证授权域能力库，提供登录、JWT/JWKS 令牌签发与轮换、OAuth2 元数据、MFA/TOTP、密码策略与 IP 访问控制等能力，由 `apex-auth-service` 装配并对外暴露令牌端点。库内聚焦领域与应用逻辑，以及认证相关基础设施适配。

## 职责边界

- 维护认证领域模型（用户令牌、令牌对、校验结果）与仓储端口、JWT 密钥材料服务。
- 编排登录、令牌签发/刷新/撤销、OAuth2 元数据与开放平台授权范围等用例。
- 实现在线令牌黑名单（Redis）、令牌加密、KMS、MyBatis-Plus/R2DBC 持久化与安全过滤器。
- 不负责：HTTP 路由与令牌端点的注册由 `apex-auth-service` 承担；本模块 `src/main/resources` 下无 `db/migration`，auth 域迁移脚本随运行模块维护。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 统一响应、异常、注解与工具 |
| `apex-domain` | 共享领域基类与端口契约 |
| `apex-infrastructure-integration` | 邮件、加密密钥提供等 SPI 能力 |
| `apex-api-contract` | 跨服务认证校验契约与共享 DTO |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `auth/application/service` | 登录、令牌签发/轮换、OAuth2 元数据等应用服务 |
| `auth/application/aspect`、`assembler`、`dto` | 授权切面、对象转换与传输对象 |
| `auth/domain/model`、`permission`、`repository`、`service` | 令牌与用户模型、权限、仓储端口、JWT 密钥材料服务 |
| `auth/infrastructure/security`、`encryption`、`kms`、`persistence` | 黑名单、加密、KMS 与持久化适配 |
| `auth/openplatform` | 开放平台授权范围定义（`OpenAppScopes`） |
| `auth/config`、`auth/autoconfigure` | OAuth2/可信代理配置属性与组件自动装配入口 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-auth -am test
```

## 相关文档

- [根 README](../../README.md)
- [安全特性配置](../../docs/01-guides/security-features-configuration.md)
- [OAuth2 对接指南](../../docs/01-guides/oauth2-integration-guide.md)
- [能力目录](../../docs/02-architecture/capability-catalog.md)
