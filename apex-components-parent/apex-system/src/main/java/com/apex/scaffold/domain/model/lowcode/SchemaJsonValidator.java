package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 低代码表单与页面 JSON Schema 的领域校验器。
 *
 * <p>负责在保存元数据前校验 {@code schemaJson} 的合法性与可序列化子集：
 * 仅允许纯数据结构（对象、数组、字符串、数字、布尔与 null），
 * 拒绝函数表达式、未知字段、非法枚举值以及不合法的嵌套结构。</p>
 *
 * <h2>校验范围</h2>
 * <ul>
 *   <li>表单 Schema：顶层仅允许 {@code key/title/form}，{@code form} 为字段数组</li>
 *   <li>页面 Schema：覆盖列定义、搜索项、嵌入表单、行操作、工具栏、状态映射与文案</li>
 *   <li>{@code visibleWhen} 仅允许 {@code always/status-on/status-off}，拒绝函数占位</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaEntity
 * @see PageSchemaEntity
 * @see SchemaValidationException
 */
@Component
public class SchemaJsonValidator {

    /**
     * 表单控件类型白名单。
     */
    private static final Set<String> FIELD_CONTROLS = Set.of(
            "input",
            "textarea",
            "number",
            "nullable-number",
            "select",
            "switch",
            "date",
            "datetime",
            "tree-select",
            "file-upload",
            "tags",
            "custom");

    /**
     * 搜索控件类型白名单。
     */
    private static final Set<String> SEARCH_CONTROLS = Set.of("input", "select", "date", "datetime");

    /**
     * 字段规则触发器白名单。
     */
    private static final Set<String> RULE_TRIGGERS = Set.of("blur", "change");

    /**
     * 字段规则校验器白名单。
     */
    private static final Set<String> RULE_VALIDATORS = Set.of("json");

    /**
     * 列格式化类型白名单。
     */
    private static final Set<String> COLUMN_FORMATS = Set.of("default", "status", "datetime");

    /**
     * 操作与标签展示类型白名单。
     */
    private static final Set<String> ACTION_TYPES = Set.of("primary", "success", "warning", "danger", "info");

    /**
     * 列固定方向白名单。
     */
    private static final Set<String> COLUMN_FIXED = Set.of("left", "right");

    /**
     * 行操作可见条件白名单（仅允许字符串枚举，拒绝函数）。
     */
    private static final Set<String> VISIBLE_WHEN = Set.of("always", "status-on", "status-off");

    /**
     * 表单 Schema 顶层字段白名单。
     */
    private static final Set<String> FORM_SCHEMA_KEYS = Set.of("key", "title", "form");

    /**
     * 页面 Schema 顶层字段白名单。
     */
    private static final Set<String> PAGE_SCHEMA_KEYS = Set.of(
            "formCode",
            "key",
            "title",
            "paginated",
            "defaultPageSize",
            "columns",
            "search",
            "form",
            "rowActions",
            "toolbar",
            "statusMap",
            "statusProp",
            "statusOnValue",
            "messages",
            "dataSource");

    /**
     * 表单字段对象字段白名单。
     */
    private static final Set<String> FIELD_KEYS = Set.of(
            "prop",
            "label",
            "control",
            "placeholder",
            "defaultValue",
            "rules",
            "options",
            "min",
            "max",
            "accept",
            "activeValue",
            "inactiveValue",
            "disabledOnEdit",
            "formOnly",
            "filterable",
            "customRender");

    /**
     * 字段规则对象字段白名单。
     */
    private static final Set<String> RULE_KEYS =
            Set.of("required", "message", "trigger", "min", "max", "pattern", "validator");

    /**
     * 字段选项对象字段白名单。
     */
    private static final Set<String> OPTION_KEYS = Set.of("value", "label", "children");

    /**
     * 表格列对象字段白名单。
     */
    private static final Set<String> COLUMN_KEYS =
            Set.of("prop", "label", "width", "minWidth", "fixed", "showOverflowTooltip", "format", "unit", "slot");

    /**
     * 搜索项对象字段白名单。
     */
    private static final Set<String> SEARCH_KEYS =
            Set.of("prop", "label", "control", "placeholder", "options", "width");

    /**
     * 行操作对象字段白名单。
     */
    private static final Set<String> ROW_ACTION_KEYS =
            Set.of("key", "label", "type", "permission", "visibleWhen", "items", "labelOn", "labelOff");

    /**
     * 行操作子项字段白名单。
     */
    private static final Set<String> ROW_ACTION_ITEM_KEYS = Set.of("key", "label", "divided");

    /**
     * 工具栏按钮字段白名单。
     */
    private static final Set<String> TOOLBAR_ACTION_KEYS = Set.of("key", "label", "type", "permission", "icon");

    /**
     * 状态映射项字段白名单。
     */
    private static final Set<String> STATUS_MAP_KEYS = Set.of("value", "label", "type");

    /**
     * 页面文案对象字段白名单。
     */
    private static final Set<String> MESSAGE_KEYS = Set.of("create", "update", "remove", "toggle");

    /**
     * 页面数据源对象字段白名单。
     */
    private static final Set<String> DATA_SOURCE_KEYS =
            Set.of("baseUrl", "operations", "idField", "pageParam", "sizeParam");

    /**
     * 页面数据源操作白名单。
     */
    private static final Set<String> DATA_SOURCE_OPERATIONS =
            Set.of("list", "page", "create", "update", "remove", "toggleStatus");

    /**
     * 数据源操作对象字段白名单。
     */
    private static final Set<String> DATA_SOURCE_OPERATION_KEYS = Set.of("url", "method");

    /**
     * 数据源同源路径允许前缀。
     */
    private static final String[] DATA_SOURCE_ALLOWED_PREFIXES = {"/api/", "/admin-api/"};

    /**
     * 数据源参数名字符集。
     */
    private static final java.util.regex.Pattern DATA_SOURCE_PARAM_NAME =
            java.util.regex.Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

    /**
     * 页面状态值字段名。
     */
    private static final String KEY_STATUS_ON_VALUE = "statusOnValue";

    /**
     * 搜索区字段名。
     */
    private static final String KEY_SEARCH = "search";

    /**
     * 行操作字段名。
     */
    private static final String KEY_ROW_ACTIONS = "rowActions";

    /**
     * 工具栏字段名。
     */
    private static final String KEY_TOOLBAR = "toolbar";

    /**
     * 状态映射字段名。
     */
    private static final String KEY_STATUS_MAP = "statusMap";

    /**
     * 页面文案字段名。
     */
    private static final String KEY_MESSAGES = "messages";

    /**
     * 页面数据源字段名。
     */
    private static final String KEY_DATA_SOURCE = "dataSource";

    /**
     * 数据源操作集合字段名。
     */
    private static final String KEY_OPERATIONS = "operations";

    /**
     * 自定义渲染控件类型。
     */
    private static final String KEY_CUSTOM = "custom";

    /**
     * 表单字段默认值字段名。
     */
    private static final String KEY_DEFAULT_VALUE = "defaultValue";

    /**
     * 表单字段选项字段名。
     */
    private static final String KEY_OPTIONS = "options";

    /**
     * 表单字段规则字段名。
     */
    private static final String KEY_RULES = "rules";

    /**
     * 规则必填标记字段名。
     */
    private static final String KEY_RULE_REQUIRED = "required";

    /**
     * 规则触发方式字段名。
     */
    private static final String KEY_TRIGGER = "trigger";

    /**
     * 规则校验器字段名。
     */
    private static final String KEY_VALIDATOR = "validator";

    /**
     * 数值下限字段名。
     */
    private static final String KEY_MIN = "min";

    /**
     * 数值上限字段名。
     */
    private static final String KEY_MAX = "max";

    /**
     * JSON 解析器。
     */
    private final ObjectMapper objectMapper;

    /**
     * 创建校验器并注入解析器。
     *
     * @param objectMapper JSON 解析器
     */
    public SchemaJsonValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 校验表单 Schema JSON。
     *
     * @param schemaJson 表单 Schema JSON 字符串
     * @throws SchemaValidationException 当 JSON 非法或不符合结构约束时抛出
     */
    public void validateFormSchema(String schemaJson) {
        JsonNode root = parseObject(schemaJson);
        validateObjectKeys(root, FORM_SCHEMA_KEYS, "");
        validateOptionalString(root, "key", "");
        validateOptionalString(root, "title", "");
        JsonNode form = requireArray(root, "form", "");
        validateFormFields(form, "form");
    }

    /**
     * 校验页面 Schema JSON。
     *
     * @param schemaJson 页面 Schema JSON 字符串
     * @throws SchemaValidationException 当 JSON 非法或不符合结构约束时抛出
     */
    public void validatePageSchema(String schemaJson) {
        JsonNode root = parseObject(schemaJson);
        validateObjectKeys(root, PAGE_SCHEMA_KEYS, "");
        validateOptionalString(root, "formCode", "");
        validateOptionalString(root, "key", "");
        validateOptionalString(root, "title", "");
        validateOptionalBoolean(root, "paginated", "");
        validateOptionalPositiveInt(root, "defaultPageSize", "");
        validateOptionalString(root, "statusProp", "");
        if (root.has(KEY_STATUS_ON_VALUE)) {
            requireScalar(root.get(KEY_STATUS_ON_VALUE), KEY_STATUS_ON_VALUE);
        }
        validateFormFields(requireArray(root, "form", ""), "form");
        validateColumns(requireArray(root, "columns", ""), "columns");
        if (root.has(KEY_SEARCH)) {
            validateSearch(root.get(KEY_SEARCH), KEY_SEARCH);
        }
        if (root.has(KEY_ROW_ACTIONS)) {
            validateRowActions(root.get(KEY_ROW_ACTIONS), KEY_ROW_ACTIONS);
        }
        if (root.has(KEY_TOOLBAR)) {
            validateToolbar(root.get(KEY_TOOLBAR), KEY_TOOLBAR);
        }
        if (root.has(KEY_STATUS_MAP)) {
            validateStatusMap(root.get(KEY_STATUS_MAP), KEY_STATUS_MAP);
        }
        if (root.has(KEY_MESSAGES)) {
            validateMessages(root.get(KEY_MESSAGES), KEY_MESSAGES);
        }
        if (root.has(KEY_DATA_SOURCE)) {
            validateDataSource(root.get(KEY_DATA_SOURCE), KEY_DATA_SOURCE);
        }
    }

    /**
     * 解析并校验根节点为 JSON 对象。
     *
     * @param schemaJson JSON 字符串
     * @return 根对象节点
     */
    private JsonNode parseObject(String schemaJson) {
        if (schemaJson == null || schemaJson.isBlank()) {
            throw new SchemaValidationException("", "schema JSON 不能为空");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(schemaJson);
        } catch (Exception e) {
            throw new SchemaValidationException("", "schema JSON 解析失败: " + e.getMessage());
        }
        if (root == null || !root.isObject()) {
            throw new SchemaValidationException("", "schema JSON 顶层必须为对象");
        }
        return root;
    }

    /**
     * 校验对象仅包含白名单字段。
     *
     * @param node 对象节点
     * @param allowed 允许的字段集合
     * @param path 当前路径
     */
    private void validateObjectKeys(JsonNode node, Set<String> allowed, String path) {
        if (node == null || !node.isObject()) {
            throw new SchemaValidationException(path, "必须为对象");
        }
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            String field = fields.next().getKey();
            if (!allowed.contains(field)) {
                throw new SchemaValidationException(childPath(path, field), "不支持的字段: " + field);
            }
        }
    }

    /**
     * 校验字段是否为非空字符串。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateRequiredString(JsonNode node, String field, String path) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new SchemaValidationException(childPath(path, field), "必填字符串字段缺失或为空");
        }
    }

    /**
     * 校验可选字符串字段。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateOptionalString(JsonNode node, String field, String path) {
        if (!node.has(field) || node.get(field).isNull()) {
            return;
        }
        JsonNode value = node.get(field);
        if (!value.isTextual()) {
            throw new SchemaValidationException(childPath(path, field), "必须为字符串");
        }
    }

    /**
     * 校验可选布尔字段。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateOptionalBoolean(JsonNode node, String field, String path) {
        if (!node.has(field) || node.get(field).isNull()) {
            return;
        }
        if (!node.get(field).isBoolean()) {
            throw new SchemaValidationException(childPath(path, field), "必须为布尔值");
        }
    }

    /**
     * 校验可选正整数字段。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateOptionalPositiveInt(JsonNode node, String field, String path) {
        if (!node.has(field) || node.get(field).isNull()) {
            return;
        }
        JsonNode value = node.get(field);
        if (!value.isIntegralNumber() || !value.canConvertToInt() || value.asInt() <= 0) {
            throw new SchemaValidationException(childPath(path, field), "必须为正整数");
        }
    }

    /**
     * 校验必填数组字段。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     * @return 数组节点
     */
    private JsonNode requireArray(JsonNode node, String field, String path) {
        JsonNode value = node.get(field);
        if (value == null || !value.isArray()) {
            throw new SchemaValidationException(childPath(path, field), "必填数组字段缺失");
        }
        return value;
    }

    /**
     * 校验字段数组（表单字段或页面内嵌表单字段）。
     *
     * @param array 字段数组
     * @param path 当前路径
     */
    private void validateFormFields(JsonNode array, String path) {
        if (!array.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < array.size(); i++) {
            validateFormField(array.get(i), path + "[" + i + "]");
        }
    }

    /**
     * 校验单个表单字段定义。
     *
     * @param node 字段节点
     * @param path 当前路径
     */
    private void validateFormField(JsonNode node, String path) {
        validateObjectKeys(node, FIELD_KEYS, path);
        validateRequiredString(node, "prop", path);
        validateRequiredString(node, "label", path);
        validateRequiredString(node, "control", path);
        String control = node.get("control").asText();
        if (!FIELD_CONTROLS.contains(control)) {
            throw new SchemaValidationException(childPath(path, "control"), "不支持的控件类型: " + control);
        }
        validateOptionalString(node, "placeholder", path);
        validateOptionalString(node, "accept", path);
        validateOptionalBoolean(node, "disabledOnEdit", path);
        validateOptionalBoolean(node, "formOnly", path);
        validateOptionalBoolean(node, "filterable", path);
        if (KEY_CUSTOM.equals(control)) {
            validateRequiredString(node, "customRender", path);
        } else {
            validateOptionalString(node, "customRender", path);
        }
        if (node.has(KEY_DEFAULT_VALUE)) {
            validateDefaultValue(node.get(KEY_DEFAULT_VALUE), childPath(path, KEY_DEFAULT_VALUE));
        }
        if (node.has(KEY_OPTIONS)) {
            validateOptions(node.get(KEY_OPTIONS), childPath(path, KEY_OPTIONS));
        }
        if (node.has(KEY_RULES)) {
            JsonNode rules = node.get(KEY_RULES);
            if (!rules.isArray()) {
                throw new SchemaValidationException(childPath(path, KEY_RULES), "必须为数组");
            }
            for (int i = 0; i < rules.size(); i++) {
                validateRule(rules.get(i), childPath(path, KEY_RULES) + "[" + i + "]");
            }
        }
        validateOptionalNumberField(node, KEY_MIN, path);
        validateOptionalNumberField(node, KEY_MAX, path);
    }

    /**
     * 校验可选数字字段。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateOptionalNumberField(JsonNode node, String field, String path) {
        if (node.has(field) && !node.get(field).isNull() && !node.get(field).isNumber()) {
            throw new SchemaValidationException(childPath(path, field), "必须为数字");
        }
    }

    /**
     * 校验默认值仅允许标量或标量数组。
     *
     * @param node 默认值节点
     * @param path 当前路径
     */
    private void validateDefaultValue(JsonNode node, String path) {
        if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                requireScalar(node.get(i), path + "[" + i + "]");
            }
            return;
        }
        requireScalar(node, path);
    }

    /**
     * 校验节点为标量（字符串、数字、布尔或 null）。
     *
     * @param node 节点
     * @param path 当前路径
     */
    private void requireScalar(JsonNode node, String path) {
        if (node == null) {
            throw new SchemaValidationException(path, "必须为标量值");
        }
        if (!(node.isTextual() || node.isNumber() || node.isBoolean() || node.isNull())) {
            throw new SchemaValidationException(path, "必须为标量值");
        }
    }

    /**
     * 校验字段规则定义。
     *
     * @param node 规则节点
     * @param path 当前路径
     */
    private void validateRule(JsonNode node, String path) {
        validateObjectKeys(node, RULE_KEYS, path);
        if (node.has(KEY_RULE_REQUIRED) && !node.get(KEY_RULE_REQUIRED).isBoolean()) {
            throw new SchemaValidationException(childPath(path, KEY_RULE_REQUIRED), "必须为布尔值");
        }
        validateOptionalString(node, "message", path);
        validateOptionalString(node, "pattern", path);
        if (node.has(KEY_TRIGGER) && !node.get(KEY_TRIGGER).isNull()) {
            validateEnumString(node.get(KEY_TRIGGER), RULE_TRIGGERS, childPath(path, KEY_TRIGGER));
        }
        if (node.has(KEY_VALIDATOR) && !node.get(KEY_VALIDATOR).isNull()) {
            validateEnumString(node.get(KEY_VALIDATOR), RULE_VALIDATORS, childPath(path, KEY_VALIDATOR));
        }
        validateOptionalNumberField(node, KEY_MIN, path);
        validateOptionalNumberField(node, KEY_MAX, path);
    }

    /**
     * 校验枚举字符串值。
     *
     * @param node 值节点
     * @param allowed 允许集合
     * @param path 当前路径
     */
    private void validateEnumString(JsonNode node, Set<String> allowed, String path) {
        if (!node.isTextual() || !allowed.contains(node.asText())) {
            throw new SchemaValidationException(path, "不支持的取值: " + node.asText());
        }
    }

    /**
     * 递归校验选项列表。
     *
     * @param array 选项数组
     * @param path 当前路径
     */
    private void validateOptions(JsonNode array, String path) {
        if (array == null || !array.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < array.size(); i++) {
            JsonNode option = array.get(i);
            String optionPath = path + "[" + i + "]";
            validateObjectKeys(option, OPTION_KEYS, optionPath);
            if (!option.has("value")) {
                throw new SchemaValidationException(childPath(optionPath, "value"), "必填字段缺失");
            }
            requireScalar(option.get("value"), childPath(optionPath, "value"));
            validateRequiredString(option, "label", optionPath);
            if (option.has("children")) {
                validateOptions(option.get("children"), childPath(optionPath, "children"));
            }
        }
    }

    /**
     * 校验表格列数组。
     *
     * @param array 列数组
     * @param path 当前路径
     */
    private void validateColumns(JsonNode array, String path) {
        if (!array.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < array.size(); i++) {
            JsonNode node = array.get(i);
            String columnPath = path + "[" + i + "]";
            validateObjectKeys(node, COLUMN_KEYS, columnPath);
            validateRequiredString(node, "prop", columnPath);
            validateRequiredString(node, "label", columnPath);
            validateOptionalNumber(node, "width", columnPath);
            validateOptionalNumber(node, "minWidth", columnPath);
            validateOptionalString(node, "unit", columnPath);
            validateOptionalString(node, "slot", columnPath);
            if (node.has("showOverflowTooltip")
                    && !node.get("showOverflowTooltip").isBoolean()) {
                throw new SchemaValidationException(childPath(columnPath, "showOverflowTooltip"), "必须为布尔值");
            }
            if (node.has("fixed") && !node.get("fixed").isNull()) {
                validateEnumString(node.get("fixed"), COLUMN_FIXED, childPath(columnPath, "fixed"));
            }
            if (node.has("format") && !node.get("format").isNull()) {
                validateEnumString(node.get("format"), COLUMN_FORMATS, childPath(columnPath, "format"));
            }
        }
    }

    /**
     * 校验可选数字字段。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateOptionalNumber(JsonNode node, String field, String path) {
        if (node.has(field) && !node.get(field).isNull() && !node.get(field).isNumber()) {
            throw new SchemaValidationException(childPath(path, field), "必须为数字");
        }
    }

    /**
     * 校验搜索项定义。
     *
     * @param node 搜索节点
     * @param path 当前路径
     */
    private void validateSearch(JsonNode node, String path) {
        if (node == null || !node.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            String itemPath = path + "[" + i + "]";
            validateObjectKeys(item, SEARCH_KEYS, itemPath);
            validateRequiredString(item, "prop", itemPath);
            validateRequiredString(item, "label", itemPath);
            validateRequiredString(item, "control", itemPath);
            String control = item.get("control").asText();
            if (!SEARCH_CONTROLS.contains(control)) {
                throw new SchemaValidationException(childPath(itemPath, "control"), "不支持的搜索控件类型: " + control);
            }
            validateOptionalString(item, "placeholder", itemPath);
            validateOptionalNumber(item, "width", itemPath);
            if (item.has("options")) {
                validateOptions(item.get("options"), childPath(itemPath, "options"));
            }
        }
    }

    /**
     * 校验行操作数组。
     *
     * @param node 行操作数组
     * @param path 当前路径
     */
    private void validateRowActions(JsonNode node, String path) {
        if (node == null || !node.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < node.size(); i++) {
            JsonNode action = node.get(i);
            String actionPath = path + "[" + i + "]";
            validateObjectKeys(action, ROW_ACTION_KEYS, actionPath);
            validateRequiredString(action, "key", actionPath);
            validateRequiredString(action, "label", actionPath);
            validateOptionalString(action, "permission", actionPath);
            validateOptionalString(action, "labelOn", actionPath);
            validateOptionalString(action, "labelOff", actionPath);
            if (action.has("type") && !action.get("type").isNull()) {
                validateEnumString(action.get("type"), ACTION_TYPES, childPath(actionPath, "type"));
            }
            if (action.has("visibleWhen") && !action.get("visibleWhen").isNull()) {
                JsonNode visibleWhen = action.get("visibleWhen");
                if (!visibleWhen.isTextual() || !VISIBLE_WHEN.contains(visibleWhen.asText())) {
                    throw new SchemaValidationException(
                            childPath(actionPath, "visibleWhen"), "仅允许 always/status-on/status-off");
                }
            }
            if (action.has("items")) {
                validateRowActionItems(action.get("items"), childPath(actionPath, "items"));
            }
        }
    }

    /**
     * 校验行操作子项数组。
     *
     * @param node 子项数组
     * @param path 当前路径
     */
    private void validateRowActionItems(JsonNode node, String path) {
        if (node == null || !node.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            String itemPath = path + "[" + i + "]";
            validateObjectKeys(item, ROW_ACTION_ITEM_KEYS, itemPath);
            validateRequiredString(item, "key", itemPath);
            validateRequiredString(item, "label", itemPath);
            if (item.has("divided") && !item.get("divided").isBoolean()) {
                throw new SchemaValidationException(childPath(itemPath, "divided"), "必须为布尔值");
            }
        }
    }

    /**
     * 校验工具栏按钮数组。
     *
     * @param node 工具栏数组
     * @param path 当前路径
     */
    private void validateToolbar(JsonNode node, String path) {
        if (node == null || !node.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < node.size(); i++) {
            JsonNode action = node.get(i);
            String actionPath = path + "[" + i + "]";
            validateObjectKeys(action, TOOLBAR_ACTION_KEYS, actionPath);
            validateRequiredString(action, "key", actionPath);
            validateRequiredString(action, "label", actionPath);
            validateOptionalString(action, "permission", actionPath);
            validateOptionalString(action, "icon", actionPath);
            if (action.has("type") && !action.get("type").isNull()) {
                validateEnumString(action.get("type"), ACTION_TYPES, childPath(actionPath, "type"));
            }
        }
    }

    /**
     * 校验状态映射数组。
     *
     * @param node 状态映射数组
     * @param path 当前路径
     */
    private void validateStatusMap(JsonNode node, String path) {
        if (node == null || !node.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        for (int i = 0; i < node.size(); i++) {
            JsonNode entry = node.get(i);
            String entryPath = path + "[" + i + "]";
            validateObjectKeys(entry, STATUS_MAP_KEYS, entryPath);
            if (!entry.has("value")) {
                throw new SchemaValidationException(childPath(entryPath, "value"), "必填字段缺失");
            }
            JsonNode value = entry.get("value");
            if (!(value.isTextual() || value.isNumber() || value.isBoolean())) {
                throw new SchemaValidationException(childPath(entryPath, "value"), "必须为字符串、数字或布尔值");
            }
            validateRequiredString(entry, "label", entryPath);
            if (entry.has("type") && !entry.get("type").isNull()) {
                validateEnumString(entry.get("type"), ACTION_TYPES, childPath(entryPath, "type"));
            }
        }
    }

    /**
     * 校验页面运行期数据源配置。
     *
     * <p>仅允许同源相对路径（{@code /api/} 或 {@code /admin-api/} 前缀）与白名单 HTTP 方法，
     * 拒绝外部 URL、路径穿越、内部接口路径与脚本协议。</p>
     *
     * @param node 数据源节点
     * @param path 当前路径
     */
    private void validateDataSource(JsonNode node, String path) {
        validateObjectKeys(node, DATA_SOURCE_KEYS, path);
        validateRequiredString(node, "baseUrl", path);
        validateSafeUrl(node.get("baseUrl").asText(), childPath(path, "baseUrl"));
        validateOptionalParamName(node, "idField", path);
        validateOptionalParamName(node, "pageParam", path);
        validateOptionalParamName(node, "sizeParam", path);
        if (node.has(KEY_OPERATIONS)) {
            JsonNode operations = node.get(KEY_OPERATIONS);
            validateObjectKeys(operations, DATA_SOURCE_OPERATIONS, childPath(path, KEY_OPERATIONS));
            Iterator<String> names = operations.fieldNames();
            while (names.hasNext()) {
                String operation = names.next();
                String operationPath = childPath(path, KEY_OPERATIONS) + "." + operation;
                JsonNode config = operations.get(operation);
                validateObjectKeys(config, DATA_SOURCE_OPERATION_KEYS, operationPath);
                validateRequiredString(config, "url", operationPath);
                validateSafeUrl(config.get("url").asText(), childPath(operationPath, "url"));
                validateRequiredString(config, "method", operationPath);
                validateOperationMethod(operation, config.get("method").asText(), operationPath);
            }
        }
    }

    /**
     * 校验数据源参数名。
     *
     * @param node 数据源对象
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateOptionalParamName(JsonNode node, String field, String path) {
        if (!node.has(field) || node.get(field).isNull()) {
            return;
        }
        JsonNode value = node.get(field);
        if (!value.isTextual()
                || !DATA_SOURCE_PARAM_NAME.matcher(value.asText()).matches()) {
            throw new SchemaValidationException(childPath(path, field), "必须为合法参数名");
        }
    }

    /**
     * 校验数据源路径为允许的同源安全路径。
     *
     * @param url 路径字符串
     * @param path 当前路径
     */
    private void validateSafeUrl(String url, String path) {
        if (url == null
                || url.contains("://")
                || url.startsWith("//")
                || url.contains("..")
                || url.contains("\\")
                || url.contains("javascript:")
                || url.contains("/internal/")
                || url.chars().anyMatch(Character::isWhitespace)) {
            throw new SchemaValidationException(path, "数据源地址不合法");
        }
        boolean allowed = false;
        for (String prefix : DATA_SOURCE_ALLOWED_PREFIXES) {
            if (url.startsWith(prefix)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            throw new SchemaValidationException(path, "数据源地址必须使用 /api/ 或 /admin-api/ 同源路径");
        }
    }

    /**
     * 校验操作对应的 HTTP 方法。
     *
     * @param operation 操作名
     * @param method HTTP 方法
     * @param path 当前路径
     */
    private void validateOperationMethod(String operation, String method, String path) {
        boolean allowed = switch (operation) {
            case "list", "page" -> "GET".equals(method);
            case "create" -> "POST".equals(method);
            case "update" -> "PUT".equals(method) || "PATCH".equals(method);
            case "remove" -> "DELETE".equals(method);
            case "toggleStatus" -> "POST".equals(method) || "PUT".equals(method);
            default -> false;
        };
        if (!allowed) {
            throw new SchemaValidationException(childPath(path, "method"), "操作 " + operation + " 不支持方法: " + method);
        }
    }

    /**
     * 校验页面文案对象（仅允许 create/update/remove/toggle 字符串）。
     *
     * @param node 文案对象
     * @param path 当前路径
     */
    private void validateMessages(JsonNode node, String path) {
        validateObjectKeys(node, MESSAGE_KEYS, path);
        for (String key : MESSAGE_KEYS) {
            validateOptionalString(node, key, path);
        }
    }

    /**
     * 拼接子路径。
     *
     * @param parent 父路径
     * @param field 字段名
     * @return 子路径
     */
    private String childPath(String parent, String field) {
        return (parent == null || parent.isEmpty()) ? field : parent + "." + field;
    }
}
