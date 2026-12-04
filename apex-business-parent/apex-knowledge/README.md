# apex-knowledge（知识库业务库）

> 模块坐标：`com.apex.scaffold:apex-knowledge` · 打包：`jar` · 上级：`apex-business-parent`
> 依据：本模块 `pom.xml`、`src/main/java` 与 `KnowledgeProperties`

## 模块定位

知识库领域业务 JAR 库，实现知识空间、文档摄取（Tika 解析、分块、向量化）、Meilisearch hybrid 检索与 RAG 问答编排的 DDD 分层。本模块不是运行模块，协议层（Router/Handler）位于 `apex-knowledge-service`。

## 职责边界

- `domain` 定义知识空间/文档/分块/会话模型、仓储端口与解析/向量化/检索/问答端口。
- `application` 提供摄取、文档、空间、检索、问答应用服务与清理租约任务。
- `infrastructure` 实现 Tika 解析、OpenAI 兼容向量化与对话、Meilisearch 索引、MyBatis-Plus 持久化。
- `config` 提供 `apex.knowledge` 属性、Meilisearch 装配与能力降级兜底。
- 不负责：HTTP 路由、服务启动与数据库迁移（在运行模块与服务侧维护）。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 共享基础能力 |
| `apex-infrastructure-persistence` | MyBatis-Plus 拦截器链与持久化基础 |
| `apex-storage-spring-boot-starter` | 知识文档对象存取（复用五后端存储） |

外部依赖：`tika-core`、`tika-parsers-standard-package`（文本解析）、`meilisearch-java`（索引写入）。

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.knowledge.domain` | 领域模型、领域服务与 gateway 端口 |
| `com.apex.scaffold.knowledge.application` | 应用服务、DTO、Assembler 与任务 |
| `com.apex.scaffold.knowledge.infrastructure` | 解析、向量化、对话、检索与持久化适配 |
| `com.apex.scaffold.knowledge.config` / `support` | 配置属性、能力降级与缓存支撑 |

## 使用方式

被 `apex-knowledge-service` 以库形式依赖；能力按开关独立降级，属性前缀 `apex.knowledge`：`embedding.enabled`（缺省 `false`）、`chat.enabled`（缺省 `false`）、`meilisearch.enabled`、`cleanup.enabled`（缺省 `true`），另有 `ingest.*`、`search.*`、`storage.*` 等分组。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-knowledge -am test
```

## 相关文档

- [根 README](../../README.md)
- [RAG 知识库实施方案](../../docs/08-project-management/plans/RAG知识库实施方案.md)
