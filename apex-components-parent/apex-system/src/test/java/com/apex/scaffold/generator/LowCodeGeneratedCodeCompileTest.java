package com.apex.scaffold.generator;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 低代码生成物编译校验测试。
 *
 * <p>通过真实 {@code javac} 编译 {@code apex-generator --from-lowcode} 生成的
 * 实体、DTO、仓储、PO、Mapper、Handler、Router 骨架，确保模板产物在当前仓库依赖下可编译。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
class LowCodeGeneratedCodeCompileTest {

    /**
     * 临时输出根目录。
     */
    @TempDir
    Path tempDir;

    /**
     * 校验生成物可被 javac 编译（含 many-to-one 联表字段与 Mapper 联表查询）。
     *
     * @throws Exception 生成或编译失败时抛出
     */
    @Test
    @DisplayName("from-lowcode 生成物可被 javac 编译通过")
    void generatedArtifacts_CompileWithJavac() throws Exception {
        LowCodePackage pkg = new ObjectMapper().readValue("""
                        {
                          "models": [
                            {
                              "code": "customer",
                              "name": "客户",
                              "physicalTable": "lc_customer",
                              "fields": [
                                {"fieldCode": "name", "label": "名称", "type": "string", "length": 64, "nullable": false, "indexed": true},
                                {"fieldCode": "owner_id", "label": "负责人", "type": "number"},
                                {"fieldCode": "amount", "label": "金额", "type": "decimal", "precision": 2},
                                {"fieldCode": "birth_date", "label": "生日", "type": "date"}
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
                          ],
                          "forms": [{"code": "customer_form", "name": "客户表单", "schemaJson": "{}"}],
                          "pages": [{"code": "customer_page", "name": "客户列表", "schemaJson": "{}"}]
                        }
                        """, LowCodePackage.class);
        Path outputRoot = tempDir.resolve("backend");
        Path frontendRoot = tempDir.resolve("frontend");
        LowCodeGenerationResult result = new LowCodePackageGenerator().generate(pkg, outputRoot, 2, frontendRoot, true);
        assertThat(result.getConflicts()).isEmpty();
        assertThat(Files.exists(frontendRoot.resolve("src/views/lowcode/generated/customer_form/Form.vue")))
                .isTrue();

        List<String> sources = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(outputRoot)) {
            stream.filter(path -> path.toString().endsWith(".java"))
                    .map(Path::toString)
                    .forEach(sources::add);
        }
        assertThat(sources).hasSize(14);

        Path classes = tempDir.resolve("classes");
        Files.createDirectories(classes);
        String output = compile(sources, classes);
        assertThat(output).as("javac 输出").doesNotContain("error:");
        assertThat(classes.resolve("com/apex/scaffold/customer/interfaces/handler/CustomerHandler.class"))
                .exists();
        assertThat(classes.resolve("com/apex/scaffold/customer/infrastructure/persistence/mapper/CustomerMapper.class"))
                .exists();
        assertThat(classes.resolve("com/apex/scaffold/order/infrastructure/persistence/mapper/OrderMapper.class"))
                .exists();
    }

    private String compile(List<String> sources, Path classes) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(compiler).as("需要 JDK 编译器").isNotNull();
        List<String> args = new ArrayList<>();
        args.add("-proc:full");
        args.add("-cp");
        args.add(System.getProperty("java.class.path"));
        args.add("-d");
        args.add(classes.toString());
        args.addAll(sources);
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int exit = compiler.run(null, out, err, args.toArray(String[]::new));
        String output = out.toString(StandardCharsets.UTF_8) + err.toString(StandardCharsets.UTF_8);
        assertThat(exit).as("javac 退出码，输出: " + output).isZero();
        return output;
    }
}
