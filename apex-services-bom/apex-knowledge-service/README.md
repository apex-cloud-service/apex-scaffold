# apex-knowledge-service（知识库服务）

> 模块坐标：`com.apex.scaffold:apex-knowledge-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.knowledgeservice.KnowledgeServiceApplication` · 默认端口：`8100`
> 依据：本模块 `pom.xml`、`application*.yml` 与 `src/main` 实际结构

## 模块定位

知识库可选运行模块，装配 `apex-knowledge` 业务库，使用独立 `apex_knowledge` 库。承载知识空间、文档摄取（Tika 解析/分块/向量化）、Meilisearch hybrid 检索与 RAG 问答编排，支持索引/向量化/问答能力级降级。不接入 job 与 seata starter，不扩大标准发布集合。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `KnowledgeServiceApplication` |
| 默认业务端口 | `8100`（`SERVER_PORT` / `KNOWLEDGE_PORT` 可覆盖；宿主 8099 被 XXL 控制台占用故跳过） |
| 配置来源 | `src/main/resources/application*.yml`（含 dev）+ 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 有 `db/migration/{mysql,postgresql}` |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-knowledge` | 知识库业务实现（摄取/检索/问答） |
| `apex-common` | 共享基础能力 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `knowledgeservice` | 启动类与知识库服务装配 |
| `knowledgeservice/config` | 安全、数据源、检索等配置 |
| ~~`knowledgeservice/interfaces`~~ | **已迁出**（2026-12-15 ADR-002 方案乙）→ 见 `apex-business-parent/apex-knowledge` 的 `knowledge/interfaces` |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-knowledge-service -am package
java -jar apex-services-bom/apex-knowledge-service/target/apex-knowledge-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [API 路由](../../docs/03-api/API_ROUTES.md)
