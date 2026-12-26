# 01. 使用指南

本目录包含功能使用指南、最佳实践和问题排查文档。

---

## 📚 核心指南

### [最佳实践](./best-practices.md)

开发最佳实践和代码规范

- DDD 领域建模最佳实践
- WebFlux 响应式编程规范
- 缓存使用最佳实践
- 事务管理规范
- 异常处理规范

### [开发手册](./developer-handbook.md)

完整的开发指南和操作手册

- 开发环境配置
- 项目结构说明
- 开发流程规范
- 代码提交规范
- 版本发布流程

### [故障排查](./troubleshooting.md)

常见问题诊断和解决方案

- 启动失败问题
- 数据库连接问题
- Redis 连接问题
- 端口冲突问题
- 性能问题排查

---

## 🔧 功能指南

### 工作流

- [工作流指南](./workflow-guide.md) - 工作流引擎使用
- [工作流设计器](./workflow-designer-guide.md) - 流程设计
- [工作流监控](./workflow-monitor-guide.md) - 流程监控

### 数据与权限

- [数据权限使用](./data-scope-usage.md) - 数据权限过滤
- [数据权限参考](./data-scope-reference.md) - 数据权限API
- [数据源切换](./data-source-switch-usage.md) - 主从切换
- [审计日志](./audit-log-usage.md) - 操作审计

### 消息中间件

- [RocketMQ 指南](./messaging/README.md) - RocketMQ 使用与优化文档

### 认证与授权

- [SSO 实施指南](./sso-implementation-guide.md) - 单点登录
- [Keycloak 集成](./keycloak-integration-guide.md) - Keycloak 接入
- [OAuth2 集成](./oauth2-integration-guide.md) - OAuth2 授权
- [SSO OAuth2 Keycloak 完整文档](./sso-oauth2-keycloak-complete.md) - 完整方案

### 安全加固

- [SAML 签名算法配置](./saml-signature-algorithm-configuration.md) - SAML 签名算法调整
- [安全特性配置](./security-features-configuration.md) - 安全功能配置说明
- [安全修复实施指南](./security-fixes-implementation-guide.md) - 安全修复落地步骤
- [安全修复验证指南](./security-fixes-verification-guide.md) - 安全修复验证方法

### 其他功能

- [文档搜索指南](./doc-search-guide.md) - 全文搜索
- [定时任务分页查询](./job-query-feature-guide.md) - 定时任务分页查询功能
- [SPI 插件指南](./spi-plugin-guide.md) - 插件开发
- [分布式隔离](./distributed-bulkhead-guide.md) - 资源隔离
- [读降级指南](./read-degradation-guide.md) - 降级策略
- [消息中间件](./message-middleware.md) - 消息队列
- [物料使用指南](./materials-usage-guide.md) - 物料管理

---

## 🚀 快速链接

- [返回文档中心](../README.md)
- [快速开始](../00-getting-started/README.md)
- [架构设计](../02-architecture/README.md)
- [开发文档](../04-development/README.md)

---

**最后更新**: 2026-09-12


## 同层文档索引（2026-12-26 补登）

- [doc-search-changelog.md](./doc-search-changelog.md)
- [doc-search-fix.md](./doc-search-fix.md)
- [doc-search-readme.md](./doc-search-readme.md)
- [domain-event-outbox-guide.md](./domain-event-outbox-guide.md)
- [office-platform-integration-guide.md](./office-platform-integration-guide.md)
- [office-platform-phase2-guide.md](./office-platform-phase2-guide.md)
- [tenant-isolation-guide.md](./tenant-isolation-guide.md)
- [实施策略建议.md](./实施策略建议.md)
- [新对话启动文档.md](./新对话启动文档.md)
