# 代码生成器（模板开发功能）使用说明

> 版本：v2.0.0（2026-12-16，W2 重写：正式文件直出 + 前端 schema 模板）
> 模块：`apex-generator`（独立模块，仅依赖 FreeMarker 2.3.35 + Jackson，offline 可构建）

## 一、是什么

**DDD 五层代码生成器**：按一张业务表的结构定义（JSON），一键生成一套完整的通用 CRUD 代码，
覆盖脚手架的全部五层，风格与项目现有代码（Javadoc / Lombok / MapStruct / WebFlux 函数式端点）完全一致。

这是"模板开发功能"的核心载体：客户拿到脚手架后，业务模块不再手写样板代码，
改表 → 填 JSON → 跑脚本 → 得到可编译、可测试、可运行的完整模块。

**v2.0.0 变化（W2 重写）**：

| 旧行为 | 新行为 |
| --- | --- |
| `routerFragment.ftl` 产出「待粘贴片段」 | `router.ftl` 直接产出可编译的 `XRouter.java`（`@Configuration` + `@Bean` RouterFunction + `@RouterOperations`） |
| `migrationFragment.ftl` 产出单份 MySQL 片段 | `migrationMysql.ftl` + `migrationPostgresql.ftl` 产出 `db/migration/{mysql,postgresql}/Vn__create_*.sql` 正式文件 |
| 前端 `frontendList.ftl` / `frontendForm.ftl` 产出旧式手写页（内联 `el-table`/`el-form`/`FormRules`） | `frontendSchema.ftl` + `frontendIndex.ftl` 产出 **schema.ts + 3 行 index.vue**（ProPage 路线） |
| `frontendRouteFragment.ftl` 只给说明文字 | `frontendRegistration.ftl` 产出 VIEW_REGISTRY / 权限码 / sys_menu 三段登记片段 |
| 默认落盘 | **默认 dry-run**（只渲染不写文件），显式 `--write` 才落盘 |

## 二、生成产物（以 `Product` 表为例，共 14 个后端文件 + 4 个前端文件）

### 后端（`-o` 目录）

| 层 | 文件 | 说明 |
|---|---|---|
| domain | `domain/model/entity/ProductEntity.java` | 聚合根实体（BaseEntity + 工厂方法 + 领域行为） |
| domain | `domain/repository/ProductRepository.java` | 仓储接口（含 `page(pageNum, pageSize)`） |
| infrastructure | `infrastructure/persistence/po/ProductPO.java` | 持久化对象（`@TableName` + `@SuperBuilder`） |
| infrastructure | `infrastructure/persistence/mapper/ProductMapper.java` | MyBatis-Plus Mapper |
| infrastructure | `infrastructure/persistence/converter/ProductPoConverter.java` | MapStruct 双向转换器 |
| infrastructure | `infrastructure/persistence/repository/ProductRepositoryImpl.java` | 仓储实现（JDBC 线程池调度 + `selectPage` 分页） |
| application | `application/dto/{module}/ProductRequest.java` | 创建/更新请求 DTO（含校验注解） |
| application | `application/dto/{module}/ProductDTO.java` | 响应 DTO |
| application | `application/service/ProductService.java` | 应用服务（CRUD + 分页 + 日志） |
| interfaces | `interfaces/handler/{module}/ProductHandler.java` | 独立实现的函数式 Handler（`@RequirePermission` 权限点 + 分页端点，不依赖 system 模块的 BaseHandler） |
| interfaces | `interfaces/router/ProductRouter.java` | **可直接落位**的路由配置类（5 个 CRUD 端点 + `GET /page`） |
| 迁移 | `db/migration/mysql/V{n}__create_{table}.sql` | MySQL 正式 Flyway 迁移文件 |
| 迁移 | `db/migration/postgresql/V{n}__create_{table}.sql` | PostgreSQL 正式 Flyway 迁移文件（版本号与 MySQL 配对） |
| 测试 | `generated/ProductServiceTest.java` | 单元测试骨架（Mockito + StepVerifier） |

### 前端（`-f` 目录）

| 文件 | 说明 |
| --- | --- |
| `src/api/{module}/{entityVar}.ts` | 类型化 API 封装（列表走 `/admin-api/v1/{module}/{entityVar}s/page`，PageResponse 口径） |
| `src/views/{module}/{entityVar}/schema.ts` | **PageSchema 声明**：列 / 搜索 / 表单 / 行操作 / 权限码 / API 适配（`pageNum`/`pageSize` 原口径） |
| `src/views/{module}/{entityVar}/index.vue` | **3 行装配页**：`<ProPage :schema="renderSchema" />`，无内联样板 |
| `generated/{entityName}Registration.txt` | 登记片段：VIEW_REGISTRY 条目 + 权限码常量 + `sys_menu` 菜单记录 |

接入步骤（见登记片段）：
1. 在 `src/router/dynamic.ts` 的 `VIEW_REGISTRY` 注册组件；
2. 在 `src/constants/permissions.ts` 登记权限码；
3. 在后端 `sys_menu` 表新增目录/菜单/按钮记录；
4. 后端 Handler 已按 `@RequirePermission("${module}:${entityVar}:list")` 等权限点标注。

## 三、表结构定义（JSON）

```json
{
  "module": "demo",                        // 业务模块（DTO/Handler 子包名）
  "entityName": "Product",                 // 实体名（大驼峰）
  "tableName": "biz_product",              // 数据库表名
  "tableComment": "商品",                  // 表注释
  "basePackage": "com.apex.scaffold",      // 可选：目标业务库根包（默认 com.apex.scaffold；如 com.apex.scaffold.auth）
  "tenantAware": false,                    // 可选：开启后实体/PO/迁移统一带 tenant_id
  "fields": [
    { "name": "productName", "type": "String",       "comment": "商品名称", "required": true },
    { "name": "price",      "type": "BigDecimal",    "comment": "销售价格" },
    { "name": "stock",      "type": "Integer",       "comment": "库存数量" },
    { "name": "onSale",     "type": "Boolean",       "comment": "是否上架" },
    { "name": "launchAt",   "type": "LocalDateTime", "comment": "上架时间" }
  ]
}
```

支持类型：`String` / `Long` / `Integer` / `BigDecimal` / `Boolean` / `Double` / `LocalDateTime`，
自动推导数据库列名（驼峰→下划线）与 MySQL / PostgreSQL 两套建表类型。

- `basePackage`：默认 `com.apex.scaffold`（apex-system 布局）。生成到其他业务库时传该库的包前缀
  （如 `com.apex.scaffold.auth`），产物会落到对应的 `domain/application/infrastructure/interfaces` 包路径，
  `XEntity` 自动补 `com.apex.scaffold.domain.model.entity.BaseEntity` import（ADR-002 方案乙：协议层统一在业务库）。
- `stateMachine`：可选，字段名 + 初始状态 + 迁移列表；开启后实体生成 `transitionTo`、服务生成 `transition`。

## 四、使用方式

> **默认 dry-run**：只渲染并校验模板，不写任何文件。确认输出清单无误后加 `--write` 落盘。

```bash
# dry-run（默认）：打印将生成的 14 + 4 个文件，不落盘
./scripts/dev/codegen/generate.sh -i scripts/dev/codegen/examples/product.json -v 3

# 落盘（后端到 ./generated）
./scripts/dev/codegen/generate.sh -i scripts/dev/codegen/examples/product.json -o ./generated -v 3 --write

# 同时生成前端 schema 页（-f 指定 apex-admin-web 工程根目录）
./scripts/dev/codegen/generate.sh -i my-table.json -f /path/to/apex-admin-web --write
# 低代码导出包（--from-lowcode，与 -i 互斥）
./scripts/dev/codegen/generate.sh --from-lowcode /path/to/lowcode-export.json -o ./generated -v 2 -f /path/to/apex-admin-web --write
```

生成后放置：
1. 将 `com/apex/scaffold/...` 下的类整目录移入目标业务库（如 `apex-components-parent/apex-system/src/main/java`）；
   若使用了自定义 `basePackage`，移动 `com/apex/scaffold/<域>/...` 到对应业务库即可；
2. `interfaces/router/XRouter.java` 与 `interfaces/handler/.../XHandler.java` 是正式可编译文件，
   直接放入目标业务库的 `interfaces/` 目录（无需再手工粘贴到既有 Router）；
3. 将 `db/migration/{mysql,postgresql}/V{n}__create_*.sql` 成对移入目标域迁移目录，
   版本号取目标域当前最大 V 号递增（两套目录必须同版本号，`FlywayMigrationVersionTest` 校验）；
4. 将 `ProductServiceTest.java` 移入测试目录；
5. 前端按 `generated/{entityName}Registration.txt` 完成 3 处登记。

## 五、扩展模板

模板位于 `apex-tools-parent/apex-generator/src/main/resources/templates/`（FreeMarker 2.3.35），共 19 个：

- 后端：`entity / repository / po / mapper / converter / repositoryImpl / dtoRequest / dtoResponse / service / handler / router / migrationMysql / migrationPostgresql / serviceTest / databaseDeployment`
- 前端：`frontendApi / frontendSchema / frontendIndex / frontendRegistration`

自定义字段类型、校验规则、权限点或生成风格时，直接修改对应 `.ftl` 即可。

## 六、说明

- `apex-generator` 为独立工具模块，不参与主应用运行时依赖（主应用无需引入）。
- offline 构建说明：FreeMarker 锁定 2.3.35（本地仓库已有，BOM 默认 2.3.34 未下载，
  已显式指定版本并在本地移除 `_remote.repositories` 元数据以保证 offline 可解析）。
- 生成代码遵循项目全库规范（原项目名零残留、apex.* 命名空间、Javadoc 完整注释）。

## 七、验证边界

- `CodeGeneratorTest` 覆盖 23 个用例（含 Router 正式类、独立 Handler、`basePackage`、分页端点、MySQL/PostgreSQL 迁移、前端 schema/3 行 index/登记片段、dry-run 不落盘）。
- 生成物实测（2026-12-16）：`javac`（Lombok + MapStruct 注解处理）对 `Product` 示例 14 个 Java 文件零错误；
  ArchUnit 分层规则（domain/application/infrastructure 依赖方向 + MyBatis-Plus 隔离 + 时间字段类型）对生成类全通过；
  前端生成物在隔离副本中 `npx vue-tsc --noEmit` exit 0。
- 未验证：生成物未直接编入现有业务库运行（避免往仓库写示例业务代码），也未在真实 MySQL/PostgreSQL 上执行生成迁移。

> 配套图表：[52 DDD 代码生成流水线](../diagrams/architecture/codegen-pipeline.svg)
