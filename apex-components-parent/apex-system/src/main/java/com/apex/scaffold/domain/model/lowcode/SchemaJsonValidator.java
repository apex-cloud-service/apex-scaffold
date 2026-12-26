package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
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
    private static final Set<String> FORM_SCHEMA_KEYS = Set.of("key", "title", "titleKey", "layout", "form");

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
            "dataSource",
            "titleKey",
            "layout");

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
            "customRender",
            "events",
            "optionsSource",
            "visibleWhen",
            "disabledWhen",
            "requiredWhen",
            "compute",
            "span",
            "labelKey",
            "titleKey",
            "placeholderKey",
            "messagesKey");

    /**
     * 规则正则字段名。
     */
    private static final String KEY_PATTERN = "pattern";

    /**
     * 数字控件类型。
     */
    private static final String CONTROL_NUMBER = "number";

    /**
     * 可空数字控件类型。
     */
    private static final String CONTROL_NULLABLE_NUMBER = "nullable-number";

    /**
     * 标签控件类型。
     */
    private static final String CONTROL_TAGS = "tags";

    /**
     * 开关控件类型。
     */
    private static final String CONTROL_SWITCH = "switch";

    /**
     * 字段规则对象字段白名单。
     */
    private static final Set<String> RULE_KEYS =
            Set.of("required", "message", "trigger", "min", "max", KEY_PATTERN, "validator");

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
            Set.of("key", "label", "type", "permission", "visibleWhen", "items", "labelOn", "labelOff", "action");

    /**
     * 行操作子项字段白名单。
     */
    private static final Set<String> ROW_ACTION_ITEM_KEYS = Set.of("key", "label", "divided");

    /**
     * 工具栏按钮字段白名单。
     */
    private static final Set<String> TOOLBAR_ACTION_KEYS =
            Set.of("key", "label", "type", "permission", "icon", "action");

    /**
     * 动作类型白名单。
     */
    private static final Set<String> ACTION_KINDS = Set.of("api", "navigate", "openForm", "startWorkflow", "message");

    /**
     * 动作对象字段白名单。
     */
    private static final Set<String> ACTION_KEYS = Set.of(
            "type",
            "permission",
            "confirm",
            "successMessage",
            "operation",
            "path",
            "formCode",
            "mode",
            "workflowCode",
            "level",
            "text");

    /**
     * 打开表单动作模式白名单。
     */
    private static final Set<String> OPEN_FORM_MODES = Set.of("create", "edit", "view");

    /**
     * 消息动作级别白名单。
     */
    private static final Set<String> MESSAGE_LEVELS = Set.of("info", "success", "warning", "error");

    /**
     * 字段事件名白名单。
     */
    private static final Set<String> EVENT_KEYS = Set.of("onChange", "onBlur");

    /**
     * 选项来源对象字段白名单。
     */
    private static final Set<String> OPTIONS_SOURCE_KEYS = Set.of("type", "dictCode", "api");

    /**
     * 选项来源类型白名单。
     */
    private static final Set<String> OPTIONS_SOURCE_TYPES = Set.of("static", "dict", "api");

    /**
     * 动作操作名模式（支持 custom:name）。
     */
    private static final Pattern ACTION_OPERATION_PATTERN =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(:[A-Za-z_][A-Za-z0-9_]*)?$");

    /**
     * 数据源编码模式。
     */
    private static final Pattern DATA_SOURCE_CODE_PATTERN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_:-]{0,99}$");

    /**
     * 响应结果路径模式（点分路径）。
     */
    private static final Pattern DATA_SOURCE_PATH_PATTERN =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*$");

    /**
     * 单个字段事件最大动作数。
     */
    private static final int MAX_ACTIONS_PER_EVENT = 20;

    /**
     * 数据源参数映射最大条目数。
     */
    private static final int MAX_PARAM_MAP_ENTRIES = 50;

    /**
     * 动作文案最大长度。
     */
    private static final int MAX_ACTION_TEXT_LENGTH = 200;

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
    private static final Set<String> DATA_SOURCE_KEYS = Set.of(
            "baseUrl",
            "code",
            "operations",
            "idField",
            "pageParam",
            "sizeParam",
            "resultPath",
            "totalPath",
            "paramMap");

    /**
     * 页面数据源操作白名单。
     */
    private static final Set<String> DATA_SOURCE_OPERATIONS =
            Set.of("list", "page", "create", "update", "remove", "toggleStatus");

    /**
     * 自定义数据源操作名模式（供动作编排扩展调用）。
     */
    private static final Pattern CUSTOM_OPERATION_PATTERN = Pattern.compile("^custom:[A-Za-z_][A-Za-z0-9_]*$");

    /**
     * 数据源操作对象字段白名单。
     */
    private static final Set<String> DATA_SOURCE_OPERATION_KEYS = Set.of("url", "method", "permission");

    /**
     * Schema JSON 最大字节数（256KB）。
     */
    private static final int MAX_SCHEMA_BYTES = 262144;

    /**
     * 表单字段/列/搜索项/操作/工具栏数组最大长度。
     */
    private static final int MAX_ARRAY_ITEMS = 200;

    /**
     * 选项数组每层最大长度。
     */
    private static final int MAX_OPTIONS_PER_LEVEL = 500;

    /**
     * 选项数组最大嵌套深度（根 options 为第 1 层）。
     */
    private static final int MAX_OPTION_DEPTH = 3;

    /**
     * 字段规则数组最大长度。
     */
    private static final int MAX_RULES = 200;

    /**
     * URL 占位符模式。
     */
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([^}]*)}");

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

    /** 字段事件键名 */
    private static final String KEY_EVENTS = "events";

    /** 字段选项来源键名 */
    private static final String KEY_OPTIONS_SOURCE = "optionsSource";

    /** 字典选项来源类型 */
    private static final String OPTIONS_TYPE_DICT = "dict";

    /** 接口选项来源类型 */
    private static final String OPTIONS_TYPE_API = "api";

    /** GET 方法名 */
    private static final String METHOD_GET = "GET";

    /** 方法键名 */
    private static final String KEY_METHOD = "method";

    /** 表单打开模式键名 */
    private static final String KEY_MODE = "mode";

    /** 消息级别键名 */
    private static final String KEY_LEVEL = "level";

    /** 站内路径分隔符 */
    private static final String PATH_SEPARATOR = "/";

    /** 查询参数映射键名 */
    private static final String KEY_PARAM_MAP = "paramMap";

    /** 栅格最大列跨度 */
    private static final int MAX_GRID_SPAN = 24;

    /** 表达式最大嵌套深度 */
    private static final int MAX_EXPR_DEPTH = 10;

    /** 表达式参数最大数量 */
    private static final int MAX_EXPR_ARGS = 20;

    /** 表达式值最大数组长度 */
    private static final int MAX_EXPR_VALUE_ARRAY = 100;

    /** 表达式字符串值最大长度 */
    private static final int MAX_EXPR_VALUE_LENGTH = 1000;

    /** Schema 单字符串字段最大长度 */
    private static final int MAX_SCHEMA_STRING_LENGTH = 20000;

    /** 表达式操作符白名单 */
    private static final Set<String> EXPR_OPS =
            Set.of("eq", "ne", "gt", "gte", "lt", "lte", "in", "contains", "and", "or", "not");

    /** 表达式函数白名单 */
    private static final Set<String> EXPR_FNS =
            Set.of("concat", "upper", "lower", "sum", "avg", "dateAdd", "formatDate");

    /** 表达式对象字段白名单 */
    private static final Set<String> EXPR_KEYS = Set.of("op", "left", "right", "args", "fn", "field", "value");

    /** 表达式操作数字段白名单 */
    private static final Set<String> OPERAND_KEYS = Set.of("field", "value");

    /** i18n 文案键正则 */
    private static final Pattern I18N_KEY_PATTERN = Pattern.compile("^[A-Za-z0-9_.:-]{1,100}$");

    /** 表达式字段引用正则 */
    private static final Pattern EXPR_FIELD_PATTERN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_.-]{0,99}$");

    /** 栅格跨度键名 */
    private static final String KEY_SPAN = "span";

    /** 布局键名 */
    private static final String KEY_LAYOUT = "layout";

    /** 布局列数键名 */
    private static final String KEY_COLUMNS = "columns";

    /** 布局最大列数 */
    private static final int MAX_LAYOUT_COLUMNS = 4;

    /** 表达式操作符键名 */
    private static final String KEY_OP = "op";

    /** 表达式函数键名 */
    private static final String KEY_FN = "fn";

    /** 表达式逻辑与 */
    private static final String OP_AND = "and";

    /** 表达式逻辑或 */
    private static final String OP_OR = "or";

    /** 表达式逻辑非 */
    private static final String OP_NOT = "not";

    /** 表达式左操作数键名 */
    private static final String KEY_LEFT = "left";

    /** 表达式右操作数键名 */
    private static final String KEY_RIGHT = "right";

    /** 表达式字段引用键名 */
    private static final String KEY_FIELD = "field";

    /** 表达式字面值键名 */
    private static final String KEY_VALUE = "value";

    /**
     * JSON 解析器。
     */
    private final ObjectMapper objectMapper;

    /**
     * 数据源安全策略配置。
     */
    private final LowCodeDataSourceProperties dataSourceProperties;

    /**
     * 创建校验器并注入解析器与数据源策略。
     *
     * @param objectMapper JSON 解析器
     * @param dataSourceProperties 数据源安全策略配置
     */
    public SchemaJsonValidator(ObjectMapper objectMapper, LowCodeDataSourceProperties dataSourceProperties) {
        this.objectMapper = objectMapper;
        this.dataSourceProperties = dataSourceProperties;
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
        validateOptionalI18nKey(root, "titleKey", "");
        validateOptionalLayout(root, "");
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
        validateOptionalI18nKey(root, "titleKey", "");
        validateOptionalLayout(root, "");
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
     * 提取页面 Schema 顶层 {@code formCode}。
     *
     * @param schemaJson 页面 Schema JSON 字符串
     * @return formCode；未配置或为空时返回 {@code null}
     * @throws SchemaValidationException 当 JSON 非法时抛出
     */
    public String extractFormCode(String schemaJson) {
        JsonNode root = parseObject(schemaJson);
        JsonNode formCode = root.get("formCode");
        if (formCode == null || formCode.isNull() || !formCode.isTextual()) {
            return null;
        }
        String value = formCode.asText().trim();
        return value.isEmpty() ? null : value;
    }

    /**
     * 校验数据源配置 JSON（供低代码数据源注册表保存/发布前校验使用）。
     *
     * @param dataSourceJson 数据源配置 JSON（含 baseUrl 与 operations）
     * @throws SchemaValidationException 当配置不合法时抛出
     */
    public void validateDataSourceConfig(String dataSourceJson) {
        JsonNode node = parseObject(dataSourceJson);
        validateDataSource(node, "dataSource");
    }

    /**
     * 提取页面 Schema 顶层数据源引用的注册表编码。
     *
     * @param schemaJson 页面 Schema JSON 字符串
     * @return 数据源编码；未引用注册表时返回 {@code null}
     * @throws SchemaValidationException 当 JSON 非法时抛出
     */
    public String extractDataSourceCode(String schemaJson) {
        JsonNode root = parseObject(schemaJson);
        JsonNode dataSource = root.get(KEY_DATA_SOURCE);
        if (dataSource == null || !dataSource.isObject()) {
            return null;
        }
        JsonNode code = dataSource.get("code");
        if (code == null || !code.isTextual()) {
            return null;
        }
        String value = code.asText().trim();
        return value.isEmpty() ? null : value;
    }

    /**
     * 提取 Schema 中全部字段的 {@code customRender} 物料键。
     *
     * @param schemaJson 表单或页面 Schema JSON 字符串
     * @return 去重后的物料键集合
     * @throws SchemaValidationException 当 JSON 非法时抛出
     */
    public Set<String> extractCustomRenderKeys(String schemaJson) {
        JsonNode root = parseObject(schemaJson);
        Set<String> keys = new java.util.LinkedHashSet<>();
        JsonNode form = root.get("form");
        if (form != null && form.isArray()) {
            for (JsonNode field : form) {
                JsonNode customRender = field.get("customRender");
                if (customRender != null
                        && customRender.isTextual()
                        && !customRender.asText().isBlank()) {
                    keys.add(customRender.asText().trim());
                }
            }
        }
        return keys;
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
        if (schemaJson.getBytes(StandardCharsets.UTF_8).length > MAX_SCHEMA_BYTES) {
            throw new SchemaValidationException("", "schema JSON 超过大小上限(262144 字节)");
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
        if (value.asText().length() > MAX_SCHEMA_STRING_LENGTH) {
            throw new SchemaValidationException(childPath(path, field), "字符串长度超过上限");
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
        if (value.asText().length() > MAX_SCHEMA_STRING_LENGTH) {
            throw new SchemaValidationException(childPath(path, field), "字符串长度超过上限");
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
        validateArraySize(array, path);
        Set<String> seenProps = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            String fieldPath = path + "[" + i + "]";
            validateFormField(array.get(i), fieldPath);
            JsonNode prop = array.get(i).get("prop");
            if (prop != null && prop.isTextual() && !seenProps.add(prop.asText())) {
                throw new SchemaValidationException(childPath(fieldPath, "prop"), "字段 prop 重复: " + prop.asText());
            }
        }
    }

    /**
     * 校验数组长度不超过上限。
     *
     * @param array 数组节点
     * @param path 当前路径
     */
    private void validateArraySize(JsonNode array, String path) {
        if (array.size() > MAX_ARRAY_ITEMS) {
            throw new SchemaValidationException(path, "数组长度不能超过 " + MAX_ARRAY_ITEMS);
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
            validateDefaultValue(node.get(KEY_DEFAULT_VALUE), childPath(path, KEY_DEFAULT_VALUE), control);
        }
        if (node.has(KEY_OPTIONS)) {
            validateOptions(node.get(KEY_OPTIONS), childPath(path, KEY_OPTIONS), 1);
        }
        if (node.has(KEY_RULES)) {
            JsonNode rules = node.get(KEY_RULES);
            if (!rules.isArray()) {
                throw new SchemaValidationException(childPath(path, KEY_RULES), "必须为数组");
            }
            if (rules.size() > MAX_RULES) {
                throw new SchemaValidationException(childPath(path, KEY_RULES), "规则数量不能超过 " + MAX_RULES);
            }
            for (int i = 0; i < rules.size(); i++) {
                validateRule(rules.get(i), childPath(path, KEY_RULES) + "[" + i + "]");
            }
        }
        validateOptionalNumberField(node, KEY_MIN, path);
        validateOptionalNumberField(node, KEY_MAX, path);
        validateMinMax(node, path);
        if (node.has(KEY_EVENTS)) {
            validateEvents(node.get(KEY_EVENTS), childPath(path, KEY_EVENTS));
        }
        if (node.has(KEY_OPTIONS_SOURCE)) {
            validateOptionsSource(node.get(KEY_OPTIONS_SOURCE), childPath(path, KEY_OPTIONS_SOURCE));
        }
        validateOptionalI18nKey(node, "labelKey", path);
        validateOptionalI18nKey(node, "titleKey", path);
        validateOptionalI18nKey(node, "placeholderKey", path);
        validateOptionalI18nKey(node, "messagesKey", path);
        if (node.has(KEY_SPAN)) {
            validateOptionalPositiveInt(node, KEY_SPAN, path);
            if (node.get(KEY_SPAN).asInt() > MAX_GRID_SPAN) {
                throw new SchemaValidationException(childPath(path, KEY_SPAN), "span 不能超过 " + MAX_GRID_SPAN);
            }
        }
        validateOptionalExpression(node, "visibleWhen", path);
        validateOptionalExpression(node, "disabledWhen", path);
        validateOptionalExpression(node, "requiredWhen", path);
        validateOptionalExpression(node, "compute", path);
    }

    /**
     * 校验字段事件配置（onChange/onBlur 动作数组）。
     *
     * @param node 事件对象
     * @param path 当前路径
     */
    private void validateEvents(JsonNode node, String path) {
        validateObjectKeys(node, EVENT_KEYS, path);
        Iterator<String> names = node.fieldNames();
        while (names.hasNext()) {
            String eventName = names.next();
            String eventPath = childPath(path, eventName);
            JsonNode actions = node.get(eventName);
            if (!actions.isArray()) {
                throw new SchemaValidationException(eventPath, "必须为数组");
            }
            if (actions.size() > MAX_ACTIONS_PER_EVENT) {
                throw new SchemaValidationException(eventPath, "动作数量不能超过 " + MAX_ACTIONS_PER_EVENT);
            }
            for (int i = 0; i < actions.size(); i++) {
                validateAction(actions.get(i), eventPath + "[" + i + "]");
            }
        }
    }

    /**
     * 校验字段选项来源配置（static/dict/api）。
     *
     * @param node 选项来源对象
     * @param path 当前路径
     */
    private void validateOptionsSource(JsonNode node, String path) {
        validateObjectKeys(node, OPTIONS_SOURCE_KEYS, path);
        validateRequiredString(node, "type", path);
        String type = node.get("type").asText();
        if (!OPTIONS_SOURCE_TYPES.contains(type)) {
            throw new SchemaValidationException(childPath(path, "type"), "不支持的选项来源类型: " + type);
        }
        validateOptionalString(node, "dictCode", path);
        if (OPTIONS_TYPE_DICT.equals(type)) {
            validateRequiredString(node, "dictCode", path);
        }
        if (OPTIONS_TYPE_API.equals(type)) {
            JsonNode api = node.get("api");
            String apiPath = childPath(path, "api");
            if (api == null || !api.isObject()) {
                throw new SchemaValidationException(apiPath, "api 选项来源必须配置 api 对象");
            }
            validateObjectKeys(api, DATA_SOURCE_OPERATION_KEYS, apiPath);
            validateRequiredString(api, "url", apiPath);
            validateSafeUrl(api.get("url").asText(), childPath(apiPath, "url"));
            validatePlaceholders(api.get("url").asText(), "id", childPath(apiPath, "url"));
            validateRequiredString(api, KEY_METHOD, apiPath);
            if (!METHOD_GET.equals(api.get(KEY_METHOD).asText())) {
                throw new SchemaValidationException(childPath(apiPath, "method"), "选项来源仅支持 GET 方法");
            }
            validateOptionalString(api, "permission", apiPath);
        }
    }

    /**
     * 校验动作对象（api/navigate/openForm/startWorkflow/message）。
     *
     * @param node 动作节点
     * @param path 当前路径
     */
    @SuppressWarnings("PMD.SwitchStatementRule")
    private void validateAction(JsonNode node, String path) {
        validateObjectKeys(node, ACTION_KEYS, path);
        validateRequiredString(node, "type", path);
        String type = node.get("type").asText();
        if (!ACTION_KINDS.contains(type)) {
            throw new SchemaValidationException(childPath(path, "type"), "不支持的动作类型: " + type);
        }
        validateOptionalString(node, "permission", path);
        validateOptionalString(node, "confirm", path);
        validateOptionalString(node, "successMessage", path);
        validateActionTextLength(node, "confirm", path);
        validateActionTextLength(node, "successMessage", path);
        switch (type) {
            case "api" -> {
                validateRequiredString(node, "operation", path);
                String operation = node.get("operation").asText();
                if (!ACTION_OPERATION_PATTERN.matcher(operation).matches()) {
                    throw new SchemaValidationException(childPath(path, "operation"), "操作名格式不合法: " + operation);
                }
            }
            case "navigate" -> {
                validateRequiredString(node, "path", path);
                validateInternalPath(node.get("path").asText(), childPath(path, "path"));
            }
            case "openForm" -> {
                validateRequiredString(node, "formCode", path);
                if (node.has(KEY_MODE) && !node.get(KEY_MODE).isNull()) {
                    validateEnumString(node.get(KEY_MODE), OPEN_FORM_MODES, childPath(path, KEY_MODE));
                }
            }
            case "startWorkflow" -> validateRequiredString(node, "workflowCode", path);
            case "message" -> {
                if (node.has(KEY_LEVEL) && !node.get(KEY_LEVEL).isNull()) {
                    validateEnumString(node.get(KEY_LEVEL), MESSAGE_LEVELS, childPath(path, KEY_LEVEL));
                }
                validateRequiredString(node, "text", path);
                validateActionTextLength(node, "text", path);
            }
            default -> throw new SchemaValidationException(childPath(path, "type"), "不支持的动作类型: " + type);
        }
    }

    /**
     * 校验动作文案长度上限。
     *
     * @param node 动作对象
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateActionTextLength(JsonNode node, String field, String path) {
        JsonNode value = node.get(field);
        if (value != null && value.isTextual() && value.asText().length() > MAX_ACTION_TEXT_LENGTH) {
            throw new SchemaValidationException(childPath(path, field), "长度不能超过 " + MAX_ACTION_TEXT_LENGTH);
        }
    }

    /**
     * 校验站内跳转路径：必须以 / 开头，禁止协议、协议相对地址、路径穿越与空白。
     *
     * @param value 路径
     * @param path 当前路径
     */
    private void validateInternalPath(String value, String path) {
        if (!value.startsWith(PATH_SEPARATOR)
                || value.startsWith(PATH_SEPARATOR + PATH_SEPARATOR)
                || value.contains("://")
                || value.contains("..")
                || value.contains("\\")
                || value.chars().anyMatch(Character::isWhitespace)
                || value.length() > 200) {
            throw new SchemaValidationException(path, "仅允许站内绝对路径（以 / 开头且不含 ..、协议或空白）");
        }
    }

    /**
     * 校验 min 不得大于 max。
     *
     * @param node 对象节点
     * @param path 当前路径
     */
    private void validateMinMax(JsonNode node, String path) {
        if (node.has(KEY_MIN)
                && node.has(KEY_MAX)
                && node.get(KEY_MIN).isNumber()
                && node.get(KEY_MAX).isNumber()
                && node.get(KEY_MIN).asDouble() > node.get(KEY_MAX).asDouble()) {
            throw new SchemaValidationException(childPath(path, KEY_MIN), "min 不能大于 max");
        }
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
    private void validateDefaultValue(JsonNode node, String path, String control) {
        if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                requireScalar(node.get(i), path + "[" + i + "]");
            }
        } else {
            requireScalar(node, path);
        }
        if (node.isNull()) {
            return;
        }
        if (CONTROL_NUMBER.equals(control) || CONTROL_NULLABLE_NUMBER.equals(control)) {
            if (!node.isNumber()) {
                throw new SchemaValidationException(path, "数字控件默认值必须为数字");
            }
            return;
        }
        if (CONTROL_TAGS.equals(control)) {
            if (!node.isArray()) {
                throw new SchemaValidationException(path, "tags 控件默认值必须为数组");
            }
            return;
        }
        if (CONTROL_SWITCH.equals(control) && !isScalar(node)) {
            throw new SchemaValidationException(path, "switch 控件默认值必须为布尔或标量");
        }
    }

    /**
     * 判断节点是否为标量（字符串、数字、布尔或 null）。
     *
     * @param node 节点
     * @return true 表示标量
     */
    private boolean isScalar(JsonNode node) {
        if (node == null) {
            return false;
        }
        return node.isTextual() || node.isNumber() || node.isBoolean() || node.isNull();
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
        if (!isScalar(node)) {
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
        validateOptionalString(node, KEY_PATTERN, path);
        if (node.has(KEY_PATTERN) && node.get(KEY_PATTERN).isTextual()) {
            try {
                Pattern.compile(node.get(KEY_PATTERN).asText());
            } catch (PatternSyntaxException e) {
                throw new SchemaValidationException(childPath(path, KEY_PATTERN), "正则表达式不合法: " + e.getDescription());
            }
        }
        if (node.has(KEY_TRIGGER) && !node.get(KEY_TRIGGER).isNull()) {
            validateEnumString(node.get(KEY_TRIGGER), RULE_TRIGGERS, childPath(path, KEY_TRIGGER));
        }
        if (node.has(KEY_VALIDATOR) && !node.get(KEY_VALIDATOR).isNull()) {
            validateEnumString(node.get(KEY_VALIDATOR), RULE_VALIDATORS, childPath(path, KEY_VALIDATOR));
        }
        validateOptionalNumberField(node, KEY_MIN, path);
        validateOptionalNumberField(node, KEY_MAX, path);
        validateMinMax(node, path);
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
    private void validateOptions(JsonNode array, String path, int depth) {
        if (array == null || !array.isArray()) {
            throw new SchemaValidationException(path, "必须为数组");
        }
        if (depth > MAX_OPTION_DEPTH) {
            throw new SchemaValidationException(path, "选项嵌套深度不能超过 " + MAX_OPTION_DEPTH + " 层");
        }
        if (array.size() > MAX_OPTIONS_PER_LEVEL) {
            throw new SchemaValidationException(path, "选项数量不能超过 " + MAX_OPTIONS_PER_LEVEL);
        }
        Set<String> seenValues = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            JsonNode option = array.get(i);
            String optionPath = path + "[" + i + "]";
            validateObjectKeys(option, OPTION_KEYS, optionPath);
            if (!option.has("value")) {
                throw new SchemaValidationException(childPath(optionPath, "value"), "必填字段缺失");
            }
            requireScalar(option.get("value"), childPath(optionPath, "value"));
            if (!seenValues.add(option.get("value").asText())) {
                throw new SchemaValidationException(
                        childPath(optionPath, "value"),
                        "选项 value 重复: " + option.get("value").asText());
            }
            validateRequiredString(option, "label", optionPath);
            if (option.has("children")) {
                validateOptions(option.get("children"), childPath(optionPath, "children"), depth + 1);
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
        validateArraySize(array, path);
        Set<String> seenProps = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            JsonNode node = array.get(i);
            String columnPath = path + "[" + i + "]";
            validateObjectKeys(node, COLUMN_KEYS, columnPath);
            validateRequiredString(node, "prop", columnPath);
            JsonNode prop = node.get("prop");
            if (prop != null && prop.isTextual() && !seenProps.add(prop.asText())) {
                throw new SchemaValidationException(childPath(columnPath, "prop"), "列 prop 重复: " + prop.asText());
            }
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
        validateArraySize(node, path);
        Set<String> seenProps = new HashSet<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            String itemPath = path + "[" + i + "]";
            validateObjectKeys(item, SEARCH_KEYS, itemPath);
            validateRequiredString(item, "prop", itemPath);
            JsonNode prop = item.get("prop");
            if (prop != null && prop.isTextual() && !seenProps.add(prop.asText())) {
                throw new SchemaValidationException(childPath(itemPath, "prop"), "搜索项 prop 重复: " + prop.asText());
            }
            validateRequiredString(item, "label", itemPath);
            validateRequiredString(item, "control", itemPath);
            String control = item.get("control").asText();
            if (!SEARCH_CONTROLS.contains(control)) {
                throw new SchemaValidationException(childPath(itemPath, "control"), "不支持的搜索控件类型: " + control);
            }
            validateOptionalString(item, "placeholder", itemPath);
            validateOptionalNumber(item, "width", itemPath);
            if (item.has("options")) {
                validateOptions(item.get("options"), childPath(itemPath, "options"), 1);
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
        validateArraySize(node, path);
        Set<String> seenKeys = new HashSet<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode action = node.get(i);
            String actionPath = path + "[" + i + "]";
            validateObjectKeys(action, ROW_ACTION_KEYS, actionPath);
            validateRequiredString(action, "key", actionPath);
            JsonNode key = action.get("key");
            if (key != null && key.isTextual() && !seenKeys.add(key.asText())) {
                throw new SchemaValidationException(childPath(actionPath, "key"), "行操作 key 重复: " + key.asText());
            }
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
            if (action.has("action")) {
                validateAction(action.get("action"), childPath(actionPath, "action"));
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
        validateArraySize(node, path);
        Set<String> seenKeys = new HashSet<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            String itemPath = path + "[" + i + "]";
            validateObjectKeys(item, ROW_ACTION_ITEM_KEYS, itemPath);
            validateRequiredString(item, "key", itemPath);
            JsonNode key = item.get("key");
            if (key != null && key.isTextual() && !seenKeys.add(key.asText())) {
                throw new SchemaValidationException(childPath(itemPath, "key"), "行操作子项 key 重复: " + key.asText());
            }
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
        validateArraySize(node, path);
        Set<String> seenKeys = new HashSet<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode action = node.get(i);
            String actionPath = path + "[" + i + "]";
            validateObjectKeys(action, TOOLBAR_ACTION_KEYS, actionPath);
            validateRequiredString(action, "key", actionPath);
            JsonNode key = action.get("key");
            if (key != null && key.isTextual() && !seenKeys.add(key.asText())) {
                throw new SchemaValidationException(childPath(actionPath, "key"), "工具栏 key 重复: " + key.asText());
            }
            validateRequiredString(action, "label", actionPath);
            validateOptionalString(action, "permission", actionPath);
            validateOptionalString(action, "icon", actionPath);
            if (action.has("type") && !action.get("type").isNull()) {
                validateEnumString(action.get("type"), ACTION_TYPES, childPath(actionPath, "type"));
            }
            if (action.has("action")) {
                validateAction(action.get("action"), childPath(actionPath, "action"));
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
        validateArraySize(node, path);
        Set<String> seenValues = new HashSet<>();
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
            if (!seenValues.add(value.asText())) {
                throw new SchemaValidationException(childPath(entryPath, "value"), "状态映射 value 重复: " + value.asText());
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
        boolean hasCode = node.has("code") && !node.get("code").isNull();
        boolean hasBase = node.has("baseUrl") && !node.get("baseUrl").isNull();
        if (hasCode) {
            validateRequiredString(node, "code", path);
            String code = node.get("code").asText();
            if (!DATA_SOURCE_CODE_PATTERN.matcher(code).matches()) {
                throw new SchemaValidationException(childPath(path, "code"), "数据源编码格式不合法: " + code);
            }
        } else if (!hasBase) {
            validateRequiredString(node, "baseUrl", path);
        }
        if (hasBase) {
            validateRequiredString(node, "baseUrl", path);
            validateSafeUrl(node.get("baseUrl").asText(), childPath(path, "baseUrl"));
        }
        validateOptionalParamName(node, "idField", path);
        validateOptionalParamName(node, "pageParam", path);
        validateOptionalParamName(node, "sizeParam", path);
        validateOptionalPath(node, "resultPath", path);
        validateOptionalPath(node, "totalPath", path);
        validateParamMap(node, path);
        String idField = node.has("idField") && node.get("idField").isTextual()
                ? node.get("idField").asText()
                : "id";
        if (hasBase) {
            validatePlaceholders(node.get("baseUrl").asText(), idField, childPath(path, "baseUrl"));
        }
        if (node.has(KEY_OPERATIONS)) {
            JsonNode operations = node.get(KEY_OPERATIONS);
            if (!operations.isObject()) {
                throw new SchemaValidationException(childPath(path, KEY_OPERATIONS), "必须为对象");
            }
            Iterator<String> names = operations.fieldNames();
            while (names.hasNext()) {
                String operation = names.next();
                String operationPath = childPath(path, KEY_OPERATIONS) + "." + operation;
                if (!DATA_SOURCE_OPERATIONS.contains(operation)
                        && !CUSTOM_OPERATION_PATTERN.matcher(operation).matches()) {
                    throw new SchemaValidationException(operationPath, "不支持的字段: " + operation);
                }
                JsonNode config = operations.get(operation);
                validateObjectKeys(config, DATA_SOURCE_OPERATION_KEYS, operationPath);
                validateRequiredString(config, "url", operationPath);
                validateSafeUrl(config.get("url").asText(), childPath(operationPath, "url"));
                validatePlaceholders(config.get("url").asText(), idField, childPath(operationPath, "url"));
                validateRequiredString(config, "method", operationPath);
                validateOptionalString(config, "permission", operationPath);
                validateOperationMethod(operation, config.get("method").asText(), operationPath);
            }
        }
    }

    /**
     * 校验 URL 占位符仅允许 {@code {id}} 或 {@code {<idField>}}。
     *
     * @param url URL 字符串
     * @param idField 数据源主键参数名
     * @param path 当前路径
     */
    private void validatePlaceholders(String url, String idField, String path) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(url);
        while (matcher.find()) {
            String name = matcher.group(1);
            if (!"id".equals(name) && !idField.equals(name)) {
                throw new SchemaValidationException(path, "不支持的 URL 占位符: {" + name + "}");
            }
        }
        long opens = url.chars().filter(c -> c == '{').count();
        long closes = url.chars().filter(c -> c == '}').count();
        if (opens != closes) {
            throw new SchemaValidationException(path, "URL 占位符格式不合法");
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
     * 校验可选响应结果路径字段（点分路径）。
     *
     * @param node 对象节点
     * @param field 字段名
     * @param path 当前路径
     */
    private void validateOptionalPath(JsonNode node, String field, String path) {
        if (!node.has(field) || node.get(field).isNull()) {
            return;
        }
        JsonNode value = node.get(field);
        if (!value.isTextual()
                || !DATA_SOURCE_PATH_PATTERN.matcher(value.asText()).matches()) {
            throw new SchemaValidationException(childPath(path, field), "必须为合法点分路径");
        }
    }

    /**
     * 校验数据源查询参数映射（字段名到接口参数名）。
     *
     * @param node 数据源对象
     * @param path 当前路径
     */
    private void validateParamMap(JsonNode node, String path) {
        if (!node.has(KEY_PARAM_MAP) || node.get(KEY_PARAM_MAP).isNull()) {
            return;
        }
        JsonNode paramMap = node.get(KEY_PARAM_MAP);
        String mapPath = childPath(path, KEY_PARAM_MAP);
        if (!paramMap.isObject()) {
            throw new SchemaValidationException(mapPath, "必须为对象");
        }
        if (paramMap.size() > MAX_PARAM_MAP_ENTRIES) {
            throw new SchemaValidationException(mapPath, "映射数量不能超过 " + MAX_PARAM_MAP_ENTRIES);
        }
        Iterator<Map.Entry<String, JsonNode>> entries = paramMap.fields();
        while (entries.hasNext()) {
            Map.Entry<String, JsonNode> entry = entries.next();
            if (!DATA_SOURCE_PARAM_NAME.matcher(entry.getKey()).matches()) {
                throw new SchemaValidationException(mapPath + "." + entry.getKey(), "字段名不合法");
            }
            JsonNode value = entry.getValue();
            if (value == null
                    || !value.isTextual()
                    || !DATA_SOURCE_PARAM_NAME.matcher(value.asText()).matches()) {
                throw new SchemaValidationException(mapPath + "." + entry.getKey(), "目标参数名不合法");
            }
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
        String lower = url.toLowerCase(Locale.ROOT);
        List<String> forbidden = dataSourceProperties.getForbiddenPrefixes();
        if (forbidden != null) {
            for (String prefix : forbidden) {
                if (prefix != null && !prefix.isBlank() && lower.contains(prefix.toLowerCase(Locale.ROOT))) {
                    throw new SchemaValidationException(path, "数据源地址禁止指向敏感路径: " + prefix);
                }
            }
        }
        List<String> allowedPrefixes = dataSourceProperties.getAllowedPrefixes();
        if (allowedPrefixes == null || allowedPrefixes.isEmpty()) {
            throw new SchemaValidationException(path, "数据源地址未配置允许前缀（fail-closed）");
        }
        boolean allowed = false;
        for (String prefix : allowedPrefixes) {
            if (prefix != null && !prefix.isBlank() && url.startsWith(prefix)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            throw new SchemaValidationException(path, "数据源地址不在允许前缀白名单内");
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
            default ->
                operation.startsWith("custom:")
                        && Set.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(method);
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
     * 校验可选的 i18n 文案键。
     *
     * @param node 父对象
     * @param field 字段名
     * @param path 父路径
     */
    private void validateOptionalI18nKey(JsonNode node, String field, String path) {
        if (!node.has(field) || node.get(field).isNull()) {
            return;
        }
        JsonNode value = node.get(field);
        if (!value.isTextual() || !I18N_KEY_PATTERN.matcher(value.asText()).matches()) {
            throw new SchemaValidationException(childPath(path, field), "i18n 文案键格式不合法");
        }
    }

    /**
     * 校验可选栅格布局配置。
     *
     * @param root 根节点
     * @param path 当前路径
     */
    private void validateOptionalLayout(JsonNode root, String path) {
        if (!root.has(KEY_LAYOUT) || root.get(KEY_LAYOUT).isNull()) {
            return;
        }
        JsonNode layout = root.get(KEY_LAYOUT);
        String layoutPath = childPath(path, KEY_LAYOUT);
        if (!layout.isObject()) {
            throw new SchemaValidationException(layoutPath, "layout 必须为对象");
        }
        validateObjectKeys(layout, Set.of(KEY_COLUMNS), layoutPath);
        if (layout.has(KEY_COLUMNS)) {
            JsonNode columns = layout.get(KEY_COLUMNS);
            if (!columns.isIntegralNumber() || columns.asInt() < 1 || columns.asInt() > MAX_LAYOUT_COLUMNS) {
                throw new SchemaValidationException(childPath(layoutPath, KEY_COLUMNS), "layout.columns 必须为 1-4 的整数");
            }
        }
    }

    /**
     * 校验可选表达式字段。
     *
     * @param node 父对象
     * @param field 字段名
     * @param path 父路径
     */
    private void validateOptionalExpression(JsonNode node, String field, String path) {
        if (!node.has(field) || node.get(field).isNull()) {
            return;
        }
        validateExpression(node.get(field), childPath(path, field), 1);
    }

    /**
     * 递归校验结构化表达式 AST。
     *
     * @param node 表达式节点
     * @param path 当前路径
     * @param depth 嵌套深度
     */
    private void validateExpression(JsonNode node, String path, int depth) {
        if (depth > MAX_EXPR_DEPTH) {
            throw new SchemaValidationException(path, "表达式嵌套深度不能超过 " + MAX_EXPR_DEPTH);
        }
        if (node == null || !node.isObject()) {
            throw new SchemaValidationException(path, "表达式必须为对象");
        }
        validateObjectKeys(node, EXPR_KEYS, path);
        if (node.has(KEY_OP)) {
            validateExpressionOperator(node, path, depth);
            return;
        }
        if (node.has(KEY_FN)) {
            validateExpressionFunction(node, path, depth);
            return;
        }
        throw new SchemaValidationException(path, "表达式缺少 op 或 fn");
    }

    private void validateExpressionOperator(JsonNode node, String path, int depth) {
        JsonNode opNode = node.get(KEY_OP);
        if (!opNode.isTextual() || !EXPR_OPS.contains(opNode.asText())) {
            throw new SchemaValidationException(childPath(path, KEY_OP), "不支持的表达式操作符");
        }
        String op = opNode.asText();
        if (OP_AND.equals(op) || OP_OR.equals(op)) {
            validateExpressionArgs(node, path, depth);
            return;
        }
        if (OP_NOT.equals(op)) {
            if (!node.has(KEY_LEFT)) {
                throw new SchemaValidationException(childPath(path, KEY_LEFT), "not 表达式缺少 left");
            }
            validateExpressionOrOperand(node.get(KEY_LEFT), childPath(path, KEY_LEFT), depth + 1);
            return;
        }
        if (!node.has(KEY_LEFT) || !node.has(KEY_RIGHT)) {
            throw new SchemaValidationException(path, "二元表达式必须同时包含 left 与 right");
        }
        validateExpressionOrOperand(node.get(KEY_LEFT), childPath(path, KEY_LEFT), depth + 1);
        validateExpressionOrOperand(node.get(KEY_RIGHT), childPath(path, KEY_RIGHT), depth + 1);
    }

    private void validateExpressionFunction(JsonNode node, String path, int depth) {
        JsonNode fnNode = node.get(KEY_FN);
        if (!fnNode.isTextual() || !EXPR_FNS.contains(fnNode.asText())) {
            throw new SchemaValidationException(childPath(path, KEY_FN), "不支持的表达式函数");
        }
        validateExpressionArgs(node, path, depth);
    }

    private void validateExpressionArgs(JsonNode node, String path, int depth) {
        JsonNode args = node.get("args");
        String argsPath = childPath(path, "args");
        if (args == null || !args.isArray() || args.isEmpty() || args.size() > MAX_EXPR_ARGS) {
            throw new SchemaValidationException(argsPath, "args 必须为 1-" + MAX_EXPR_ARGS + " 个元素的数组");
        }
        for (int i = 0; i < args.size(); i++) {
            validateExpressionOrOperand(args.get(i), argsPath + "[" + i + "]", depth + 1);
        }
    }

    private void validateExpressionOrOperand(JsonNode node, String path, int depth) {
        if (depth > MAX_EXPR_DEPTH) {
            throw new SchemaValidationException(path, "表达式嵌套深度不能超过 " + MAX_EXPR_DEPTH);
        }
        if (node == null || !node.isObject()) {
            throw new SchemaValidationException(path, "表达式操作数必须为对象");
        }
        if (node.has(KEY_OP)) {
            validateExpression(node, path, depth);
            return;
        }
        if (node.has(KEY_FN)) {
            validateExpressionFunction(node, path, depth);
            return;
        }
        validateObjectKeys(node, OPERAND_KEYS, path);
        if (node.has(KEY_FIELD)) {
            JsonNode field = node.get(KEY_FIELD);
            if (!field.isTextual()
                    || !EXPR_FIELD_PATTERN.matcher(field.asText()).matches()) {
                throw new SchemaValidationException(childPath(path, KEY_FIELD), "表达式字段引用不合法");
            }
            return;
        }
        if (node.has(KEY_VALUE)) {
            validateExpressionValue(node.get(KEY_VALUE), childPath(path, KEY_VALUE));
            return;
        }
        throw new SchemaValidationException(path, "表达式操作数缺少 field 或 value");
    }

    private void validateExpressionValue(JsonNode value, String path) {
        if (value.isArray()) {
            if (value.size() > MAX_EXPR_VALUE_ARRAY) {
                throw new SchemaValidationException(path, "表达式值数组长度不能超过 " + MAX_EXPR_VALUE_ARRAY);
            }
            for (int i = 0; i < value.size(); i++) {
                validateExpressionScalar(value.get(i), path + "[" + i + "]");
            }
            return;
        }
        validateExpressionScalar(value, path);
    }

    private void validateExpressionScalar(JsonNode value, String path) {
        if (value.isTextual() && value.asText().length() > MAX_EXPR_VALUE_LENGTH) {
            throw new SchemaValidationException(path, "表达式字符串值长度不能超过 " + MAX_EXPR_VALUE_LENGTH);
        }
        if (!value.isTextual() && !value.isNumber() && !value.isBoolean() && !value.isNull()) {
            throw new SchemaValidationException(path, "表达式值必须为标量");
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
