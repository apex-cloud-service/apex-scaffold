package com.apex.scaffold.domain.model.lowcode;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 低代码 Schema 安全模糊测试基线（批次 E）。
 *
 * <p>覆盖超大输入、深层嵌套、路径穿越、控制字符与畸形 JSON，要求稳定抛出
 * {@link SchemaValidationException} 而非栈溢出或未受控异常。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@DisplayName("SchemaJsonValidator 安全基线")
class SchemaJsonValidatorFuzzTest {

    private SchemaJsonValidator validator;

    @BeforeEach
    void setUp() {
        LowCodeDataSourceProperties properties = new LowCodeDataSourceProperties();
        properties.setAllowedPrefixes(List.of("/admin-api/v1/customers"));
        validator = new SchemaJsonValidator(new ObjectMapper(), properties);
    }

    @Test
    @DisplayName("畸形 JSON 与超深 JSON 嵌套稳定拒绝")
    void rejectsMalformedAndDeeplyNestedJson() {
        assertThatThrownBy(() -> validator.validateFormSchema("{not-json"))
                .isInstanceOf(SchemaValidationException.class);
        StringBuilder deep = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            deep.append('[');
        }
        deep.append("{}");
        for (int i = 0; i < 200; i++) {
            deep.append(']');
        }
        assertThatThrownBy(() -> validator.validateFormSchema(deep.toString()))
                .isInstanceOf(SchemaValidationException.class);
    }

    @Test
    @DisplayName("超大字符串与超长数组稳定拒绝")
    void rejectsOversizedInput() {
        String big = "a".repeat(200_000);
        String schema = "{\"key\":\"k\",\"title\":\"" + big + "\",\"form\":[]}";
        assertThatThrownBy(() -> validator.validateFormSchema(schema)).isInstanceOf(SchemaValidationException.class);
        StringBuilder array = new StringBuilder("{\"key\":\"k\",\"title\":\"t\",\"form\":[");
        for (int i = 0; i < 300; i++) {
            if (i > 0) {
                array.append(',');
            }
            array.append("{\"prop\":\"p").append(i).append("\",\"label\":\"l\",\"control\":\"input\"}");
        }
        array.append("]}");
        assertThatThrownBy(() -> validator.validateFormSchema(array.toString()))
                .isInstanceOf(SchemaValidationException.class);
    }

    @Test
    @DisplayName("路径穿越、协议地址与禁止前缀数据源稳定拒绝")
    void rejectsUnsafeDataSourceUrls() {
        for (String url : List.of(
                "/admin-api/v1/customers/../../etc/passwd",
                "http://evil.example/admin-api/v1/customers",
                "//evil.example/admin-api/v1/customers",
                "/internal/secret",
                "/admin-api/v1/lowcode/forms",
                "/admin-api/v1/customers\\..\\secret")) {
            String config = "{\"baseUrl\":\"" + url + "\",\"operations\":{}}";
            assertThatThrownBy(() -> validator.validateDataSourceConfig(config))
                    .isInstanceOf(SchemaValidationException.class);
        }
    }

    @Test
    @DisplayName("控制字符与零宽字符字段引用稳定拒绝")
    void rejectsControlCharacters() {
        String schema =
                "{\"key\":\"k\",\"title\":\"t\",\"form\":[{\"prop\":\"a\",\"label\":\"A\",\"control\":\"input\","
                        + "\"visibleWhen\":{\"op\":\"eq\",\"left\":{\"field\":\"a\\u0000b\"},\"right\":{\"value\":1}}}]}";
        assertThatThrownBy(() -> validator.validateFormSchema(schema)).isInstanceOf(SchemaValidationException.class);
        String keySchema =
                "{\"key\":\"k\",\"title\":\"t\",\"form\":[{\"prop\":\"a\",\"label\":\"A\",\"control\":\"input\","
                        + "\"labelKey\":\"lowcode.\\u200bkey\"}]}";
        assertThatThrownBy(() -> validator.validateFormSchema(keySchema)).isInstanceOf(SchemaValidationException.class);
    }

    @Test
    @DisplayName("合法基线 Schema 在高频随机变体下不抛出非受控异常")
    void randomizedVariantsFailSafely() {
        assertThatCode(() -> {
                    for (int i = 0; i < 200; i++) {
                        String schema = "{\"key\":\"k\",\"title\":\"t\",\"form\":[{\"prop\":\"f" + i
                                + "\",\"label\":\"L\",\"control\":\"input\",\"span\":" + (i % 30)
                                + ",\"visibleWhen\":{\"op\":\"" + (i % 2 == 0 ? "eq" : "bad")
                                + "\",\"left\":{\"field\":\"f\"},\"right\":{\"value\":"
                                + i + "}}}]}";
                        try {
                            validator.validateFormSchema(schema);
                        } catch (SchemaValidationException expected) {
                            // 预期内的校验拒绝
                        }
                    }
                })
                .doesNotThrowAnyException();
    }
}
