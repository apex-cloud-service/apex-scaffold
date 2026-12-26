package com.apex.scaffold.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 命令行入口低代码模式与参数解析单元测试。
 *
 * <p>验证 {@code --from-lowcode} 参数解析、互斥校验、dry-run/写入流程、
 * {@code -i} 自动识别低代码导出包以及既有表结构模式不回归。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
class GeneratorCliLowCodeTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("parseArgs - 解析 --from-lowcode 与通用参数")
    void parseArgs_ParsesLowCodeOptions() {
        GeneratorCli.Args args = GeneratorCli.parseArgs(
                new String[] {"--from-lowcode", "pkg.json", "-o", "out", "-v", "5", "-f", "fe", "--write"});

        assertThat(args.lowCodeFile).isEqualTo("pkg.json");
        assertThat(args.inputFile).isNull();
        assertThat(args.outputDir).isEqualTo("out");
        assertThat(args.migrationVersion).isEqualTo(5);
        assertThat(args.frontendDir).isEqualTo("fe");
        assertThat(args.write).isTrue();

        GeneratorCli.Args defaults = GeneratorCli.parseArgs(new String[] {"-i", "definition.json"});
        assertThat(defaults.inputFile).isEqualTo("definition.json");
        assertThat(defaults.lowCodeFile).isNull();
        assertThat(defaults.outputDir).isEqualTo("./generated");
        assertThat(defaults.migrationVersion).isEqualTo(2);
        assertThat(defaults.write).isFalse();

        GeneratorCli.Args dryRun =
                GeneratorCli.parseArgs(new String[] {"--from-lowcode", "pkg.json", "--write", "--dry-run"});
        assertThat(dryRun.write).isFalse();
    }

    @Test
    @DisplayName("parseArgs - 未知参数、缺值、互斥与非法版本号抛出参数异常")
    void parseArgs_RejectsInvalidArguments() {
        assertThatThrownBy(() -> GeneratorCli.parseArgs(new String[] {"--unknown"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("未知参数: --unknown");
        assertThatThrownBy(() -> GeneratorCli.parseArgs(new String[] {"--from-lowcode"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("缺少参数值: --from-lowcode");
        assertThatThrownBy(() -> GeneratorCli.parseArgs(new String[] {"-i"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("缺少参数值: -i");
        assertThatThrownBy(() -> GeneratorCli.parseArgs(new String[] {"-i", "a.json", "--from-lowcode", "b.json"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("参数 -i 与 --from-lowcode 不能同时指定");
        assertThatThrownBy(() -> GeneratorCli.parseArgs(new String[] {"-v", "abc"}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("run - --from-lowcode 缺省 dry-run 不写文件")
    void run_LowCodeDryRunDoesNotWrite() throws Exception {
        Path pkgFile = tempDir.resolve("package.json");
        Files.writeString(pkgFile, lowCodeJson());
        Path outputRoot = tempDir.resolve("backend");

        GeneratorCli.run(GeneratorCli.parseArgs(
                new String[] {"--from-lowcode", pkgFile.toString(), "-o", outputRoot.toString()}));

        assertThat(Files.exists(outputRoot)).isFalse();
    }

    @Test
    @DisplayName("run - --from-lowcode --write 写入后端与前端文件，重复执行不覆盖")
    void run_LowCodeWriteGeneratesFilesAndSkipsConflicts() throws Exception {
        Path pkgFile = tempDir.resolve("package.json");
        Files.writeString(pkgFile, lowCodeJson());
        Path outputRoot = tempDir.resolve("backend");
        Path frontendRoot = tempDir.resolve("frontend");
        GeneratorCli.Args args = GeneratorCli.parseArgs(new String[] {
            "--from-lowcode",
            pkgFile.toString(),
            "-o",
            outputRoot.toString(),
            "-f",
            frontendRoot.toString(),
            "-v",
            "4",
            "--write"
        });

        GeneratorCli.run(args);

        assertThat(Files.exists(outputRoot.resolve(
                        "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java")))
                .isTrue();
        assertThat(Files.exists(outputRoot.resolve(
                        "customer/src/main/resources/db/migration/mysql/V4__create_lc_customer.sql")))
                .isTrue();
        assertThat(Files.exists(frontendRoot.resolve("src/views/lowcode/generated/customer_page/index.vue")))
                .isTrue();
        String entityPath = "customer/src/main/java/com/apex/scaffold/customer/domain/model/CustomerEntity.java";
        Files.writeString(outputRoot.resolve(entityPath), "// keep\n");

        GeneratorCli.run(args);

        assertThat(Files.readString(outputRoot.resolve(entityPath))).isEqualTo("// keep\n");
    }

    @Test
    @DisplayName("run - -i 文件顶层含 models 数组时自动识别为低代码导出包")
    void run_InputFileWithModelsAutoDetectsLowCode() throws Exception {
        Path pkgFile = tempDir.resolve("auto-package.json");
        Files.writeString(pkgFile, lowCodeJson());
        Path outputRoot = tempDir.resolve("backend");

        GeneratorCli.run(GeneratorCli.parseArgs(
                new String[] {"-i", pkgFile.toString(), "-o", outputRoot.toString(), "--write"}));

        assertThat(Files.exists(outputRoot.resolve(
                        "customer/src/main/java/com/apex/scaffold/customer/interfaces/router/CustomerRouter.java")))
                .isTrue();
        assertThat(Files.exists(outputRoot.resolve("com/apex/scaffold/domain/model/entity/ProductEntity.java")))
                .isFalse();
    }

    @Test
    @DisplayName("run - 既有 -i 表结构模式行为保持不变（含前端）")
    void run_TableDefinitionModeStillWorks() throws Exception {
        Path definitionFile = tempDir.resolve("product.json");
        Files.writeString(definitionFile, """
                {
                  "module": "demo",
                  "entityName": "Product",
                  "tableName": "biz_product",
                  "tableComment": "商品",
                  "fields": [
                    {"name": "productName", "type": "String", "comment": "商品名称", "required": true},
                    {"name": "price", "type": "BigDecimal", "comment": "销售价格"}
                  ]
                }
                """);
        Path outputRoot = tempDir.resolve("backend");
        Path frontendRoot = tempDir.resolve("frontend");

        GeneratorCli.run(GeneratorCli.parseArgs(new String[] {
            "-i",
            definitionFile.toString(),
            "-o",
            outputRoot.toString(),
            "-f",
            frontendRoot.toString(),
            "-v",
            "3",
            "--write"
        }));

        assertThat(Files.exists(outputRoot.resolve("com/apex/scaffold/domain/model/entity/ProductEntity.java")))
                .isTrue();
        assertThat(Files.exists(outputRoot.resolve("db/migration/mysql/V3__create_biz_product.sql")))
                .isTrue();
        assertThat(Files.exists(outputRoot.resolve("db/migration/postgresql/V3__create_biz_product.sql")))
                .isTrue();
        assertThat(Files.exists(frontendRoot.resolve("src/views/demo/product/index.vue")))
                .isTrue();
    }

    @Test
    @DisplayName("run - 表结构模式与低代码模式的非法输入均抛出明确异常")
    void run_RejectsInvalidInputs() throws Exception {
        Path missingEntity = tempDir.resolve("missing-entity.json");
        Files.writeString(missingEntity, """
                {"fields": [{"name": "name", "type": "String"}]}
                """);
        Path outputRoot = tempDir.resolve("backend");
        assertThatThrownBy(() -> GeneratorCli.run(GeneratorCli.parseArgs(
                        new String[] {"-i", missingEntity.toString(), "-o", outputRoot.toString()})))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("entityName 不能为空");

        Path emptyFields = tempDir.resolve("empty-fields.json");
        Files.writeString(emptyFields, """
                {"entityName": "Product", "tableName": "biz_product", "fields": []}
                """);
        assertThatThrownBy(() -> GeneratorCli.run(GeneratorCli.parseArgs(
                        new String[] {"-i", emptyFields.toString(), "-o", outputRoot.toString()})))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("fields 不能为空，至少需要一个业务字段");

        Path blankFieldName = tempDir.resolve("blank-field-name.json");
        Files.writeString(blankFieldName, """
                {"entityName": "Product", "tableName": "biz_product", "fields": [{"name": " ", "type": "String"}]}
                """);
        assertThatThrownBy(() -> GeneratorCli.run(GeneratorCli.parseArgs(
                        new String[] {"-i", blankFieldName.toString(), "-o", outputRoot.toString()})))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("字段名不能为空");

        Path blankFieldType = tempDir.resolve("blank-field-type.json");
        Files.writeString(blankFieldType, """
                {"entityName": "Product", "tableName": "biz_product", "fields": [{"name": "name", "type": " "}]}
                """);
        assertThatThrownBy(() -> GeneratorCli.run(GeneratorCli.parseArgs(
                        new String[] {"-i", blankFieldType.toString(), "-o", outputRoot.toString()})))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("字段 name 的 type 不能为空");

        Path emptyPackage = tempDir.resolve("empty-package.json");
        Files.writeString(emptyPackage, """
                {"models": [], "forms": [], "pages": []}
                """);
        assertThatThrownBy(() -> GeneratorCli.run(GeneratorCli.parseArgs(
                        new String[] {"--from-lowcode", emptyPackage.toString(), "-o", outputRoot.toString()})))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("至少需要 models/forms/pages 之一");

        Path missingFile = tempDir.resolve("missing.json");
        assertThatThrownBy(() -> GeneratorCli.run(GeneratorCli.parseArgs(
                        new String[] {"--from-lowcode", missingFile.toString(), "-o", outputRoot.toString()})))
                .isInstanceOf(java.io.IOException.class);
    }

    private static String lowCodeJson() {
        return """
                {
                  "exportVersion": "1",
                  "models": [{
                    "code": "customer",
                    "name": "客户",
                    "physicalTable": "lc_customer",
                    "fields": [
                      {"fieldCode": "name", "label": "名称", "type": "string", "length": 64, "nullable": false}
                    ]
                  }],
                  "forms": [{"code": "customer_form", "name": "客户表单", "schemaJson": "{}"}],
                  "pages": [{
                    "code": "customer_page",
                    "name": "客户列表",
                    "routePath": "/lowcode/customer",
                    "schemaJson": "{\\"key\\":\\"customer\\"}"
                  }]
                }
                """;
    }
}
