package com.apex.scaffold.generator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateExceptionHandler;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;

/**
 * 低代码导出包代码生成器（{@code --from-lowcode} 模式）。
 *
 * <p>读取低代码平台导出的数据模型/表单/页面包，为每个数据模型在输出根目录下
 * 生成独立目录 {@code <outputDir>/<modelCode>/}，包含 MySQL/PostgreSQL 成对
 * Flyway 迁移与 DDD 分层骨架（Entity/DTO/Repository/PO/Mapper/Handler/Router）。
 * 指定前端目录时，为每个页面生成占位页面与 schema JSON。</p>
 *
 * <p>默认 dry-run 只返回文件清单不写文件；{@code write=true} 时才落盘，且
 * 目标文件已存在时跳过不覆盖并记录冲突清单。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodePackage
 * @see LowCodeGenerationResult
 */
@Slf4j
public class LowCodePackageGenerator {

    /**
     * 生成代码的基础包名。
     */
    public static final String BASE_PACKAGE = "com.apex.scaffold";

    /**
     * 生成代码的作者标识。
     */
    public static final String AUTHOR = "Apex Team";

    private static final int DEFAULT_STRING_LENGTH = 255;

    private static final int DEFAULT_ENUM_LENGTH = 64;

    private static final int DEFAULT_DECIMAL_SCALE = 2;

    private static final int DECIMAL_PRECISION = 18;

    private static final String TYPE_ENUM = "enum";

    private static final String FLAG_TRUE = "true";

    private static final String FLAG_FALSE = "false";

    private static final String SQL_TRUE = "1";

    private static final String SQL_FALSE = "0";

    private static final Pattern MODEL_CODE_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]*$");

    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

    private static final Pattern PAGE_CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]+$");

    /** 关系类型：多对一。 */
    private static final String RELATION_TYPE_MANY_TO_ONE = "many-to-one";

    /** 关系类型：一对多。 */
    private static final String RELATION_TYPE_ONE_TO_MANY = "one-to-many";

    /** 支持的关系类型集合。 */
    private static final Set<String> SUPPORTED_RELATION_TYPES =
            Set.of(RELATION_TYPE_MANY_TO_ONE, RELATION_TYPE_ONE_TO_MANY);

    private static final Set<String> SUPPORTED_TYPES =
            Set.of("string", "text", "number", "decimal", "boolean", "date", "datetime", "json", "enum");

    private static final Set<String> RESERVED_COLUMNS =
            Set.of("id", "tenant_id", "version", "deleted", "create_time", "update_time");

    private static final Set<String> JAVA_KEYWORDS = Set.of(
            "abstract",
            "assert",
            "boolean",
            "break",
            "byte",
            "case",
            "catch",
            "char",
            "class",
            "const",
            "continue",
            "default",
            "do",
            "double",
            "else",
            "enum",
            "extends",
            "final",
            "finally",
            "float",
            "for",
            "goto",
            "if",
            "implements",
            "import",
            "instanceof",
            "int",
            "interface",
            "long",
            "native",
            "new",
            "package",
            "private",
            "protected",
            "public",
            "return",
            "short",
            "static",
            "strictfp",
            "super",
            "switch",
            "synchronized",
            "this",
            "throw",
            "throws",
            "transient",
            "try",
            "void",
            "volatile",
            "while",
            "true",
            "false",
            "null");

    private final Configuration freemarker;

    private final ObjectMapper objectMapper;

    /**
     * 构造低代码代码生成器。
     *
     * @throws IOException 当模板目录加载失败时抛出
     */
    public LowCodePackageGenerator() throws IOException {
        this.freemarker = new Configuration(Configuration.VERSION_2_3_33);
        this.freemarker.setClassLoaderForTemplateLoading(getClass().getClassLoader(), "templates");
        this.freemarker.setDefaultEncoding(StandardCharsets.UTF_8.name());
        this.freemarker.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        this.freemarker.setLogTemplateExceptions(false);
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 依据低代码导出包生成后端代码（dry-run，不写文件、不生成前端）。
     *
     * @param pkg 低代码导出包
     * @param outputRoot 后端输出根目录
     * @param baseMigrationVersion 迁移基础版本号（多个模型依次递增）
     * @return 生成结果（含文件清单与冲突清单）
     * @throws IOException 当模板渲染失败时抛出
     */
    public LowCodeGenerationResult generate(LowCodePackage pkg, Path outputRoot, int baseMigrationVersion)
            throws IOException {
        return generate(pkg, outputRoot, baseMigrationVersion, null, false);
    }

    /**
     * 依据低代码导出包生成后端与可选前端代码。
     *
     * @param pkg 低代码导出包
     * @param outputRoot 后端输出根目录（每个模型生成 {@code <outputRoot>/<modelCode>/}）
     * @param baseMigrationVersion 迁移基础版本号（多个模型依次递增）
     * @param frontendRoot 前端工程根目录；为空时不生成前端文件
     * @param write true 落盘；false 仅 dry-run 返回文件清单
     * @return 生成结果（含计划文件、实际写入文件与冲突跳过清单）
     * @throws IOException 当模板渲染或文件写入失败时抛出
     */
    public LowCodeGenerationResult generate(
            LowCodePackage pkg, Path outputRoot, int baseMigrationVersion, Path frontendRoot, boolean write)
            throws IOException {
        if (outputRoot == null) {
            throw new IllegalArgumentException("输出目录不能为空");
        }
        validatePackage(pkg);
        if (baseMigrationVersion < 1) {
            throw new IllegalArgumentException("迁移版本号必须大于 0: " + baseMigrationVersion);
        }
        Path normalizedOutput = outputRoot.toAbsolutePath().normalize();
        Path normalizedFrontend =
                frontendRoot == null ? null : frontendRoot.toAbsolutePath().normalize();

        List<RenderedFile> rendered = new ArrayList<>();
        int version = baseMigrationVersion;
        List<LowCodeModel> models = pkg.getModels() == null ? List.of() : pkg.getModels();
        Map<String, LowCodeModel> modelIndex = new HashMap<>(16);
        for (LowCodeModel model : models) {
            modelIndex.put(model.getCode().trim(), model);
        }
        for (LowCodeModel model : models) {
            rendered.addAll(renderModel(model, normalizedOutput, version, modelIndex));
            version++;
        }
        if (normalizedFrontend != null) {
            List<LowCodePage> pages = pkg.getPages() == null ? List.of() : pkg.getPages();
            rendered.addAll(renderPages(pages, normalizedFrontend));
            List<LowCodeForm> forms = pkg.getForms() == null ? List.of() : pkg.getForms();
            rendered.addAll(renderForms(forms, normalizedFrontend));
        }
        return writeRendered(rendered, write);
    }

    private void validatePackage(LowCodePackage pkg) {
        if (pkg == null) {
            throw new IllegalArgumentException("低代码导出包不能为空");
        }
        List<LowCodeModel> models = pkg.getModels() == null ? List.of() : pkg.getModels();
        List<LowCodeForm> forms = pkg.getForms() == null ? List.of() : pkg.getForms();
        List<LowCodePage> pages = pkg.getPages() == null ? List.of() : pkg.getPages();
        if (models.isEmpty() && forms.isEmpty() && pages.isEmpty()) {
            throw new IllegalArgumentException("低代码导出包不能为空，至少需要 models/forms/pages 之一");
        }
        Set<String> modelCodes = new HashSet<>();
        Set<String> tableNames = new HashSet<>();
        for (LowCodeModel model : models) {
            validateModel(model, modelCodes, tableNames);
        }
        Set<String> pageCodes = new HashSet<>();
        for (LowCodePage page : pages) {
            validatePage(page, pageCodes);
        }
        Set<String> formCodes = new HashSet<>();
        for (LowCodeForm form : forms) {
            validateForm(form, formCodes);
        }
    }

    private static void validateForm(LowCodeForm form, Set<String> formCodes) {
        if (form == null) {
            throw new IllegalArgumentException("表单定义不能为空");
        }
        String code = form.getCode();
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("表单 code 不能为空");
        }
        String trimmedCode = code.trim();
        if (!PAGE_CODE_PATTERN.matcher(trimmedCode).matches()) {
            throw new IllegalArgumentException("表单 code 非法: " + trimmedCode);
        }
        if (!formCodes.add(trimmedCode)) {
            throw new IllegalArgumentException("表单 code 重复: " + trimmedCode);
        }
    }

    private void validateModel(LowCodeModel model, Set<String> modelCodes, Set<String> tableNames) {
        if (model == null) {
            throw new IllegalArgumentException("模型定义不能为空");
        }
        String code = model.getCode();
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("模型 code 不能为空");
        }
        String trimmedCode = code.trim();
        if (!MODEL_CODE_PATTERN.matcher(trimmedCode).matches()) {
            throw new IllegalArgumentException("模型 code 非法: " + trimmedCode);
        }
        if (JAVA_KEYWORDS.contains(trimmedCode)) {
            throw new IllegalArgumentException("模型 code 不能为 Java 保留字: " + trimmedCode);
        }
        if (!modelCodes.add(trimmedCode)) {
            throw new IllegalArgumentException("模型 code 重复: " + trimmedCode);
        }
        String tableName = resolveTableName(model, trimmedCode);
        if (!IDENTIFIER_PATTERN.matcher(tableName).matches()) {
            throw new IllegalArgumentException("物理表名非法: " + tableName);
        }
        if (!tableNames.add(tableName)) {
            throw new IllegalArgumentException("物理表名重复: " + tableName);
        }
        List<LowCodeField> fields = model.getFields();
        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException("模型 " + trimmedCode + " 的 fields 不能为空");
        }
        Set<String> fieldCodes = new HashSet<>();
        for (LowCodeField field : fields) {
            validateField(trimmedCode, field, fieldCodes);
        }
        if (model.getRelations() != null) {
            for (LowCodeRelation relation : model.getRelations()) {
                validateRelation(trimmedCode, relation);
            }
        }
    }

    private static void validateRelation(String modelCode, LowCodeRelation relation) {
        if (relation == null) {
            throw new IllegalArgumentException("模型 " + modelCode + " 存在空关系定义");
        }
        String fieldCode = relation.getFieldCode();
        if (fieldCode == null || !IDENTIFIER_PATTERN.matcher(fieldCode.trim()).matches()) {
            throw new IllegalArgumentException("模型 " + modelCode + " 关系字段编码非法: " + fieldCode);
        }
        String target = relation.getTargetModelCode();
        if (target == null || !IDENTIFIER_PATTERN.matcher(target.trim()).matches()) {
            throw new IllegalArgumentException("模型 " + modelCode + " 目标模型编码非法: " + target);
        }
        String type = relation.getRelationType();
        if (type == null || !SUPPORTED_RELATION_TYPES.contains(type)) {
            throw new IllegalArgumentException("模型 " + modelCode + " 关系类型非法: " + type);
        }
        if (relation.getTargetTable() != null
                && !relation.getTargetTable().isBlank()
                && !IDENTIFIER_PATTERN.matcher(relation.getTargetTable().trim()).matches()) {
            throw new IllegalArgumentException("模型 " + modelCode + " 关系目标表名非法: " + relation.getTargetTable());
        }
        if (relation.getTargetDisplayField() != null
                && !relation.getTargetDisplayField().isBlank()
                && !IDENTIFIER_PATTERN
                        .matcher(relation.getTargetDisplayField().trim())
                        .matches()) {
            throw new IllegalArgumentException("模型 " + modelCode + " 关系目标展示字段非法: " + relation.getTargetDisplayField());
        }
    }

    private void validateField(String modelCode, LowCodeField field, Set<String> fieldCodes) {
        if (field == null) {
            throw new IllegalArgumentException("模型 " + modelCode + " 存在空字段定义");
        }
        String fieldCode = field.getFieldCode();
        if (fieldCode == null || fieldCode.isBlank()) {
            throw new IllegalArgumentException("模型 " + modelCode + " 的字段编码不能为空");
        }
        String trimmedField = fieldCode.trim();
        if (!IDENTIFIER_PATTERN.matcher(trimmedField).matches()) {
            throw new IllegalArgumentException("字段编码非法: " + trimmedField);
        }
        if (RESERVED_COLUMNS.contains(trimmedField.toLowerCase())) {
            throw new IllegalArgumentException("字段编码与系统字段冲突: " + trimmedField);
        }
        if (!fieldCodes.add(trimmedField)) {
            throw new IllegalArgumentException("模型 " + modelCode + " 字段编码重复: " + trimmedField);
        }
        String type = field.getType();
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("字段 " + trimmedField + " 的 type 不能为空");
        }
        if (!SUPPORTED_TYPES.contains(type.trim().toLowerCase())) {
            throw new IllegalArgumentException("不支持的字段类型: " + type);
        }
        String javaName = toCamelCase(trimmedField);
        if (javaName.isEmpty() || JAVA_KEYWORDS.contains(javaName)) {
            throw new IllegalArgumentException("字段编码无法映射为合法 Java 名称: " + trimmedField);
        }
    }

    private static void validatePage(LowCodePage page, Set<String> pageCodes) {
        if (page == null) {
            throw new IllegalArgumentException("页面定义不能为空");
        }
        String code = page.getCode();
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("页面 code 不能为空");
        }
        String trimmedCode = code.trim();
        if (!PAGE_CODE_PATTERN.matcher(trimmedCode).matches()) {
            throw new IllegalArgumentException("页面 code 非法: " + trimmedCode);
        }
        if (!pageCodes.add(trimmedCode)) {
            throw new IllegalArgumentException("页面 code 重复: " + trimmedCode);
        }
    }

    private static String resolveTableName(LowCodeModel model, String modelCode) {
        String physicalTable = model.getPhysicalTable();
        if (physicalTable != null && !physicalTable.isBlank()) {
            return physicalTable.trim();
        }
        return "lc_" + modelCode.toLowerCase().replaceAll("[^a-z0-9_]", "_");
    }

    private List<RenderedFile> renderModel(
            LowCodeModel model, Path outputRoot, int migrationVersion, Map<String, LowCodeModel> modelIndex)
            throws IOException {
        String modelCode = model.getCode().trim();
        String entityName = toPascalCase(modelCode);
        String entityVar = lowerFirst(entityName);
        String displayName = sanitizeText(model.getName(), modelCode);
        String tableName = resolveTableName(model, modelCode);
        Map<String, Object> templateModel = buildTemplateModel(
                model, modelCode, entityName, entityVar, displayName, tableName, migrationVersion, modelIndex);
        return collectModelFiles(templateModel, outputRoot, modelCode, entityName, tableName, migrationVersion);
    }

    private Map<String, Object> buildTemplateModel(
            LowCodeModel model,
            String modelCode,
            String entityName,
            String entityVar,
            String displayName,
            String tableName,
            int migrationVersion,
            Map<String, LowCodeModel> modelIndex) {
        List<LowCodeField> sortedFields = new ArrayList<>(model.getFields());
        sortedFields.sort(
                Comparator.comparingInt(field -> field.getSort() == null ? Integer.MAX_VALUE : field.getSort()));
        List<Map<String, Object>> fieldModels = new ArrayList<>();
        List<Map<String, Object>> indexedFields = new ArrayList<>();
        boolean hasBigDecimal = false;
        boolean hasLocalDate = false;
        for (LowCodeField field : sortedFields) {
            Map<String, Object> fieldModel = toFieldModel(field);
            fieldModels.add(fieldModel);
            if (Boolean.TRUE.equals(fieldModel.get("indexed"))) {
                indexedFields.add(fieldModel);
            }
            String javaType = (String) fieldModel.get("javaType");
            hasBigDecimal |= "BigDecimal".equals(javaType);
            hasLocalDate |= "LocalDate".equals(javaType);
        }
        Map<String, Object> templateModel = new HashMap<>(16);
        templateModel.put("modelCode", modelCode);
        templateModel.put("entityName", entityName);
        templateModel.put("entityVar", entityVar);
        templateModel.put("name", displayName);
        templateModel.put("javaNameLiteral", escapeJava(displayName));
        templateModel.put("sqlName", escapeSql(displayName));
        templateModel.put("tableName", tableName);
        templateModel.put("migrationVersion", migrationVersion);
        templateModel.put("fields", fieldModels);
        templateModel.put("indexedFields", indexedFields);
        templateModel.put("hasBigDecimal", hasBigDecimal);
        templateModel.put("hasLocalDate", hasLocalDate);
        templateModel.put("author", AUTHOR);
        addRelationModels(templateModel, model, tableName, modelIndex);
        return templateModel;
    }

    private void addRelationModels(
            Map<String, Object> templateModel,
            LowCodeModel model,
            String tableName,
            Map<String, LowCodeModel> modelIndex) {
        List<Map<String, Object>> relationModels = new ArrayList<>();
        List<String> joinSelects = new ArrayList<>();
        List<String> joinClauses = new ArrayList<>();
        List<LowCodeRelation> relations = model.getRelations() == null ? List.of() : model.getRelations();
        boolean hasCollectionRelations = false;
        boolean hasExternalCollectionRelations = false;
        for (LowCodeRelation relation : relations) {
            String fieldCode = relation.getFieldCode().trim();
            String targetCode = relation.getTargetModelCode().trim();
            String type = relation.getRelationType().trim();
            LowCodeModel target = modelIndex.get(targetCode);
            boolean manyToOne = RELATION_TYPE_MANY_TO_ONE.equals(type);
            boolean oneToMany = RELATION_TYPE_ONE_TO_MANY.equals(type);
            boolean targetInPackage = target != null;
            String targetTable = resolveRelationTargetTable(relation, target, targetCode);
            String targetDisplay = resolveRelationDisplayField(relation, target);
            String targetEntityName = toPascalCase(targetCode);
            String camelField = toCamelCase(fieldCode);
            Map<String, Object> item = new HashMap<>(16);
            item.put("fieldCode", fieldCode);
            item.put("refName", camelField + "Ref");
            item.put("listName", camelField + "List");
            item.put("methodName", toPascalCase(fieldCode) + "List");
            item.put("targetModelCode", targetCode);
            item.put("relationType", type);
            item.put("targetTable", targetTable);
            item.put("targetDisplayField", targetDisplay);
            item.put("joinable", manyToOne);
            item.put("collection", oneToMany);
            item.put("targetInPackage", targetInPackage);
            item.put("targetEntityName", targetEntityName);
            item.put(
                    "targetEntityFqn",
                    "com.apex.scaffold." + targetCode + ".domain.model." + targetEntityName + "Entity");
            item.put(
                    "targetDtoFqn", "com.apex.scaffold." + targetCode + ".application.dto." + targetEntityName + "DTO");
            item.put(
                    "targetPoFqn",
                    "com.apex.scaffold." + targetCode + ".infrastructure.persistence.po." + targetEntityName + "PO");
            item.put("collectionSql", "SELECT r.* FROM " + targetTable + " r WHERE r." + fieldCode + " = #{id}");
            relationModels.add(item);
            if (manyToOne) {
                joinSelects.add("r." + targetDisplay + " AS " + fieldCode + "_ref");
                joinClauses.add("LEFT JOIN " + targetTable + " r ON t." + fieldCode + " = r.id");
            }
            if (oneToMany) {
                hasCollectionRelations = true;
                if (!targetInPackage) {
                    hasExternalCollectionRelations = true;
                }
            }
        }
        String selectSql = "SELECT t.*";
        if (!joinSelects.isEmpty()) {
            selectSql += ", " + String.join(", ", joinSelects);
        }
        selectSql += " FROM " + tableName + " t";
        if (!joinClauses.isEmpty()) {
            selectSql += " " + String.join(" ", joinClauses);
        }
        selectSql += " WHERE t.id = #{id}";
        templateModel.put("relations", relationModels);
        templateModel.put("hasJoinRelations", !joinSelects.isEmpty());
        templateModel.put("hasCollectionRelations", hasCollectionRelations);
        templateModel.put("hasExternalCollectionRelations", hasExternalCollectionRelations);
        templateModel.put("relationSelectSql", selectSql);
    }

    private static String resolveRelationTargetTable(LowCodeRelation relation, LowCodeModel target, String targetCode) {
        if (relation.getTargetTable() != null && !relation.getTargetTable().isBlank()) {
            return relation.getTargetTable().trim();
        }
        if (target != null) {
            return resolveTableName(target, targetCode);
        }
        return "lc_" + targetCode.toLowerCase().replaceAll("[^a-z0-9_]", "_");
    }

    private static String resolveRelationDisplayField(LowCodeRelation relation, LowCodeModel target) {
        if (relation.getTargetDisplayField() != null
                && !relation.getTargetDisplayField().isBlank()) {
            return relation.getTargetDisplayField().trim();
        }
        if (target != null) {
            return resolveDisplayColumn(target);
        }
        return "name";
    }

    private static String resolveDisplayColumn(LowCodeModel target) {
        if (target.getFields() != null) {
            for (LowCodeField field : target.getFields()) {
                if (field != null && "string".equalsIgnoreCase(field.getType())) {
                    return field.getFieldCode().trim();
                }
            }
        }
        return "id";
    }

    private List<RenderedFile> collectModelFiles(
            Map<String, Object> templateModel,
            Path outputRoot,
            String modelCode,
            String entityName,
            String tableName,
            int migrationVersion)
            throws IOException {
        String modelPrefix = modelCode + "/";
        Path modelRoot = outputRoot.resolve(modelCode).normalize();
        String javaBase = "src/main/java/" + BASE_PACKAGE.replace('.', '/') + "/" + modelCode;
        String migrationBase = "src/main/resources/db/migration";
        List<RenderedFile> files = new ArrayList<>();
        files.add(renderModelFile(
                "lowcodeEntity.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                javaBase + "/domain/model/" + entityName + "Entity.java"));
        files.add(renderModelFile(
                "lowcodeDto.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                javaBase + "/application/dto/" + entityName + "DTO.java"));
        files.add(renderModelFile(
                "lowcodeRepository.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                javaBase + "/domain/repository/" + entityName + "Repository.java"));
        files.add(renderModelFile(
                "lowcodePo.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                javaBase + "/infrastructure/persistence/po/" + entityName + "PO.java"));
        files.add(renderModelFile(
                "lowcodeMapper.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                javaBase + "/infrastructure/persistence/mapper/" + entityName + "Mapper.java"));
        files.add(renderModelFile(
                "lowcodeHandler.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                javaBase + "/interfaces/handler/" + entityName + "Handler.java"));
        files.add(renderModelFile(
                "lowcodeRouter.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                javaBase + "/interfaces/router/" + entityName + "Router.java"));
        files.add(renderModelFile(
                "lowcodeMigrationMysql.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                migrationBase + "/mysql/V" + migrationVersion + "__create_" + tableName + ".sql"));
        files.add(renderModelFile(
                "lowcodeMigrationPostgresql.ftl",
                templateModel,
                modelRoot,
                modelPrefix,
                migrationBase + "/postgresql/V" + migrationVersion + "__create_" + tableName + ".sql"));
        return files;
    }

    private Map<String, Object> toFieldModel(LowCodeField field) {
        String columnName = field.getFieldCode().trim();
        String type = field.getType().trim().toLowerCase();
        String javaName = toCamelCase(columnName);
        String javaType = switch (type) {
            case "string", "text", "json", "enum" -> "String";
            case "number" -> "Long";
            case "decimal" -> "BigDecimal";
            case "boolean" -> "Boolean";
            case "date" -> "LocalDate";
            case "datetime" -> "LocalDateTime";
            default -> throw new IllegalArgumentException("不支持的字段类型: " + field.getType());
        };
        int length = resolveLength(field, type);
        int scale = resolveScale(field);
        String mysqlType = switch (type) {
            case "string", "enum" -> "VARCHAR(" + length + ")";
            case "text" -> "TEXT";
            case "number" -> "BIGINT";
            case "decimal" -> "DECIMAL(" + DECIMAL_PRECISION + "," + scale + ")";
            case "boolean" -> "TINYINT(1)";
            case "date" -> "DATE";
            case "datetime" -> "DATETIME";
            case "json" -> "JSON";
            default -> throw new IllegalArgumentException("不支持的字段类型: " + field.getType());
        };
        String pgType = switch (type) {
            case "string", "enum" -> "VARCHAR(" + length + ")";
            case "text" -> "TEXT";
            case "number" -> "BIGINT";
            case "decimal" -> "DECIMAL(" + DECIMAL_PRECISION + "," + scale + ")";
            case "boolean" -> "SMALLINT";
            case "date" -> "DATE";
            case "datetime" -> "TIMESTAMP";
            case "json" -> "JSONB";
            default -> throw new IllegalArgumentException("不支持的字段类型: " + field.getType());
        };
        boolean notNull = Boolean.FALSE.equals(field.getNullable());
        String label = sanitizeText(field.getLabel(), columnName);
        String defaultClause = defaultClause(field, type);
        Map<String, Object> item = new HashMap<>(16);
        item.put("columnName", columnName);
        item.put("javaName", javaName);
        item.put("javaType", javaType);
        item.put("mysqlType", mysqlType);
        item.put("pgType", pgType);
        item.put("label", label);
        item.put("javaLabelLiteral", escapeJava(label));
        item.put("sqlLabel", escapeSql(label));
        item.put("notNull", notNull);
        item.put("defaultClause", defaultClause);
        item.put("defaultClauseMysql", defaultClause);
        item.put("defaultClausePg", defaultClause);
        item.put("indexed", Boolean.TRUE.equals(field.getIndexed()));
        return item;
    }

    private static int resolveLength(LowCodeField field, String type) {
        Integer length = field.getLength();
        if (length != null && length > 0) {
            return length;
        }
        if (TYPE_ENUM.equals(type)) {
            return DEFAULT_ENUM_LENGTH;
        }
        return DEFAULT_STRING_LENGTH;
    }

    private static int resolveScale(LowCodeField field) {
        Integer precision = field.getPrecision();
        if (precision == null || precision < 0) {
            return DEFAULT_DECIMAL_SCALE;
        }
        return Math.min(precision, DECIMAL_PRECISION);
    }

    private static String defaultClause(LowCodeField field, String type) {
        String raw = field.getDefaultValue();
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String value = raw.trim();
        switch (type) {
            case "number":
                return value.matches("-?\\d+") ? "DEFAULT " + value : "";
            case "decimal":
                return value.matches("-?\\d+(\\.\\d+)?") ? "DEFAULT " + value : "";
            case "boolean":
                String lower = value.toLowerCase();
                if (FLAG_TRUE.equals(lower) || SQL_TRUE.equals(lower)) {
                    return "DEFAULT " + SQL_TRUE;
                }
                if (FLAG_FALSE.equals(lower) || SQL_FALSE.equals(lower)) {
                    return "DEFAULT " + SQL_FALSE;
                }
                return "";
            case "text":
            case "json":
                return "";
            default:
                return "DEFAULT '" + escapeSql(value) + "'";
        }
    }

    private List<RenderedFile> renderPages(List<LowCodePage> pages, Path frontendRoot) throws IOException {
        List<RenderedFile> files = new ArrayList<>();
        for (LowCodePage page : pages) {
            String pageCode = page.getCode().trim();
            String pageName = sanitizeText(page.getName(), pageCode);
            String routePath = sanitizeText(page.getRoutePath(), "/lowcode/" + pageCode);
            Map<String, Object> model = new HashMap<>(16);
            model.put("pageCode", pageCode);
            model.put("name", pageName);
            model.put("htmlName", escapeHtml(pageName));
            model.put("routePath", escapeHtml(routePath));
            String base = "src/views/lowcode/generated/" + pageCode;
            Path pageDir = frontendRoot.resolve(base).normalize();
            files.add(renderTemplate(
                    "lowcodeFrontendIndex.ftl", model, pageDir.resolve("index.vue"), base + "/index.vue", true));
            String schemaContent = normalizeSchemaJson(page.getSchemaJson(), pageCode);
            files.add(new RenderedFile(pageDir.resolve("schema.json"), base + "/schema.json", schemaContent, true));
        }
        return files;
    }

    private List<RenderedFile> renderForms(List<LowCodeForm> forms, Path frontendRoot) throws IOException {
        List<RenderedFile> files = new ArrayList<>();
        for (LowCodeForm form : forms) {
            String formCode = form.getCode().trim();
            String formName = sanitizeText(form.getName(), formCode);
            Map<String, Object> model = new HashMap<>(16);
            model.put("formCode", formCode);
            model.put("name", formName);
            model.put("htmlName", escapeHtml(formName));
            String base = "src/views/lowcode/generated/" + formCode;
            Path formDir = frontendRoot.resolve(base).normalize();
            files.add(renderTemplate(
                    "lowcodeFrontendForm.ftl", model, formDir.resolve("Form.vue"), base + "/Form.vue", true));
            String schemaContent = normalizeSchemaJson(form.getSchemaJson(), formCode);
            files.add(new RenderedFile(formDir.resolve("schema.json"), base + "/schema.json", schemaContent, true));
        }
        return files;
    }

    private String normalizeSchemaJson(String schemaJson, String pageCode) {
        if (schemaJson == null || schemaJson.isBlank()) {
            return "{}\n";
        }
        try {
            JsonNode node = objectMapper.readTree(schemaJson);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node) + "\n";
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("页面 " + pageCode + " 的 schemaJson 不是合法 JSON", e);
        }
    }

    private RenderedFile renderModelFile(
            String templateName, Map<String, Object> model, Path modelRoot, String modelPrefix, String relativePath)
            throws IOException {
        Path target = modelRoot.resolve(relativePath).normalize();
        return renderTemplate(templateName, model, target, modelPrefix + relativePath, false);
    }

    private RenderedFile renderTemplate(
            String templateName, Map<String, Object> model, Path target, String displayPath, boolean frontend)
            throws IOException {
        return new RenderedFile(target, displayPath, render(templateName, model), frontend);
    }

    private LowCodeGenerationResult writeRendered(List<RenderedFile> rendered, boolean write) throws IOException {
        List<String> backendFiles = new ArrayList<>();
        List<String> frontendFiles = new ArrayList<>();
        List<String> writtenFiles = new ArrayList<>();
        List<String> conflicts = new ArrayList<>();
        for (RenderedFile file : rendered) {
            if (file.frontend()) {
                frontendFiles.add(file.displayPath());
            } else {
                backendFiles.add(file.displayPath());
            }
            if (Files.exists(file.target())) {
                conflicts.add(file.displayPath());
                log.warn("目标文件已存在，跳过不覆盖: {}", file.displayPath());
                continue;
            }
            if (write) {
                Files.createDirectories(file.target().getParent());
                Files.writeString(file.target(), file.content(), StandardCharsets.UTF_8);
                writtenFiles.add(file.displayPath());
                log.info("生成低代码文件: {}", file.displayPath());
            }
        }
        return new LowCodeGenerationResult(backendFiles, frontendFiles, writtenFiles, conflicts);
    }

    private String render(String templateName, Map<String, Object> model) throws IOException {
        try {
            Template template = freemarker.getTemplate(templateName);
            StringWriter writer = new StringWriter();
            template.process(model, writer);
            return writer.toString();
        } catch (freemarker.template.TemplateException e) {
            throw new IOException("模板渲染失败: " + templateName, e);
        }
    }

    private static String sanitizeText(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String sanitized =
                value.replace("\r", " ").replace("\n", " ").replace("*/", "* /").trim();
        return sanitized.isEmpty() ? fallback : sanitized;
    }

    private static String escapeJava(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\t", " ");
    }

    private static String escapeSql(String value) {
        return value.replace("\\", "\\\\").replace("'", "''");
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static String toCamelCase(String value) {
        String[] parts = value.split("[^A-Za-z0-9]+");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (builder.length() == 0) {
                builder.append(Character.toLowerCase(part.charAt(0))).append(part.substring(1));
            } else {
                builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return builder.toString();
    }

    private static String toPascalCase(String value) {
        String camel = toCamelCase(value);
        if (camel.isEmpty()) {
            return camel;
        }
        return Character.toUpperCase(camel.charAt(0)) + camel.substring(1);
    }

    private static String lowerFirst(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }

    /**
     * 待渲染文件记录。
     *
     * @param target 目标绝对路径
     * @param displayPath 展示用相对路径
     * @param content 文件内容
     * @param frontend 是否前端文件
     */
    private record RenderedFile(Path target, String displayPath, String content, boolean frontend) {}
}
