package com.apex.scaffold.domain.model.lowcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 低代码 Schema JSON 结构校验器单元测试。
 *
 * <p>覆盖合法表单/页面 schema 以及每类非法分支的失败路径与错误文案。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@DisplayName("SchemaJsonValidator 单元测试")
class SchemaJsonValidatorTest {

    private SchemaJsonValidator validator;

    /**
     * 初始化待测校验器。
     */
    @BeforeEach
    void setUp() {
        validator = new SchemaJsonValidator(new ObjectMapper(), dataSourceProperties());
    }

    private static LowCodeDataSourceProperties dataSourceProperties() {
        LowCodeDataSourceProperties properties = new LowCodeDataSourceProperties();
        properties.setAllowedPrefixes(List.of("/admin-api/v1/customers", "/api/v1/x"));
        return properties;
    }

    private static void assertInvalid(String schema, String path, String messagePart) {
        assertThatThrownBy(() ->
                        new SchemaJsonValidator(new ObjectMapper(), dataSourceProperties()).validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .satisfies(ex -> {
                    SchemaValidationException e = (SchemaValidationException) ex;
                    assertThat(e.getPath()).isEqualTo(path);
                    assertThat(e.getMessage()).contains(messagePart);
                });
    }

    @Test
    @DisplayName("合法表单 schema 应校验通过")
    void validFormSchema_shouldPass() {
        String schema = """
                {
                  "key": "customer",
                  "title": "客户",
                  "form": [
                    {"prop": "name", "label": "姓名", "control": "input", "defaultValue": "x",
                     "rules": [{"required": true, "message": "必填", "trigger": "blur"}]},
                    {"prop": "tags", "label": "标签", "control": "tags",
                     "options": [{"value": "a", "label": "A", "children": [{"value": "b", "label": "B"}]}]},
                    {"prop": "note", "label": "备注", "control": "textarea", "disabledOnEdit": false,
                     "formOnly": true, "filterable": false, "placeholder": "p", "min": 0, "max": 10,
                     "defaultValue": [1, "a", true, null]},
                    {"prop": "c", "label": "C", "control": "custom", "customRender": "x"}
                  ]
                }
                """;
        validator.validateFormSchema(schema);
    }

    @Test
    @DisplayName("合法页面 schema 应校验通过")
    void validPageSchema_shouldPass() {
        String schema = """
                {
                  "formCode": "customer",
                  "key": "customer-page",
                  "title": "客户管理",
                  "paginated": true,
                  "defaultPageSize": 20,
                  "statusProp": "status",
                  "statusOnValue": 1,
                  "form": [{"prop": "name", "label": "姓名", "control": "input"}],
                  "columns": [{"prop": "name", "label": "姓名", "width": 120, "fixed": "left",
                    "showOverflowTooltip": true, "format": "default", "unit": "元", "slot": "x"}],
                  "search": [{"prop": "name", "label": "姓名", "control": "input", "width": 200,
                    "options": [{"value": "a", "label": "A"}]}],
                  "rowActions": [{"key": "edit", "label": "编辑", "type": "primary", "permission": "p",
                    "visibleWhen": "status-off", "labelOn": "开", "labelOff": "关",
                    "items": [{"key": "sub", "label": "子", "divided": true}]}],
                  "toolbar": [{"key": "add", "label": "新增", "type": "primary", "icon": "plus"}],
                  "statusMap": [{"value": 1, "label": "启用", "type": "success"}],
                  "messages": {"create": "c", "update": "u", "remove": "r", "toggle": "t"}
                }
                """;
        validator.validatePageSchema(schema);
    }

    @Test
    @DisplayName("statusOnValue 为 null 的页面 schema 应校验通过")
    void pageSchemaWithNullStatusOnValue_shouldPass() {
        String schema = "{\"statusOnValue\": null, \"form\": [], \"columns\": []}";
        validator.validatePageSchema(schema);
    }

    @Nested
    @DisplayName("根节点解析校验")
    class RootValidation {

        @Test
        @DisplayName("空、空白与 null schema 应拒绝")
        void blankSchema_shouldReject() {
            assertInvalid(null, "", "schema JSON 不能为空");
            assertInvalid("", "", "schema JSON 不能为空");
            assertInvalid("   ", "", "schema JSON 不能为空");
        }

        @Test
        @DisplayName("非法 JSON 文本应拒绝")
        void invalidJson_shouldReject() {
            assertThatThrownBy(() -> validator.validateFormSchema("{"))
                    .isInstanceOf(SchemaValidationException.class)
                    .hasMessageContaining("schema JSON 解析失败: ")
                    .extracting(e -> ((SchemaValidationException) e).getPath())
                    .isEqualTo("");
        }

        @Test
        @DisplayName("顶层非对象应拒绝")
        void nonObjectRoot_shouldReject() {
            assertInvalid("[]", "", "schema JSON 顶层必须为对象");
            assertInvalid("\"abc\"", "", "schema JSON 顶层必须为对象");
        }

        @Test
        @DisplayName("顶层未知字段应拒绝")
        void unknownTopLevelKey_shouldReject() {
            assertInvalid("{\"unknown\": 1, \"form\": []}", "unknown", "不支持的字段: unknown");
        }
    }

    @Nested
    @DisplayName("表单 schema 校验")
    class FormSchemaValidation {

        @Test
        @DisplayName("表单 key/title 类型错误应拒绝")
        void optionalStringWrongType_shouldReject() {
            assertInvalid("{\"key\": 1, \"form\": []}", "key", "必须为字符串");
            assertInvalid("{\"title\": true, \"form\": []}", "title", "必须为字符串");
        }

        @Test
        @DisplayName("缺少 form 字段应拒绝")
        void missingForm_shouldReject() {
            assertInvalid("{}", "form", "必填数组字段缺失");
        }

        @Test
        @DisplayName("form 非数组应拒绝")
        void formNotArray_shouldReject() {
            assertInvalid("{\"form\": \"x\"}", "form", "必填数组字段缺失");
        }

        @Test
        @DisplayName("表单字段必填项与控件白名单应校验")
        void fieldRequiredAndControlWhitelist_shouldReject() {
            assertInvalid("{\"form\": [{\"label\": \"L\", \"control\": \"input\"}]}", "form[0].prop", "必填字符串字段缺失或为空");
            assertInvalid("{\"form\": [{\"prop\": \"p\", \"control\": \"input\"}]}", "form[0].label", "必填字符串字段缺失或为空");
            assertInvalid("{\"form\": [{\"prop\": \"p\", \"label\": \"L\"}]}", "form[0].control", "必填字符串字段缺失或为空");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"editor\"}]}",
                    "form[0].control",
                    "不支持的控件类型: editor");
        }

        @Test
        @DisplayName("表单字段未知键应拒绝")
        void fieldUnknownKey_shouldReject() {
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"foo\": 1}]}",
                    "form[0].foo",
                    "不支持的字段: foo");
        }

        @Test
        @DisplayName("表单字段可选属性类型错误应拒绝")
        void fieldOptionalTypes_shouldReject() {
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"placeholder\": 1}]}",
                    "form[0].placeholder",
                    "必须为字符串");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"accept\": 1}]}",
                    "form[0].accept",
                    "必须为字符串");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"disabledOnEdit\": \"x\"}]}",
                    "form[0].disabledOnEdit",
                    "必须为布尔值");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"formOnly\": \"x\"}]}",
                    "form[0].formOnly",
                    "必须为布尔值");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"filterable\": \"x\"}]}",
                    "form[0].filterable",
                    "必须为布尔值");
        }

        @Test
        @DisplayName("custom 控件缺少 customRender 应拒绝")
        void customControlMissingRender_shouldReject() {
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"custom\"}]}",
                    "form[0].customRender",
                    "必填字符串字段缺失或为空");
        }

        @Test
        @DisplayName("defaultValue 非标量应拒绝")
        void defaultValueNonScalar_shouldReject() {
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"defaultValue\": {\"a\": 1}}]}",
                    "form[0].defaultValue",
                    "必须为标量值");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"defaultValue\": [\"ok\", {\"a\": 1}]}]}",
                    "form[0].defaultValue[1]",
                    "必须为标量值");
        }

        @Test
        @DisplayName("options 缺 value 或 value 非标量应拒绝")
        void optionsValidation_shouldReject() {
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"select\", \"options\": [{\"label\": \"A\"}]}]}",
                    "form[0].options[0].value",
                    "必填字段缺失");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"select\", \"options\": [{\"value\": {}, \"label\": \"A\"}]}]}",
                    "form[0].options[0].value",
                    "必须为标量值");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"select\", \"options\": {}}]}",
                    "form[0].options",
                    "必须为数组");
        }

        @Test
        @DisplayName("rules 非数组与规则字段非法应拒绝")
        void rulesValidation_shouldReject() {
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": {}}]}",
                    "form[0].rules",
                    "必须为数组");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": [{\"required\": \"true\"}]}]}",
                    "form[0].rules[0].required",
                    "必须为布尔值");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": [{\"message\": 1}]}]}",
                    "form[0].rules[0].message",
                    "必须为字符串");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": [{\"pattern\": 1}]}]}",
                    "form[0].rules[0].pattern",
                    "必须为字符串");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": [{\"trigger\": \"click\"}]}]}",
                    "form[0].rules[0].trigger",
                    "不支持的取值: click");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": [{\"validator\": \"regex\"}]}]}",
                    "form[0].rules[0].validator",
                    "不支持的取值: regex");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": [{\"min\": \"a\"}]}]}",
                    "form[0].rules[0].min",
                    "必须为数字");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"rules\": [{\"max\": \"a\"}]}]}",
                    "form[0].rules[0].max",
                    "必须为数字");
        }

        @Test
        @DisplayName("min/max 非数字应拒绝")
        void minMaxNonNumber_shouldReject() {
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"number\", \"min\": \"a\"}]}",
                    "form[0].min",
                    "必须为数字");
            assertInvalid(
                    "{\"form\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"number\", \"max\": \"a\"}]}",
                    "form[0].max",
                    "必须为数字");
        }
    }

    @Nested
    @DisplayName("页面 schema 校验")
    class PageSchemaValidation {

        private static final String BASE = "\"form\": [], \"columns\": []";

        @Test
        @DisplayName("缺少 columns 应拒绝")
        void missingColumns_shouldReject() {
            assertThatThrownBy(() -> validator.validatePageSchema("{\"form\": []}"))
                    .isInstanceOf(SchemaValidationException.class)
                    .hasMessageContaining("必填数组字段缺失")
                    .extracting(e -> ((SchemaValidationException) e).getPath())
                    .isEqualTo("columns");
        }

        @Test
        @DisplayName("页面顶层可选字段类型错误应拒绝")
        void optionalFieldTypes_shouldReject() {
            assertThatThrownBy(() -> validator.validatePageSchema("{\"formCode\": 1, " + BASE + "}"))
                    .isInstanceOf(SchemaValidationException.class)
                    .hasMessageContaining("必须为字符串")
                    .extracting(e -> ((SchemaValidationException) e).getPath())
                    .isEqualTo("formCode");
            assertThatThrownBy(() -> validator.validatePageSchema("{\"paginated\": \"x\", " + BASE + "}"))
                    .isInstanceOf(SchemaValidationException.class)
                    .hasMessageContaining("必须为布尔值")
                    .extracting(e -> ((SchemaValidationException) e).getPath())
                    .isEqualTo("paginated");
            assertThatThrownBy(() -> validator.validatePageSchema("{\"defaultPageSize\": 0, " + BASE + "}"))
                    .isInstanceOf(SchemaValidationException.class)
                    .hasMessageContaining("必须为正整数")
                    .extracting(e -> ((SchemaValidationException) e).getPath())
                    .isEqualTo("defaultPageSize");
            assertThatThrownBy(() -> validator.validatePageSchema("{\"statusProp\": 1, " + BASE + "}"))
                    .isInstanceOf(SchemaValidationException.class)
                    .hasMessageContaining("必须为字符串")
                    .extracting(e -> ((SchemaValidationException) e).getPath())
                    .isEqualTo("statusProp");
            assertThatThrownBy(() -> validator.validatePageSchema("{\"statusOnValue\": {\"a\": 1}, " + BASE + "}"))
                    .isInstanceOf(SchemaValidationException.class)
                    .hasMessageContaining("必须为标量值")
                    .extracting(e -> ((SchemaValidationException) e).getPath())
                    .isEqualTo("statusOnValue");
        }

        @Test
        @DisplayName("列定义非法应拒绝")
        void columnsValidation_shouldReject() {
            assertInvalidPage("{\"columns\": [{\"label\": \"L\"}], \"form\": []}", "columns[0].prop", "必填字符串字段缺失或为空");
            assertInvalidPage("{\"columns\": [{\"prop\": \"p\"}], \"form\": []}", "columns[0].label", "必填字符串字段缺失或为空");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"width\": \"a\"}], \"form\": []}",
                    "columns[0].width",
                    "必须为数字");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"minWidth\": \"a\"}], \"form\": []}",
                    "columns[0].minWidth",
                    "必须为数字");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"showOverflowTooltip\": \"a\"}], \"form\": []}",
                    "columns[0].showOverflowTooltip",
                    "必须为布尔值");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"fixed\": \"top\"}], \"form\": []}",
                    "columns[0].fixed",
                    "不支持的取值: top");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"format\": \"money\"}], \"form\": []}",
                    "columns[0].format",
                    "不支持的取值: money");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"unit\": 1}], \"form\": []}",
                    "columns[0].unit",
                    "必须为字符串");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"slot\": 1}], \"form\": []}",
                    "columns[0].slot",
                    "必须为字符串");
            assertInvalidPage(
                    "{\"columns\": [{\"prop\": \"p\", \"label\": \"L\", \"foo\": 1}], \"form\": []}",
                    "columns[0].foo",
                    "不支持的字段: foo");
        }

        @Test
        @DisplayName("搜索区定义非法应拒绝")
        void searchValidation_shouldReject() {
            assertInvalidPage("{\"form\": [], \"columns\": [], \"search\": {}}", "search", "必须为数组");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"search\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"switch\"}]}",
                    "search[0].control",
                    "不支持的搜索控件类型: switch");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"search\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"input\", \"width\": \"a\"}]}",
                    "search[0].width",
                    "必须为数字");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"search\": [{\"prop\": \"p\", \"label\": \"L\", \"control\": \"select\", \"options\": {}}]}",
                    "search[0].options",
                    "必须为数组");
        }

        @Test
        @DisplayName("行操作定义非法应拒绝")
        void rowActionsValidation_shouldReject() {
            assertInvalidPage("{\"form\": [], \"columns\": [], \"rowActions\": {}}", "rowActions", "必须为数组");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"rowActions\": [{\"label\": \"L\"}]}",
                    "rowActions[0].key",
                    "必填字符串字段缺失或为空");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"rowActions\": [{\"key\": \"k\", \"label\": \"L\", \"type\": \"ghost\"}]}",
                    "rowActions[0].type",
                    "不支持的取值: ghost");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"rowActions\": [{\"key\": \"k\", \"label\": \"L\", \"visibleWhen\": true}]}",
                    "rowActions[0].visibleWhen",
                    "仅允许 always/status-on/status-off");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"rowActions\": [{\"key\": \"k\", \"label\": \"L\", \"visibleWhen\": \"bad\"}]}",
                    "rowActions[0].visibleWhen",
                    "仅允许 always/status-on/status-off");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"rowActions\": [{\"key\": \"k\", \"label\": \"L\", \"items\": {}}]}",
                    "rowActions[0].items",
                    "必须为数组");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"rowActions\": [{\"key\": \"k\", \"label\": \"L\", \"items\": [{\"label\": \"S\"}]}]}",
                    "rowActions[0].items[0].key",
                    "必填字符串字段缺失或为空");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"rowActions\": [{\"key\": \"k\", \"label\": \"L\", \"items\": [{\"key\": \"s\", \"label\": \"S\", \"divided\": \"x\"}]}]}",
                    "rowActions[0].items[0].divided",
                    "必须为布尔值");
        }

        @Test
        @DisplayName("工具栏定义非法应拒绝")
        void toolbarValidation_shouldReject() {
            assertInvalidPage("{\"form\": [], \"columns\": [], \"toolbar\": {}}", "toolbar", "必须为数组");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"toolbar\": [{\"label\": \"L\"}]}",
                    "toolbar[0].key",
                    "必填字符串字段缺失或为空");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"toolbar\": [{\"key\": \"k\", \"label\": \"L\", \"type\": \"ghost\"}]}",
                    "toolbar[0].type",
                    "不支持的取值: ghost");
        }

        @Test
        @DisplayName("状态映射定义非法应拒绝")
        void statusMapValidation_shouldReject() {
            assertInvalidPage("{\"form\": [], \"columns\": [], \"statusMap\": {}}", "statusMap", "必须为数组");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"statusMap\": [{\"label\": \"L\"}]}",
                    "statusMap[0].value",
                    "必填字段缺失");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"statusMap\": [{\"value\": {}, \"label\": \"L\"}]}",
                    "statusMap[0].value",
                    "必须为字符串、数字或布尔值");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"statusMap\": [{\"value\": 1, \"label\": \"L\", \"type\": \"ghost\"}]}",
                    "statusMap[0].type",
                    "不支持的取值: ghost");
        }

        @Test
        @DisplayName("消息配置非法应拒绝")
        void messagesValidation_shouldReject() {
            assertInvalidPage("{\"form\": [], \"columns\": [], \"messages\": []}", "messages", "必须为对象");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"messages\": {\"unknown\": \"x\"}}",
                    "messages.unknown",
                    "不支持的字段: unknown");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"messages\": {\"create\": 1}}", "messages.create", "必须为字符串");
        }

        @Test
        @DisplayName("合法 dataSource 同源路径与 CRUD 操作应校验通过")
        void validDataSource_shouldPass() {
            String schema = "{\"form\": [], \"columns\": [], \"dataSource\": {"
                    + "\"baseUrl\": \"/admin-api/v1/customers\", \"idField\": \"id\","
                    + "\"pageParam\": \"page\", \"sizeParam\": \"size\","
                    + "\"operations\": {"
                    + "\"list\": {\"url\": \"/admin-api/v1/customers\", \"method\": \"GET\"},"
                    + "\"create\": {\"url\": \"/admin-api/v1/customers\", \"method\": \"POST\"},"
                    + "\"update\": {\"url\": \"/admin-api/v1/customers/{id}\", \"method\": \"PUT\"},"
                    + "\"remove\": {\"url\": \"/admin-api/v1/customers/{id}\", \"method\": \"DELETE\"}"
                    + "}}}";
            validator.validatePageSchema(schema);
        }

        @Test
        @DisplayName("dataSource 非法路径、协议与操作应拒绝")
        void invalidDataSource_shouldReject() {
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"/api/v1/x\"}, \"dataSourceX\": 1}",
                    "dataSourceX",
                    "不支持的字段");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {}}", "dataSource.baseUrl", "必填字符串字段缺失或为空");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"https://evil.example/x\"}}",
                    "dataSource.baseUrl",
                    "数据源地址不合法");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"/api/v1/../internal/x\"}}",
                    "dataSource.baseUrl",
                    "数据源地址不合法");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"javascript:alert(1)\"}}",
                    "dataSource.baseUrl",
                    "数据源地址不合法");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"//evil.example/x\"}}",
                    "dataSource.baseUrl",
                    "数据源地址不合法");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"/api/v1/internal/x\"}}",
                    "dataSource.baseUrl",
                    "数据源地址不合法");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"/api/v1/x\", \"idField\": \"1bad\"}}",
                    "dataSource.idField",
                    "合法参数名");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"/api/v1/x\", \"operations\": {\"drop\": {\"url\": \"/api/v1/x\", \"method\": \"POST\"}}}}",
                    "dataSource.operations.drop",
                    "不支持的字段");
            assertInvalidPage(
                    "{\"form\": [], \"columns\": [], \"dataSource\": {\"baseUrl\": \"/api/v1/x\", \"operations\": {\"list\": {\"url\": \"/api/v1/x\", \"method\": \"POST\"}}}}",
                    "dataSource.operations.list.method",
                    "不支持方法");
        }

        private void assertInvalidPage(String schema, String path, String messagePart) {
            assertThatThrownBy(() -> validator.validatePageSchema(schema))
                    .isInstanceOf(SchemaValidationException.class)
                    .satisfies(ex -> {
                        SchemaValidationException e = (SchemaValidationException) ex;
                        assertThat(e.getPath()).isEqualTo(path);
                        assertThat(e.getMessage()).contains(messagePart);
                    });
        }
    }
}
