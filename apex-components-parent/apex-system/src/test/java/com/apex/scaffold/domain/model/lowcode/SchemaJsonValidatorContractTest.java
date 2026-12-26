package com.apex.scaffold.domain.model.lowcode;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 低代码 Schema 双端契约夹具测试（后端侧）。
 *
 * <p>读取与前端共享的 {@code lowcode-schema-cases.json}，验证后端校验器的
 * 合法/非法判定与错误路径和夹具一致。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@DisplayName("SchemaJsonValidator 契约夹具")
class SchemaJsonValidatorContractTest {

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 校验器（配置夹具允许前缀）。 */
    private SchemaJsonValidator validator;

    @BeforeEach
    void setUp() {
        LowCodeDataSourceProperties properties = new LowCodeDataSourceProperties();
        properties.setAllowedPrefixes(List.of("/admin-api/v1/customers/"));
        validator = new SchemaJsonValidator(objectMapper, properties);
    }

    @Test
    @DisplayName("表单夹具：合法用例通过、非法用例按路径拒绝")
    void formCases() throws Exception {
        JsonNode root = loadFixture();
        for (JsonNode testCase : root.get("formCases")) {
            String schema = objectMapper.writeValueAsString(testCase.get("schema"));
            boolean valid = testCase.get("valid").asBoolean();
            if (valid) {
                assertThatCode(() -> validator.validateFormSchema(schema))
                        .as("case=%s", testCase.get("name").asText())
                        .doesNotThrowAnyException();
            } else {
                String path = testCase.get("path").asText();
                assertThatThrownBy(() -> validator.validateFormSchema(schema))
                        .as("case=%s", testCase.get("name").asText())
                        .isInstanceOf(SchemaValidationException.class)
                        .hasMessageContaining(path);
            }
        }
    }

    @Test
    @DisplayName("页面夹具：合法用例通过、非法用例按路径拒绝")
    void pageCases() throws Exception {
        JsonNode root = loadFixture();
        for (JsonNode testCase : root.get("pageCases")) {
            String schema = objectMapper.writeValueAsString(testCase.get("schema"));
            boolean valid = testCase.get("valid").asBoolean();
            if (valid) {
                assertThatCode(() -> validator.validatePageSchema(schema))
                        .as("case=%s", testCase.get("name").asText())
                        .doesNotThrowAnyException();
            } else {
                String path = testCase.get("path").asText();
                assertThatThrownBy(() -> validator.validatePageSchema(schema))
                        .as("case=%s", testCase.get("name").asText())
                        .isInstanceOf(SchemaValidationException.class)
                        .hasMessageContaining(path);
            }
        }
    }

    @Test
    @DisplayName("数据源白名单未配置时 fail-closed 拒绝")
    void dataSourceFailClosed() {
        SchemaJsonValidator failClosed = new SchemaJsonValidator(objectMapper, new LowCodeDataSourceProperties());
        String schema = "{\"form\":[],\"columns\":[],\"dataSource\":{"
                + "\"baseUrl\":\"/admin-api/v1/customers/\","
                + "\"operations\":{\"list\":{\"url\":\"/admin-api/v1/customers/\",\"method\":\"GET\"}}}}";
        assertThatThrownBy(() -> failClosed.validatePageSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("未配置允许前缀");
    }

    @Test
    @DisplayName("schema JSON 超过 256KB 上限被拒绝")
    void schemaTooLarge() {
        String big = "a".repeat(262144);
        String schema = "{\"form\":[],\"title\":\"" + big + "\"}";
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("超过大小上限");
    }

    @Test
    @DisplayName("数组长度超过 200 被拒绝")
    void arrayTooLarge() {
        StringBuilder builder = new StringBuilder("{\"form\":[");
        for (int i = 0; i < 201; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append("{\"prop\":\"p").append(i).append("\",\"label\":\"L\",\"control\":\"input\"}");
        }
        builder.append("]}");
        assertThatThrownBy(() -> validator.validateFormSchema(builder.toString()))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("form")
                .hasMessageContaining("数组长度不能超过");
    }

    @Test
    @DisplayName("extractFormCode 提取页面顶层 formCode")
    void extractFormCode() {
        String schema = "{\"formCode\":\"customer_form\",\"form\":[],\"columns\":[]}";
        org.assertj.core.api.Assertions.assertThat(validator.extractFormCode(schema))
                .isEqualTo("customer_form");
        org.assertj.core.api.Assertions.assertThat(validator.extractFormCode("{\"form\":[]}"))
                .isNull();
    }

    /**
     * 读取共享契约夹具。
     *
     * @return 夹具根节点
     * @throws Exception 读取失败
     */
    private JsonNode loadFixture() throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("lowcode-schema-cases.json")) {
            if (in == null) {
                throw new IllegalStateException("缺少契约夹具 lowcode-schema-cases.json");
            }
            return objectMapper.readTree(in);
        }
    }
}
