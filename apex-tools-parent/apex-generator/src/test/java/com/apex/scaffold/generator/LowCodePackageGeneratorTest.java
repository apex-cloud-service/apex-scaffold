package com.apex.scaffold.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 低代码导出包代码生成器单元测试。
 *
 * <p>覆盖 dry-run 文件清单、写入产物、MySQL/PostgreSQL 迁移与类型映射、
 * 多模型版本递增、冲突不覆盖、空包与非法输入校验等场景。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
class LowCodePackageGeneratorTest {

    @TempDir
    Path tempDir;

    private LowCodePackageGenerator generator;

    private LowCodePackage samplePackage;

    /**
     * 初始化生成器与示例低代码导出包。
     *
     * @throws Exception 解析示例 JSON 失败
     */
    @BeforeEach
    void setUp() throws Exception {
        generator = new LowCodePackageGenerator();
        samplePackage = parse("""
                {
                  "exportVersion": "1",
                  "models": [{
                    "code": "customer",
                    "name": "客户",
                    "physicalTable": "lc_customer",
                    "description": "客户主数据",
                    "fields": [
                      {"fieldCode": "name", "label": "名称", "type": "string", "length": 64, "nullable": false, "indexed": true, "sort": 1},
                      {"fieldCode": "remark", "label": "备注", "type": "text", "nullable": true, "sort": 2},
                      {"fieldCode": "age", "label": "年龄", "type": "number", "nullable": true, "sort": 3},
                      {"fieldCode": "balance", "label": "余额", "type": "decimal", "precision": 2, "nullable": true, "sort": 4},
                      {"fieldCode": "active", "label": "是否启用", "type": "boolean", "nullable": true, "defaultValue": "true", "sort": 5},
                      {"fieldCode": "birth_date", "label": "生日", "type": "date", "nullable": true, "sort": 6},
                      {"fieldCode": "joined_at", "label": "加入时间", "type": "datetime", "nullable": true, "sort": 7},
                      {"fieldCode": "extra", "label": "扩展信息", "type": "json", "nullable": true, "sort": 8},
                      {"fieldCode": "status", "label": "状态", "type": "enum", "length": 16, "enumOptions": "A,B", "defaultValue": "A", "nullable": true, "sort": 9}
                    ],
                    "relations": [
                      {"fieldCode": "owner_id", "targetModelCode": "user", "relationType": "many-to-one"}
                    ]
                  }],
                  "forms": [{"code": "customer_form", "name": "客户表单", "schemaJson": "{}"}],
                  "pages": [{
                    "code": "customer_page",
                    "name": "客户列表",
                    "routePath": "/lowcode/customer",
                    "schemaJson": "{\\"key\\":\\"customer\\",\\"columns\\":[\\"name\\"]}"
                  }]
                }
                """);
    }

    @Test
    @DisplayName("dry-run - 输出后端文件清单且不写任何文件")
    void dryRun_ReturnsFileListWithoutWriting() throws Exception {
        Path outputRoot = tempDir.resolve("backend");

        LowCodeGenerationResult result = generator.generate(samplePackage, outputRoot, 2);

        assertThat(result.getBackendFiles())
                .hasSize(9)
                .contains(
                        "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java",
                        "customer/src/main/java/com/apex/scaffold/customer/application/dto/CustomerDTO.java",
                        "customer/src/main/java/com/apex/scaffold/customer/domain/repository/CustomerRepository.java",
                        "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/po/CustomerPO.java",
                        "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/mapper/CustomerMapper.java",
                        "customer/src/main/java/com/apex/scaffold/customer/interfaces/handler/CustomerHandler.java",
                        "customer/src/main/java/com/apex/scaffold/customer/interfaces/router/CustomerRouter.java",
                        "customer/src/main/resources/db/migration/mysql/V2__create_lc_customer.sql",
                        "customer/src/main/resources/db/migration/postgresql/V2__create_lc_customer.sql");
        assertThat(result.getFrontendFiles()).isEmpty();
        assertThat(result.getWrittenFiles()).isEmpty();
        assertThat(result.getConflicts()).isEmpty();
        assertThat(Files.exists(outputRoot)).isFalse();
    }

    @Test
    @DisplayName("write - 写入模型目录、DDD 骨架与成对迁移，并生成前端占位页")
    void write_GeneratesBackendAndFrontendFiles() throws Exception {
        Path outputRoot = tempDir.resolve("backend");
        Path frontendRoot = tempDir.resolve("frontend");

        LowCodeGenerationResult result = generator.generate(samplePackage, outputRoot, 2, frontendRoot, true);

        assertThat(result.getBackendFiles()).hasSize(9);
        assertThat(result.getFrontendFiles())
                .containsExactly(
                        "src/views/lowcode/generated/customer_page/index.vue",
                        "src/views/lowcode/generated/customer_page/schema.json",
                        "src/views/lowcode/generated/customer_form/Form.vue",
                        "src/views/lowcode/generated/customer_form/schema.json");
        assertThat(result.getWrittenFiles()).hasSize(13);
        assertThat(result.getConflicts()).isEmpty();

        String entity = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java"));
        assertThat(entity)
                .contains("package com.apex.scaffold.customer.domain.model;")
                .contains("public class CustomerEntity implements Serializable")
                .contains("private String name;")
                .contains("private BigDecimal balance;")
                .contains("private LocalDate birthDate;")
                .contains("private LocalDateTime joinedAt;")
                .contains("private Boolean active;")
                .contains("private Long age;")
                .contains("private String extra;")
                .contains("private String status;")
                .contains("private Long id;")
                .contains("private String tenantId;")
                .contains("private Integer version;")
                .contains("private Integer deleted;")
                .contains("private LocalDateTime createTime;")
                .contains("private LocalDateTime updateTime;")
                .contains("@author Apex Team")
                .contains("@since 1.0.0");

        String dto = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/application/dto/CustomerDTO.java"));
        assertThat(dto)
                .contains("package com.apex.scaffold.customer.application.dto;")
                .contains("@Schema(description = \"客户响应\")")
                .contains("public class CustomerDTO")
                .contains("@Schema(description = \"名称\")")
                .contains("private String name;");

        String repository = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/domain/repository/CustomerRepository.java"));
        assertThat(repository)
                .contains("package com.apex.scaffold.customer.domain.repository;")
                .contains("public interface CustomerRepository")
                .contains("Mono<CustomerEntity> findById(Long id);")
                .contains("Mono<List<CustomerEntity>> findAll();")
                .contains("Mono<Integer> insert(CustomerEntity entity);")
                .contains("Mono<Integer> updateById(CustomerEntity entity);")
                .contains("Mono<Integer> deleteById(Long id);");

        String po = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/po/CustomerPO.java"));
        assertThat(po)
                .contains("package com.apex.scaffold.customer.infrastructure.persistence.po;")
                .contains("@TableName(\"lc_customer\")")
                .contains("@TableId(type = IdType.ASSIGN_ID)")
                .contains("public class CustomerPO")
                .contains("private String name;");

        String mapper = Files.readString(
                outputRoot.resolve(
                        "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/mapper/CustomerMapper.java"));
        assertThat(mapper)
                .contains("package com.apex.scaffold.customer.infrastructure.persistence.mapper;")
                .contains("@Mapper")
                .contains("public interface CustomerMapper extends BaseMapper<CustomerPO> {")
                .contains("LEFT JOIN lc_user r ON t.owner_id = r.id")
                .contains("selectWithRelationsById(@Param(\"id\") Long id);");

        String handler = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/interfaces/handler/CustomerHandler.java"));
        assertThat(handler)
                .contains("package com.apex.scaffold.customer.interfaces.handler;")
                .contains("@Component")
                .contains("@Tag(name = \"低代码数据-客户\"")
                .contains("private final CustomerRepository customerRepository;")
                .contains("public CustomerHandler(CustomerRepository customerRepository)")
                .contains("@RequirePermission(\"lowcode:data:customer:read\")")
                .contains("@RequirePermission(\"lowcode:data:customer:create\")")
                .contains("@RequirePermission(\"lowcode:data:customer:update\")")
                .contains("@RequirePermission(\"lowcode:data:customer:delete\")")
                .contains("@Operation(operationId = \"lowcodeDataCustomerList\"")
                .contains("@OperationLog(module = \"客户\", type = OperationLog.OperationType.INSERT")
                .contains("public Mono<ServerResponse> list(ServerRequest request)")
                .contains("public Mono<ServerResponse> detail(ServerRequest request)")
                .contains("public Mono<ServerResponse> create(ServerRequest request)")
                .contains("public Mono<ServerResponse> update(ServerRequest request)")
                .contains("public Mono<ServerResponse> delete(ServerRequest request)")
                .doesNotContain("BaseHandler")
                .doesNotContain("CustomerService");

        String router = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/interfaces/router/CustomerRouter.java"));
        assertThat(router)
                .contains("package com.apex.scaffold.customer.interfaces.router;")
                .contains("@Configuration")
                .contains("public RouterFunction<ServerResponse> lowcodeDataCustomerRoutes(CustomerHandler handler)")
                .contains("\"/admin-api/v1/lowcode/data/customer\"")
                .contains("handler::list")
                .contains("handler::detail")
                .contains("handler::create")
                .contains("handler::update")
                .contains("handler::delete")
                .contains("path = \"/admin-api/v1/lowcode/data/customer/{id}\"")
                .contains("@RouterOperations");

        String frontendIndex =
                Files.readString(frontendRoot.resolve("src/views/lowcode/generated/customer_page/index.vue"));
        assertThat(frontendIndex)
                .contains("客户列表")
                .contains("路由：/lowcode/customer")
                .contains("schema.json");
        String schemaJson =
                Files.readString(frontendRoot.resolve("src/views/lowcode/generated/customer_page/schema.json"));
        assertThat(schemaJson).contains("\"key\" : \"customer\"").contains("\"name\"");
    }

    @Test
    @DisplayName("migration - MySQL/PostgreSQL 类型映射、索引与字段顺序正确")
    void migration_RendersTypesIndexesAndOrder() throws Exception {
        Path outputRoot = tempDir.resolve("backend");
        generator.generate(samplePackage, outputRoot, 2, null, true);

        String mysql = Files.readString(
                outputRoot.resolve("customer/src/main/resources/db/migration/mysql/V2__create_lc_customer.sql"));
        assertThat(mysql)
                .contains("CREATE TABLE IF NOT EXISTS `lc_customer`")
                .contains("`name` VARCHAR(64) NOT NULL COMMENT '名称'")
                .contains("`remark` TEXT NULL COMMENT '备注'")
                .contains("`age` BIGINT NULL COMMENT '年龄'")
                .contains("`balance` DECIMAL(18,2) NULL COMMENT '余额'")
                .contains("`active` TINYINT(1) NULL DEFAULT 1 COMMENT '是否启用'")
                .contains("`birth_date` DATE NULL COMMENT '生日'")
                .contains("`joined_at` DATETIME NULL COMMENT '加入时间'")
                .contains("`extra` JSON NULL COMMENT '扩展信息'")
                .contains("`status` VARCHAR(16) NULL DEFAULT 'A' COMMENT '状态'")
                .contains("`version`     INT")
                .contains("`deleted`     TINYINT(1)")
                .contains("`create_time` DATETIME")
                .contains("`update_time` DATETIME")
                .contains("PRIMARY KEY (`id`)")
                .contains("KEY `idx_lc_customer_tenant_id` (`tenant_id`)")
                .contains("KEY `idx_lc_customer_name` (`name`)")
                .contains("COMMENT='客户'")
                .contains("-- V2: 创建 客户表（MySQL）");
        assertThat(mysql.indexOf("`name`")).isLessThan(mysql.indexOf("`remark`"));
        assertThat(mysql.indexOf("`status`")).isLessThan(mysql.indexOf("`version`"));
        assertThat(mysql.indexOf("`version`")).isLessThan(mysql.indexOf("`deleted`"));
        assertThat(mysql.indexOf("`deleted`")).isLessThan(mysql.indexOf("`create_time`"));
        assertThat(mysql.indexOf("`create_time`")).isLessThan(mysql.indexOf("`update_time`"));

        String postgresql = Files.readString(
                outputRoot.resolve("customer/src/main/resources/db/migration/postgresql/V2__create_lc_customer.sql"));
        assertThat(postgresql)
                .contains("CREATE TABLE IF NOT EXISTS lc_customer")
                .contains("name VARCHAR(64) NOT NULL")
                .contains("remark TEXT")
                .contains("age BIGINT")
                .contains("balance DECIMAL(18,2)")
                .contains("active SMALLINT DEFAULT 1")
                .contains("birth_date DATE")
                .contains("joined_at TIMESTAMP")
                .contains("extra JSONB")
                .contains("status VARCHAR(16) DEFAULT 'A'")
                .contains("version     INT          NOT NULL DEFAULT 0")
                .contains("deleted     SMALLINT     NOT NULL DEFAULT 0")
                .contains("create_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP")
                .contains("update_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP")
                .contains("CREATE INDEX IF NOT EXISTS idx_lc_customer_tenant_id ON lc_customer (tenant_id);")
                .contains("CREATE INDEX IF NOT EXISTS idx_lc_customer_name ON lc_customer (name);")
                .contains("COMMENT ON TABLE lc_customer IS '客户';")
                .contains("COMMENT ON COLUMN lc_customer.name IS '名称';")
                .contains("-- V2: 创建 客户表（PostgreSQL）")
                .doesNotContain("`");
    }

    @Test
    @DisplayName("multi-model - 多模型迁移版本递增并按模型生成独立目录")
    void multipleModels_IncrementMigrationVersionAndUseSeparateDirectories() throws Exception {
        LowCodePackage pkg = parse("""
                {
                  "models": [
                    {
                      "code": "customer",
                      "name": "客户",
                      "physicalTable": "lc_customer",
                      "fields": [{"fieldCode": "name", "type": "string", "nullable": false}]
                    },
                    {
                      "code": "order_item",
                      "name": "订单明细",
                      "fields": [{"fieldCode": "qty", "label": "数量", "type": "number"}]
                    }
                  ],
                  "pages": []
                }
                """);
        Path outputRoot = tempDir.resolve("backend");

        LowCodeGenerationResult result = generator.generate(pkg, outputRoot, 5, null, true);

        assertThat(result.getBackendFiles())
                .hasSize(18)
                .contains(
                        "customer/src/main/resources/db/migration/mysql/V5__create_lc_customer.sql",
                        "customer/src/main/resources/db/migration/postgresql/V5__create_lc_customer.sql",
                        "order_item/src/main/resources/db/migration/mysql/V6__create_lc_order_item.sql",
                        "order_item/src/main/resources/db/migration/postgresql/V6__create_lc_order_item.sql",
                        "order_item/src/main/java/com/apex/scaffold/order_item/domain/model/OrderItemEntity.java",
                        "order_item/src/main/java/com/apex/scaffold/order_item/domain/repository/OrderItemRepository.java",
                        "order_item/src/main/java/com/apex/scaffold/order_item/interfaces/handler/OrderItemHandler.java",
                        "order_item/src/main/java/com/apex/scaffold/order_item/interfaces/router/OrderItemRouter.java");
        assertThat(Files.exists(outputRoot.resolve("customer"))).isTrue();
        assertThat(Files.exists(outputRoot.resolve("order_item"))).isTrue();

        String orderItemEntity = Files.readString(outputRoot.resolve(
                "order_item/src/main/java/com/apex/scaffold/order_item/domain/model/OrderItemEntity.java"));
        assertThat(orderItemEntity)
                .contains("package com.apex.scaffold.order_item.domain.model;")
                .contains("public class OrderItemEntity")
                .contains("private Long qty;")
                .doesNotContain("BigDecimal")
                .doesNotContain("LocalDate;");

        String orderItemMysql = Files.readString(
                outputRoot.resolve("order_item/src/main/resources/db/migration/mysql/V6__create_lc_order_item.sql"));
        assertThat(orderItemMysql)
                .contains("CREATE TABLE IF NOT EXISTS `lc_order_item`")
                .contains("`qty` BIGINT NULL COMMENT '数量'")
                .contains("KEY `idx_lc_order_item_tenant_id` (`tenant_id`)");
    }

    @Test
    @DisplayName("conflict - 已存在文件不覆盖并输出冲突清单")
    void write_SkipsExistingFilesAndReportsConflicts() throws Exception {
        Path outputRoot = tempDir.resolve("backend");
        LowCodeGenerationResult first = generator.generate(samplePackage, outputRoot, 2, null, true);
        assertThat(first.getWrittenFiles()).hasSize(9);

        String entityPath = "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java";
        String mapperPath =
                "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/mapper/CustomerMapper.java";
        Files.writeString(outputRoot.resolve(entityPath), "// 用户手工修改，不允许覆盖\n");
        Files.delete(outputRoot.resolve(mapperPath));

        LowCodeGenerationResult second = generator.generate(samplePackage, outputRoot, 2, null, true);

        assertThat(second.getConflicts()).hasSize(8).contains(entityPath).doesNotContain(mapperPath);
        assertThat(second.getWrittenFiles()).containsExactly(mapperPath);
        assertThat(Files.readString(outputRoot.resolve(entityPath))).isEqualTo("// 用户手工修改，不允许覆盖\n");
        assertThat(Files.readString(outputRoot.resolve(mapperPath))).contains("public interface CustomerMapper");
    }

    @Test
    @DisplayName("dry-run - 目标文件已存在时仍不写文件且列出冲突")
    void dryRun_ReportsConflictsWithoutWriting() throws Exception {
        Path outputRoot = tempDir.resolve("backend");
        generator.generate(samplePackage, outputRoot, 2, null, true);
        String entityPath = "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java";
        Files.writeString(outputRoot.resolve(entityPath), "// keep\n");

        LowCodeGenerationResult result = generator.generate(samplePackage, outputRoot, 2, null, false);

        assertThat(result.getWrittenFiles()).isEmpty();
        assertThat(result.getConflicts()).hasSize(9).contains(entityPath);
        assertThat(Files.readString(outputRoot.resolve(entityPath))).isEqualTo("// keep\n");
    }

    @Test
    @DisplayName("validation - 空包、非法模型与字段、非法页面均抛出参数异常")
    void validation_RejectsInvalidPackages() throws Exception {
        assertThatThrownBy(() -> generator.generate(null, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("低代码导出包不能为空");
        assertThatThrownBy(() -> generator.generate(new LowCodePackage(), tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("至少需要 models/forms/pages 之一");
        assertThatThrownBy(() -> generator.generate(samplePackage, null, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("输出目录不能为空");
        assertThatThrownBy(() -> generator.generate(samplePackage, tempDir, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("迁移版本号必须大于 0: 0");

        LowCodePackage invalidModelCode = parse("""
                {"models": [{"code": "../bad", "fields": [{"fieldCode": "name", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(invalidModelCode, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("模型 code 非法");

        LowCodePackage keywordModelCode = parse("""
                {"models": [{"code": "class", "fields": [{"fieldCode": "name", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(keywordModelCode, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("不能为 Java 保留字");

        LowCodePackage blankModelCode = parse("""
                {"models": [{"code": " ", "fields": [{"fieldCode": "name", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(blankModelCode, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型 code 不能为空");

        LowCodePackage nullModel = new LowCodePackage();
        nullModel.getModels().add(null);
        assertThatThrownBy(() -> generator.generate(nullModel, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型定义不能为空");

        LowCodePackage duplicateModel = parse("""
                {"models": [
                  {"code": "customer", "fields": [{"fieldCode": "name", "type": "string"}]},
                  {"code": "customer", "fields": [{"fieldCode": "name", "type": "string"}]}
                ]}
                """);
        assertThatThrownBy(() -> generator.generate(duplicateModel, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型 code 重复: customer");

        LowCodePackage duplicateTable = parse("""
                {"models": [
                  {"code": "customer", "physicalTable": "lc_same", "fields": [{"fieldCode": "name", "type": "string"}]},
                  {"code": "order", "physicalTable": "lc_same", "fields": [{"fieldCode": "name", "type": "string"}]}
                ]}
                """);
        assertThatThrownBy(() -> generator.generate(duplicateTable, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("物理表名重复: lc_same");

        LowCodePackage badTable = parse("""
                {"models": [{"code": "customer", "physicalTable": "lc-bad", "fields": [{"fieldCode": "name", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(badTable, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("物理表名非法");

        LowCodePackage emptyFields = parse("""
                {"models": [{"code": "customer", "fields": []}]}
                """);
        assertThatThrownBy(() -> generator.generate(emptyFields, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型 customer 的 fields 不能为空");

        LowCodePackage nullField = new LowCodePackage();
        LowCodeModel nullFieldModel = new LowCodeModel();
        nullFieldModel.setCode("customer");
        nullFieldModel.getFields().add(null);
        nullField.getModels().add(nullFieldModel);
        assertThatThrownBy(() -> generator.generate(nullField, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型 customer 存在空字段定义");

        LowCodePackage blankFieldCode = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": " ", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(blankFieldCode, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型 customer 的字段编码不能为空");

        LowCodePackage badFieldCode = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "bad-name", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(badFieldCode, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("字段编码非法");

        LowCodePackage reservedField = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "tenant_id", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(reservedField, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("字段编码与系统字段冲突");

        LowCodePackage duplicateField = parse("""
                {"models": [{"code": "customer", "fields": [
                  {"fieldCode": "name", "type": "string"},
                  {"fieldCode": "name", "type": "string"}
                ]}]}
                """);
        assertThatThrownBy(() -> generator.generate(duplicateField, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型 customer 字段编码重复: name");

        LowCodePackage blankType = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "name", "type": " "}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(blankType, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("字段 name 的 type 不能为空");

        LowCodePackage unsupportedType = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "name", "type": "money"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(unsupportedType, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("不支持的字段类型: money");

        LowCodePackage keywordField = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "class", "type": "string"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(keywordField, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("无法映射为合法 Java 名称");
    }

    @Test
    @DisplayName("validation - 页面与表单定义非法时抛出参数异常")
    void validation_RejectsInvalidPagesAndForms() throws Exception {
        LowCodePackage nullPage = new LowCodePackage();
        nullPage.getPages().add(null);
        assertThatThrownBy(() -> generator.generate(nullPage, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("页面定义不能为空");

        LowCodePackage blankPageCode = parse("""
                {"pages": [{"code": " ", "name": "页面"}]}
                """);
        assertThatThrownBy(() -> generator.generate(blankPageCode, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("页面 code 不能为空");

        LowCodePackage badPageCode = parse("""
                {"pages": [{"code": "../evil", "name": "页面"}]}
                """);
        assertThatThrownBy(() -> generator.generate(badPageCode, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("页面 code 非法");

        LowCodePackage duplicatePage = parse("""
                {"pages": [
                  {"code": "customer_page", "name": "页面1"},
                  {"code": "customer_page", "name": "页面2"}
                ]}
                """);
        assertThatThrownBy(() -> generator.generate(duplicatePage, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("页面 code 重复: customer_page");

        LowCodePackage nullForm = new LowCodePackage();
        nullForm.getForms().add(null);
        assertThatThrownBy(() -> generator.generate(nullForm, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("表单定义不能为空");

        LowCodePackage invalidSchema = parse("""
                {"pages": [{"code": "customer_page", "name": "页面", "schemaJson": "{not-json"}]}
                """);
        Path frontendRoot = tempDir.resolve("frontend");
        assertThatThrownBy(() -> generator.generate(invalidSchema, tempDir.resolve("backend"), 2, frontendRoot, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("schemaJson 不是合法 JSON");
    }

    @Test
    @DisplayName("pages-only - 仅含页面时允许生成前端占位页与默认 schema")
    void pagesOnly_GeneratesFrontendWithDefaults() throws Exception {
        LowCodePackage pkg = parse("""
                {"models": [], "pages": [{"code": "customer_page", "name": "客户<列表>&", "schemaJson": ""}]}
                """);
        Path outputRoot = tempDir.resolve("backend");
        Path frontendRoot = tempDir.resolve("frontend");

        LowCodeGenerationResult result = generator.generate(pkg, outputRoot, 2, frontendRoot, true);

        assertThat(result.getBackendFiles()).isEmpty();
        assertThat(result.getFrontendFiles())
                .containsExactly(
                        "src/views/lowcode/generated/customer_page/index.vue",
                        "src/views/lowcode/generated/customer_page/schema.json");
        assertThat(result.getWrittenFiles()).hasSize(2);
        assertThat(Files.exists(outputRoot)).isFalse();
        String index = Files.readString(frontendRoot.resolve("src/views/lowcode/generated/customer_page/index.vue"));
        assertThat(index).contains("客户&lt;列表&gt;&amp;").contains("/lowcode/customer_page");
        assertThat(Files.readString(frontendRoot.resolve("src/views/lowcode/generated/customer_page/schema.json")))
                .isEqualTo("{}\n");
    }

    @Test
    @DisplayName("defaults - 字段默认值、标签回退与转义处理正确")
    void defaults_HandleDefaultValuesLabelsAndEscapes() throws Exception {
        LowCodePackage pkg = parse("""
                {
                  "models": [{
                    "code": "demo",
                    "name": "演示'*/模型",
                    "physicalTable": "lc_demo",
                    "fields": [
                      {"fieldCode": "title", "type": "string", "defaultValue": "O'Reilly", "nullable": false, "indexed": true},
                      {"fieldCode": "amount", "label": "金额", "type": "decimal", "precision": 4, "defaultValue": "12.50"},
                      {"fieldCode": "count", "label": "数量", "type": "number", "defaultValue": "abc"},
                      {"fieldCode": "enabled", "label": "启用", "type": "boolean", "defaultValue": "false"},
                      {"fieldCode": "disabled", "label": "禁用", "type": "boolean", "defaultValue": "unknown"},
                      {"fieldCode": "note", "label": "备注", "type": "text", "defaultValue": "ignored"},
                      {"fieldCode": "payload", "label": "载荷", "type": "json", "defaultValue": "{}"},
                      {"fieldCode": "kind", "label": "类型", "type": "enum", "defaultValue": "X"}
                    ]
                  }]
                }
                """);
        Path outputRoot = tempDir.resolve("backend");

        LowCodeGenerationResult result = generator.generate(pkg, outputRoot, 3, null, true);

        assertThat(result.getWrittenFiles()).hasSize(9);
        String mysql = Files.readString(
                outputRoot.resolve("demo/src/main/resources/db/migration/mysql/V3__create_lc_demo.sql"));
        assertThat(mysql)
                .contains("CREATE TABLE IF NOT EXISTS `lc_demo`")
                .contains("`title` VARCHAR(255) NOT NULL DEFAULT 'O''Reilly' COMMENT 'title'")
                .contains("`amount` DECIMAL(18,4) NULL DEFAULT 12.50 COMMENT '金额'")
                .contains("`count` BIGINT NULL COMMENT '数量'")
                .contains("`enabled` TINYINT(1) NULL DEFAULT 0 COMMENT '启用'")
                .contains("`disabled` TINYINT(1) NULL COMMENT '禁用'")
                .contains("`note` TEXT NULL COMMENT '备注'")
                .contains("`payload` JSON NULL COMMENT '载荷'")
                .contains("`kind` VARCHAR(64) NULL DEFAULT 'X' COMMENT '类型'")
                .contains("COMMENT='演示''* /模型'");
        String entity = Files.readString(
                outputRoot.resolve("demo/src/main/java/com/apex/scaffold/demo/domain/model/DemoEntity.java"));
        assertThat(entity).contains("private String title;").contains("private BigDecimal amount;");
        String dto = Files.readString(
                outputRoot.resolve("demo/src/main/java/com/apex/scaffold/demo/application/dto/DemoDTO.java"));
        assertThat(dto).contains("@Schema(description = \"演示'* /模型响应\")");
    }

    @Test
    @DisplayName("relations - many-to-one 同包目标模型生成联表展示字段与 Mapper 联表查询")
    void relations_GenerateJoinFieldAndMapperSelect() throws Exception {
        LowCodePackage pkg = parse("""
                {
                  "models": [
                    {
                      "code": "customer",
                      "name": "客户",
                      "physicalTable": "lc_customer",
                      "fields": [
                        {"fieldCode": "name", "label": "名称", "type": "string", "length": 64},
                        {"fieldCode": "owner_id", "label": "负责人", "type": "number"}
                      ],
                      "relations": [
                        {"fieldCode": "owner_id", "targetModelCode": "owner", "relationType": "many-to-one"}
                      ]
                    },
                    {
                      "code": "owner",
                      "name": "负责人",
                      "physicalTable": "lc_owner",
                      "fields": [
                        {"fieldCode": "name", "label": "姓名", "type": "string", "length": 64}
                      ]
                    }
                  ]
                }
                """);
        Path outputRoot = tempDir.resolve("backend");

        LowCodeGenerationResult result = generator.generate(pkg, outputRoot, 2, null, true);

        assertThat(result.getWrittenFiles()).hasSize(18);
        String entity = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java"));
        assertThat(entity).contains("private String ownerIdRef;");
        String po = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/po/CustomerPO.java"));
        assertThat(po).contains("@TableField(exist = false)").contains("private String ownerIdRef;");
        String mapper = Files.readString(
                outputRoot.resolve(
                        "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/mapper/CustomerMapper.java"));
        assertThat(mapper)
                .contains("selectWithRelationsById(@Param(\"id\") Long id)")
                .contains(
                        "SELECT t.*, r.name AS owner_id_ref FROM lc_customer t LEFT JOIN lc_owner r ON t.owner_id = r.id WHERE t.id = #{id}");
        String dto = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/application/dto/CustomerDTO.java"));
        assertThat(dto).contains("private String ownerIdRef;");
    }

    @Test
    @DisplayName("forms - 前端输出表单占位组件与 schema.json")
    void forms_GenerateFrontendPlaceholderAndSchema() throws Exception {
        LowCodePackage pkg = parse("""
                {"forms": [{"code": "customer_form", "name": "客户<表单>", "schemaJson": "{\\"key\\":\\"customer\\"}"}]}
                """);
        Path outputRoot = tempDir.resolve("backend");
        Path frontendRoot = tempDir.resolve("frontend");

        LowCodeGenerationResult result = generator.generate(pkg, outputRoot, 2, frontendRoot, true);

        assertThat(result.getBackendFiles()).isEmpty();
        assertThat(result.getFrontendFiles())
                .containsExactly(
                        "src/views/lowcode/generated/customer_form/Form.vue",
                        "src/views/lowcode/generated/customer_form/schema.json");
        String formVue = Files.readString(frontendRoot.resolve("src/views/lowcode/generated/customer_form/Form.vue"));
        assertThat(formVue).contains("客户&lt;表单&gt;").contains("lowcode-generated-form");
        String schema = Files.readString(frontendRoot.resolve("src/views/lowcode/generated/customer_form/schema.json"));
        assertThat(schema).contains("\"key\" : \"customer\"");
    }

    @Test
    @DisplayName("relations - one-to-many 生成子表集合字段与子表查询，跨包目标使用显式目标表")
    void relations_GenerateCollectionAndExternalJoin() throws Exception {
        LowCodePackage pkg = parse("""
                {
                  "models": [
                    {
                      "code": "customer",
                      "name": "客户",
                      "physicalTable": "lc_customer",
                      "fields": [
                        {"fieldCode": "name", "label": "名称", "type": "string", "length": 64},
                        {"fieldCode": "owner_id", "label": "负责人", "type": "number"}
                      ],
                      "relations": [
                        {"fieldCode": "owner_id", "targetModelCode": "sys_owner", "relationType": "many-to-one",
                         "targetTable": "sys_owner", "targetDisplayField": "nick_name"},
                        {"fieldCode": "customer_id", "targetModelCode": "order", "relationType": "one-to-many"}
                      ]
                    },
                    {
                      "code": "order",
                      "name": "订单",
                      "physicalTable": "lc_order",
                      "fields": [
                        {"fieldCode": "customer_id", "label": "客户ID", "type": "number"},
                        {"fieldCode": "title", "label": "标题", "type": "string", "length": 64}
                      ]
                    }
                  ]
                }
                """);
        Path outputRoot = tempDir.resolve("backend");

        LowCodeGenerationResult result = generator.generate(pkg, outputRoot, 2, null, true);

        assertThat(result.getWrittenFiles()).hasSize(18);
        String customerPo = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/po/CustomerPO.java"));
        assertThat(customerPo)
                .contains("private String ownerIdRef;")
                .contains("import java.util.List;")
                .contains("import com.apex.scaffold.order.infrastructure.persistence.po.OrderPO;")
                .contains("private List<OrderPO> customerIdList;");
        String customerEntity = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java"));
        assertThat(customerEntity).contains("private List<OrderEntity> customerIdList;");
        String customerDto = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/application/dto/CustomerDTO.java"));
        assertThat(customerDto).contains("private List<OrderDTO> customerIdList;");
        String customerMapper = Files.readString(
                outputRoot.resolve(
                        "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/mapper/CustomerMapper.java"));
        assertThat(customerMapper)
                .contains("LEFT JOIN sys_owner r ON t.owner_id = r.id")
                .contains("r.nick_name AS owner_id_ref")
                .contains("selectWithRelationsById(@Param(\"id\") Long id)")
                .contains("SELECT r.* FROM lc_order r WHERE r.customer_id = #{id}")
                .contains("List<OrderPO> selectCustomerIdList(@Param(\"id\") Long id)");
        String orderMapper = Files.readString(outputRoot.resolve(
                "order/src/main/java/com/apex/scaffold/order/infrastructure/persistence/mapper/OrderMapper.java"));
        assertThat(orderMapper).contains("public interface OrderMapper extends BaseMapper<OrderPO> {}");
    }

    @Test
    @DisplayName("relations - 跨包 one-to-many 使用 Map 承载子表记录")
    void relations_GenerateExternalCollectionWithMap() throws Exception {
        LowCodePackage pkg = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "name", "type": "string"}],
                  "relations": [{"fieldCode": "customer_id", "targetModelCode": "external_order", "relationType": "one-to-many",
                                 "targetTable": "ext_order"}]}]}
                """);
        Path outputRoot = tempDir.resolve("backend");
        LowCodeGenerationResult result = generator.generate(pkg, outputRoot, 2, null, true);
        assertThat(result.getWrittenFiles()).hasSize(9);
        String po = Files.readString(outputRoot.resolve(
                "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/po/CustomerPO.java"));
        assertThat(po)
                .contains("import java.util.List;")
                .contains("import java.util.Map;")
                .contains("private List<Map<String, Object>> customerIdList;");
        String mapper = Files.readString(
                outputRoot.resolve(
                        "customer/src/main/java/com/apex/scaffold/customer/infrastructure/persistence/mapper/CustomerMapper.java"));
        assertThat(mapper)
                .contains("SELECT r.* FROM ext_order r WHERE r.customer_id = #{id}")
                .contains("List<Map<String, Object>> selectCustomerIdList(@Param(\"id\") Long id)");
    }

    @Test
    @DisplayName("relations - 非法关系类型或字段编码被拒绝")
    void relations_RejectInvalidDefinition() throws Exception {
        LowCodePackage badType = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "name", "type": "string"}],
                  "relations": [{"fieldCode": "name", "targetModelCode": "owner", "relationType": "many-to-many"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(badType, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("关系类型非法");
        LowCodePackage badField = parse("""
                {"models": [{"code": "customer", "fields": [{"fieldCode": "name", "type": "string"}],
                  "relations": [{"fieldCode": "bad field", "targetModelCode": "owner", "relationType": "many-to-one"}]}]}
                """);
        assertThatThrownBy(() -> generator.generate(badField, tempDir, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("关系字段编码非法");
    }

    private static LowCodePackage parse(String json) throws Exception {
        return new ObjectMapper().readValue(json, LowCodePackage.class);
    }
}
