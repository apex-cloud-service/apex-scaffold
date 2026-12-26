# apex-generator（DDD 五层代码生成器）

> 模块坐标：`com.apex.scaffold:apex-generator` · 打包：`jar` · 上级：`apex-tools-parent`
> 依据：本模块 `pom.xml`、`GeneratorCli` 源码与 `src/main/resources/templates`

## 模块定位

命令行代码生成器：读取表结构 JSON 定义，按 FreeMarker 模板生成 entity、repository、PO、Mapper、Converter、RepositoryImpl、Service、DTO、Handler、Router（正式文件）、MySQL/PostgreSQL 迁移文件与测试，以及可选前端 schema 页（schema.ts + 3 行 index.vue + 登记片段）。

另支持 `--from-lowcode <package.json>` 低代码导出包模式：为每个数据模型在 `<outputDir>/<modelCode>/` 下生成 MySQL/PostgreSQL 成对 Flyway 迁移与 DDD 分层骨架（Entity/DTO/Repository/PO/Mapper/Handler/Router）；`many-to-one` 关系会生成联表展示字段与 Mapper `selectWithRelationsById` 联表查询（同包目标自动取物理表与首个 string 字段；跨包目标使用 `targetTable`/`targetDisplayField`，缺省按 `lc_<targetModelCode>` 与 `name` 推导）；`one-to-many` 关系生成子表集合字段与 Mapper 子表查询（同包目标使用目标 PO/DTO/Entity，跨包目标使用 `Map<String, Object>` 并以 `fieldCode` 作为子表外键列）；指定 `-f` 时为页面生成占位页与 schema JSON、为表单生成 `Form.vue` 占位组件与 `schema.json`；不覆盖已存在文件，冲突列清单跳过。

## 职责边界

- `GeneratorCli` 解析 `-i/--from-lowcode/-o/-v/-f/--write/--dry-run` 参数并驱动生成；**缺省 dry-run**（只渲染不落盘）；`-i` 文件顶层含 `models` 数组时自动识别为低代码导出包。
- `CodeGenerator` 渲染模板并落盘（`--write` 时）；`TableDefinition` / `FieldDefinition` 等描述输入模型。
- `LowCodePackageGenerator` 处理低代码导出包（`LowCodePackage` / `LowCodeModel` / `LowCodeField` / `LowCodeRelation` / `LowCodeForm` / `LowCodePage` 等），输出 `LowCodeGenerationResult`（计划文件、写入文件、冲突清单）；生成 Java 产物由 `apex-system` 的 `LowCodeGeneratedCodeCompileTest` 用真实 `javac` 编译校验。
- `StateMachineDefinition` / `StateTransitionDefinition` 支持状态机相关代码生成。
- `DatabaseDeploymentConfig` 与 `databaseDeployment.ftl` 生成数据库部署配置。
- 不负责：读取数据库元数据、执行迁移或运行生成结果（编译校验由消费方测试承担）。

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

java -cp <classpath> com.apex.scaffold.generator.GeneratorCli \
     --from-lowcode <lowcode-package.json> -o ./generated [-v <migrationVersion>] [-f <frontendDir>] [--write|--dry-run]
```

`-i` 与 `--from-lowcode` 互斥且二选一必填；`-o` 缺省 `./generated`，`-v` 缺省 `2`；
**缺省 dry-run 不写文件，需显式 `--write` 落盘**；低代码模式写入前检查冲突，已存在文件跳过不覆盖并输出冲突摘要；
未知参数、缺少参数值或同时指定 `-i` 与 `--from-lowcode` 会打印用法并以退出码 2 结束。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-generator -am test
```

## 相关文档

- [根 README](../../README.md)
- [代码生成器使用说明](../../docs/04-development/codegen.md)
