package com.apex.scaffold.domain.model.lowcode;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 低代码 Schema 校验性能基线测试（批次 E）。
 *
 * <p>记录 20 字段含表达式表单的校验耗时；阈值设置宽松（平均 < 20ms），
 * 用于防止出现数量级回退，不替代生产压测。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Slf4j
@DisplayName("低代码 Schema 校验性能基线")
class LowCodeSchemaPerformanceTest {

    private SchemaJsonValidator validator;
    private String schema;

    @BeforeEach
    void setUp() {
        LowCodeDataSourceProperties properties = new LowCodeDataSourceProperties();
        properties.setAllowedPrefixes(List.of("/admin-api/v1/customers"));
        validator = new SchemaJsonValidator(new ObjectMapper(), properties);
        StringBuilder fields = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            if (i > 0) {
                fields.append(',');
            }
            fields.append("{\"prop\":\"f")
                    .append(i)
                    .append("\",\"label\":\"字段")
                    .append(i)
                    .append("\",\"control\":\"input\",\"span\":12,")
                    .append("\"visibleWhen\":{\"op\":\"eq\",\"left\":{\"field\":\"f0\"},\"right\":{\"value\":\"x\"}},")
                    .append("\"compute\":{\"fn\":\"concat\",\"args\":[{\"field\":\"f0\"},{\"value\":\"-\"}]}}");
        }
        schema = "{\"key\":\"perf\",\"title\":\"性能\",\"layout\":{\"columns\":2},\"form\":[" + fields + "]}";
    }

    @Test
    @DisplayName("20 字段含表达式表单平均校验耗时低于 20ms")
    void validatesSchemaWithinBudget() {
        for (int i = 0; i < 50; i++) {
            validator.validateFormSchema(schema);
        }
        int iterations = 300;
        long start = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            validator.validateFormSchema(schema);
        }
        long elapsedNanos = System.nanoTime() - start;
        double avgMillis = elapsedNanos / 1_000_000.0 / iterations;
        log.info("[perf] lowcode schema validation avg={}ms iterations={}", avgMillis, iterations);
        assertThat(avgMillis).isLessThan(20.0);
    }
}
