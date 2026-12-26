package com.apex.scaffold.domain.model.lowcode;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 低代码 Schema 表达式、i18n 键与栅格布局校验测试。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@DisplayName("SchemaJsonValidator 表达式与布局校验")
class SchemaJsonValidatorExpressionTest {

    private SchemaJsonValidator validator;

    @BeforeEach
    void setUp() {
        validator = new SchemaJsonValidator(new ObjectMapper(), new LowCodeDataSourceProperties());
    }

    @Test
    @DisplayName("合法表达式、函数、i18n 键与栅格布局通过校验")
    void acceptsValidExpressionsAndLayout() {
        String schema = """
                {
                  "key": "customer",
                  "title": "客户",
                  "titleKey": "lowcode.customer.title",
                  "layout": {"columns": 2},
                  "form": [
                    {
                      "prop": "amount",
                      "label": "金额",
                      "labelKey": "lowcode.customer.amount",
                      "placeholderKey": "lowcode.customer.amount.placeholder",
                      "messagesKey": "lowcode.customer.amount.msg",
                      "control": "number",
                      "span": 12,
                      "visibleWhen": {"op": "and", "args": [
                        {"op": "eq", "left": {"field": "type"}, "right": {"value": "vip"}},
                        {"op": "not", "left": {"op": "lt", "left": {"field": "amount"}, "right": {"value": 0}}}
                      ]},
                      "disabledWhen": {"op": "in", "left": {"field": "status"}, "right": {"value": ["CLOSED", "LOCKED"]}},
                      "requiredWhen": {"op": "contains", "left": {"field": "tags"}, "right": {"value": "urgent"}},
                      "compute": {"fn": "sum", "args": [{"field": "amount"}, {"value": 10}]}
                    },
                    {
                      "prop": "display",
                      "label": "展示",
                      "control": "input",
                      "compute": {"fn": "concat", "args": [{"fn": "upper", "args": [{"field": "name"}]}, {"value": "-"}]}
                    }
                  ]
                }
                """;
        validator.validateFormSchema(schema);
    }

    @Test
    @DisplayName("不支持的表达式操作符被拒绝")
    void rejectsUnknownOperator() {
        String schema = formWithField(
                "\"visibleWhen\": {\"op\": \"eval\", \"left\": {\"field\": \"a\"}, \"right\": {\"value\": 1}}");
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("表达式操作符");
    }

    @Test
    @DisplayName("不支持的表达式函数被拒绝")
    void rejectsUnknownFunction() {
        String schema = formWithField("\"compute\": {\"fn\": \"system\", \"args\": [{\"field\": \"a\"}]}");
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("表达式函数");
    }

    @Test
    @DisplayName("表达式嵌套深度超过上限被拒绝")
    void rejectsTooDeepExpression() {
        String expr = "{\"op\": \"eq\", \"left\": {\"field\": \"a\"}, \"right\": {\"value\": 1}}";
        for (int i = 0; i < 12; i++) {
            expr = "{\"op\": \"not\", \"left\": " + expr + "}";
        }
        String schema = formWithField("\"visibleWhen\": " + expr);
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("嵌套深度");
    }

    @Test
    @DisplayName("表达式 args 超过上限被拒绝")
    void rejectsTooManyArgs() {
        StringBuilder args = new StringBuilder();
        for (int i = 0; i < 21; i++) {
            if (i > 0) {
                args.append(',');
            }
            args.append("{\"value\": ").append(i).append('}');
        }
        String schema = formWithField("\"visibleWhen\": {\"op\": \"and\", \"args\": [" + args + "]}");
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("args");
    }

    @Test
    @DisplayName("span 超过 24 被拒绝")
    void rejectsInvalidSpan() {
        String schema = formWithField("\"span\": 25");
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("span");
    }

    @Test
    @DisplayName("非法 i18n 文案键被拒绝")
    void rejectsInvalidI18nKey() {
        String schema = formWithField("\"labelKey\": \"bad key with space\"");
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("i18n");
    }

    @Test
    @DisplayName("非法 layout.columns 被拒绝")
    void rejectsInvalidLayout() {
        String schema = "{\"key\":\"k\",\"title\":\"t\",\"layout\":{\"columns\":9},\"form\":[]}";
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .hasMessageContaining("layout.columns");
    }

    private String formWithField(String extra) {
        return "{\"key\":\"k\",\"title\":\"t\",\"form\":[{\"prop\":\"a\",\"label\":\"A\",\"control\":\"input\"," + extra
                + "}]}";
    }
}
