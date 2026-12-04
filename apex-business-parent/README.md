# apex-business-parent（项目业务库聚合）

> 模块坐标：`com.apex.scaffold:apex-business-parent` · 打包：`pom` · 上级：`apex-scaffold`
> 依据：本模块 `pom.xml` 的 `<modules>` 与 `apex-knowledge` 实际结构

## 模块定位

项目专属业务 JAR 库的聚合与构建管理入口。本组只收纳业务库，通用框架能力由 `apex-shared-parent`、`apex-components-parent` 与 `apex-starters-parent` 提供。

## 聚合子模块

| 子模块 | 职责 |
| --- | --- |
| `apex-knowledge` | 知识库业务库：知识空间、文档摄取、混合检索与 RAG 问答编排（非运行模块） |

## 继承与边界

- `packaging=pom`，只做聚合与配置，不自动注入整套设施依赖。
- 不激活 Boot repackage 或 Shade；业务库打包行为由 `apex-knowledge` POM 保留。
- 独立运行模块统一登记在 `apex-services-bom`，不在本组重复聚合；知识库的运行模块是 `apex-knowledge-service`。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-business-parent -am test
```

## 相关文档

- [根 README](../README.md)
- [项目治理与协作规范](../AGENTS.md)
