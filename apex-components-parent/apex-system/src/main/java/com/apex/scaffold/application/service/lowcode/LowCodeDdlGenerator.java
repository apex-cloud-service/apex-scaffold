package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.domain.model.lowcode.LowCodeDataFieldEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 低代码数据模型 DDL 生成器（MySQL / PostgreSQL 成对生成）。
 *
 * <p>只生成 CREATE TABLE 与索引语句，不执行 DDL；标识符已由应用服务按白名单校验，
 * 生成前仍做字符集兜底过滤，避免拼接注入。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Component
public class LowCodeDdlGenerator {

    /**
     * 生成 MySQL 建表 DDL。
     *
     * @param model 数据模型
     * @return MySQL DDL
     */
    public String generateMysql(LowCodeDataModelEntity model) {
        StringBuilder ddl = new StringBuilder();
        ddl.append("CREATE TABLE IF NOT EXISTS `")
                .append(tableName(model.getPhysicalTable()))
                .append("` (\n");
        ddl.append("    `id` BIGINT NOT NULL COMMENT '主键ID',\n");
        ddl.append("    `tenant_id` VARCHAR(64) NOT NULL COMMENT '租户标识',\n");
        List<LowCodeDataFieldEntity> fields = sortedFields(model);
        for (LowCodeDataFieldEntity field : fields) {
            ddl.append("    `")
                    .append(identifier(field.getFieldCode()))
                    .append("` ")
                    .append(mysqlType(field))
                    .append(nullable(field))
                    .append(" COMMENT '")
                    .append(comment(field.getLabel()))
                    .append("',\n");
        }
        ddl.append("    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',\n");
        ddl.append("    `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',\n");
        ddl.append("    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',\n");
        ddl.append("    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',\n");
        ddl.append("    PRIMARY KEY (`id`),\n");
        ddl.append("    KEY `idx_").append(tableName(model.getPhysicalTable())).append("_tenant_id` (`tenant_id`)");
        for (LowCodeDataFieldEntity field : fields) {
            if (Boolean.TRUE.equals(field.getIndexed())) {
                ddl.append(",\n    KEY `idx_")
                        .append(tableName(model.getPhysicalTable()))
                        .append("_")
                        .append(identifier(field.getFieldCode()))
                        .append("` (`")
                        .append(identifier(field.getFieldCode()))
                        .append("`)");
            }
        }
        ddl.append("\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='")
                .append(comment(model.getName()))
                .append("';\n");
        return ddl.toString();
    }

    /**
     * 生成 PostgreSQL 建表 DDL。
     *
     * @param model 数据模型
     * @return PostgreSQL DDL
     */
    public String generatePostgresql(LowCodeDataModelEntity model) {
        StringBuilder ddl = new StringBuilder();
        String table = tableName(model.getPhysicalTable());
        ddl.append("CREATE TABLE IF NOT EXISTS ").append(table).append(" (\n");
        ddl.append("    id BIGINT NOT NULL PRIMARY KEY,\n");
        ddl.append("    tenant_id VARCHAR(64) NOT NULL,\n");
        List<LowCodeDataFieldEntity> fields = sortedFields(model);
        for (LowCodeDataFieldEntity field : fields) {
            ddl.append("    ")
                    .append(identifier(field.getFieldCode()))
                    .append(" ")
                    .append(postgresqlType(field))
                    .append(nullable(field))
                    .append(",\n");
        }
        ddl.append("    version INT NOT NULL DEFAULT 0,\n");
        ddl.append("    deleted BIGINT NOT NULL DEFAULT 0,\n");
        ddl.append("    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,\n");
        ddl.append("    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP\n");
        ddl.append(");\n");
        ddl.append("CREATE INDEX IF NOT EXISTS idx_")
                .append(table)
                .append("_tenant_id ON ")
                .append(table)
                .append(" (tenant_id);\n");
        for (LowCodeDataFieldEntity field : fields) {
            if (Boolean.TRUE.equals(field.getIndexed())) {
                ddl.append("CREATE INDEX IF NOT EXISTS idx_")
                        .append(table)
                        .append("_")
                        .append(identifier(field.getFieldCode()))
                        .append(" ON ")
                        .append(table)
                        .append(" (")
                        .append(identifier(field.getFieldCode()))
                        .append(");\n");
            }
        }
        return ddl.toString();
    }

    private List<LowCodeDataFieldEntity> sortedFields(LowCodeDataModelEntity model) {
        List<LowCodeDataFieldEntity> fields =
                new ArrayList<>(model.getFields() == null ? List.of() : model.getFields());
        fields.sort((left, right) -> Integer.compare(
                left.getSort() == null ? 0 : left.getSort(), right.getSort() == null ? 0 : right.getSort()));
        return fields;
    }

    private String mysqlType(LowCodeDataFieldEntity field) {
        String type = field.getType() == null ? "string" : field.getType();
        Integer length = field.getLength();
        Integer precision = field.getPrecision();
        return switch (type) {
            case "text" -> "TEXT";
            case "number" -> "BIGINT";
            case "decimal" -> "DECIMAL(18," + (precision == null ? 2 : precision) + ")";
            case "boolean" -> "TINYINT(1)";
            case "date" -> "DATE";
            case "datetime" -> "DATETIME";
            case "json" -> "JSON";
            case "enum" -> "VARCHAR(" + (length == null ? 64 : length) + ")";
            default -> "VARCHAR(" + (length == null ? 255 : length) + ")";
        };
    }

    private String postgresqlType(LowCodeDataFieldEntity field) {
        String type = field.getType() == null ? "string" : field.getType();
        Integer length = field.getLength();
        Integer precision = field.getPrecision();
        return switch (type) {
            case "text" -> "TEXT";
            case "number" -> "BIGINT";
            case "decimal" -> "DECIMAL(18," + (precision == null ? 2 : precision) + ")";
            case "boolean" -> "BOOLEAN";
            case "date" -> "DATE";
            case "datetime" -> "TIMESTAMP";
            case "json" -> "JSONB";
            case "enum" -> "VARCHAR(" + (length == null ? 64 : length) + ")";
            default -> "VARCHAR(" + (length == null ? 255 : length) + ")";
        };
    }

    private String nullable(LowCodeDataFieldEntity field) {
        String result = Boolean.TRUE.equals(field.getNullable()) ? "" : " NOT NULL";
        if (field.getDefaultValue() != null && !field.getDefaultValue().isBlank()) {
            result += " DEFAULT '" + field.getDefaultValue().replace("'", "''") + "'";
        }
        return result;
    }

    private String tableName(String value) {
        return identifier(value);
    }

    private String identifier(String value) {
        return value == null ? "" : value.replaceAll("[^a-zA-Z0-9_]", "");
    }

    private String comment(String value) {
        return value == null ? "" : value.replace("'", "''").replace("\n", " ");
    }
}
