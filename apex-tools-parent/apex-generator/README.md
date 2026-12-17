# apex-generator（DDD 五层代码生成器）

> 模块坐标：`com.apex.scaffold:apex-generator` · 打包：`jar` · 上级：`apex-tools-parent`
> 依据：本模块 `pom.xml`、`GeneratorCli` 源码与 `src/main/resources/templates`

## 模块定位

命令行代码生成器：读取表结构 JSON 定义，按 FreeMarker 模板生成 entity、repository、PO、Mapper、Converter、RepositoryImpl、Service、DTO、Handler、Router（正式文件）、MySQL/PostgreSQL 迁移文件与测试，以及可选前端 schema 页（schema.ts + 3 行 index.vue + 登记片段）。

## 职责边界

- `GeneratorCli` 解析 `-i/-o/-v/-f/--write/--dry-run` 参数并驱动生成；**缺省 dry-run**（只渲染不落盘）。
- `CodeGenerator` 渲染模板并落盘（`--write` 时）；`TableDefinition` / `FieldDefinition` 等描述输入模型。
- `StateMachineDefinition` / `StateTransitionDefinition` 支持状态机相关代码生成。
- `DatabaseDeploymentConfig` 与 `databaseDeployment.ftl` 生成数据库部署配置。
- 不负责：读取数据库元数据、执行迁移或编译生成结果。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| 无内部依赖 | 仅使用 FreeMarker、Jackson 与 SLF4J |

外部依赖：`freemarker`、`jackson-databind`、`slf4j-api`；`lombok` 为 `provided`。

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.generator` | CLI、生成器主体与输入模型定义 |
| `templates/*.ftl` | 19 个模板：后端五层 + 正式 Router + MySQL/PostgreSQL 迁移 + 测试；前端 API / schema / index / 登记片段 |

## 使用方式

```bash
java -cp <classpath> com.apex.scaffold.generator.GeneratorCli \
     -i <table-definition.json> -o ./generated [-v <migrationVersion>] [-f <frontendDir>] [--write|--dry-run]
```

`-o` 缺省 `./generated`，`-v` 缺省 `2`；**缺省 dry-run 不写文件，需显式 `--write` 落盘**；
未知参数或缺少参数值会打印用法并以退出码 2 结束。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-generator -am test
```

## 相关文档

- [根 README](../../README.md)
- [代码生成器使用说明](../../docs/04-development/codegen.md)
