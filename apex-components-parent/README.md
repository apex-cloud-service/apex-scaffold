# apex-components-parent（业务组件聚合）

> 模块坐标：`com.apex.scaffold:apex-components-parent` · 打包：`pom` · 上级：`apex-scaffold`
> 依据：本模块 `pom.xml` 的 `<modules>` 与各子模块实际 `src/main` 结构；模块清单以根 `pom.xml` 为准

## 模块定位

六个脚手架能力库（system/auth/workflow/file/office/integration）的聚合与构建管理入口，直接继承根 POM，只负责聚合与统一构建配置，自身不产出运行代码。各能力库被对应的 `apex-*-service` 运行模块依赖并装配，本分组不改变各库的坐标、依赖与打包行为。

## 聚合子模块

| 子模块 | 职责 |
| --- | --- |
| `apex-system` | 系统能力库：用户/组织/权限/租户/配置/日志/开放平台，协议层保留在库内 `interfaces/router`、`interfaces/handler` |
| `apex-auth` | 认证授权能力库：登录、JWT/JWKS 令牌签发与轮换、OAuth2、MFA/TOTP、IP 访问控制 |
| `apex-workflow` | 工作流能力库：流程定义、实例推进、任务审批与超时调度 |
| `apex-file` | 文件能力库：文件/文档/图表领域模型与应用服务，对象存储 SPI（Local/MinIO/火山 TOS）适配 |
| `apex-office` | 办公能力库：组织、审批、日历、会议室、站内信与三平台（钉钉/飞书/企业微信）同步 |
| `apex-integration` | 集成能力库：connector（连接器/凭据/出站调用/入站 webhook）与 device（设备注册/影子/遥测/命令/规则）双子域 |

## 边界

- 业务库只实现项目专属模型、规则、用例、领域端口及适配，通用框架由 shared / starters 提供。
- 不复制安全、数据源、缓存、消息、日志、调度框架到业务库；协议层归属按域保留既有例外（system、integration）。
- `apex-integration` 聚合在本分组，但 `parent` 仍为 `apex-services-bom`（`relativePath` 跨两级），聚合不等于继承。
- 分组 POM 不注入整套设施依赖，也不激活 Boot repackage / Shade；叶子依赖、scope 与打包行为由各自 POM 决定。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B clean verify                    # 从根构建全量反应堆
mvnd -T4 -B -pl :apex-file -am test         # 按坐标构建单个能力库及其依赖
```

注意：`-pl :apex-components-parent -am test` 只校验本 POM，不包含聚合子模块。

## 相关文档

- [根 README](../README.md)
- [AGENTS.md](../AGENTS.md)
- [架构总览](../docs/02-architecture/architecture-overview.md)
- [能力目录](../docs/02-architecture/capability-catalog.md)
- [开发手册](../docs/01-guides/developer-handbook.md)
