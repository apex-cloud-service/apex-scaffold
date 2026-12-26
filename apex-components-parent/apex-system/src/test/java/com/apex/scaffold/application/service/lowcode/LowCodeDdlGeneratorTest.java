package com.apex.scaffold.application.service.lowcode;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.domain.model.lowcode.LowCodeDataFieldEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 低代码 DDL 生成器测试。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@DisplayName("LowCodeDdlGenerator 单元测试")
class LowCodeDdlGeneratorTest {

    private final LowCodeDdlGenerator generator = new LowCodeDdlGenerator();

    @Test
    @DisplayName("MySQL 与 PostgreSQL DDL 按字段类型成对生成")
    void generatesDdlForAllTypes() {
        LowCodeDataModelEntity model = modelWithFields();
        String mysql = generator.generateMysql(model);
        String postgresql = generator.generatePostgresql(model);

        assertThat(mysql)
                .contains("CREATE TABLE IF NOT EXISTS `lc_customer`")
                .contains("`tenant_id` VARCHAR(64) NOT NULL")
                .contains("`name` VARCHAR(64) NOT NULL")
                .contains("`amount` DECIMAL(18,2) NOT NULL DEFAULT '0'")
                .contains("`active` TINYINT(1)")
                .contains("`created_at` DATETIME")
                .contains("`extra` JSON")
                .contains("KEY `idx_lc_customer_name` (`name`)")
                .contains("ENGINE=InnoDB");
        assertThat(postgresql)
                .contains("CREATE TABLE IF NOT EXISTS lc_customer")
                .contains("name VARCHAR(64) NOT NULL")
                .contains("amount DECIMAL(18,2) NOT NULL DEFAULT '0'")
                .contains("active BOOLEAN")
                .contains("created_at TIMESTAMP")
                .contains("extra JSONB")
                .contains("CREATE INDEX IF NOT EXISTS idx_lc_customer_name ON lc_customer (name);");
    }

    @Test
    @DisplayName("字段按 sort 排序且标识符做兜底过滤")
    void sortsFieldsAndSanitizesIdentifiers() {
        LowCodeDataFieldEntity second = field("b", "string", 10, 0, 2, false, null);
        LowCodeDataFieldEntity first = field("a", "string", 10, 0, 1, true, null);
        LowCodeDataModelEntity model = new LowCodeDataModelEntity();
        model.setPhysicalTable("lc_bad-name;drop");
        model.setName("测试'表");
        model.setFields(List.of(second, first));

        String mysql = generator.generateMysql(model);
        assertThat(mysql.indexOf("`a`")).isLessThan(mysql.indexOf("`b`"));
        assertThat(mysql).contains("`lc_badnamedrop`");
        assertThat(mysql).contains("测试''表");
    }

    private LowCodeDataModelEntity modelWithFields() {
        LowCodeDataModelEntity model = new LowCodeDataModelEntity();
        model.setPhysicalTable("lc_customer");
        model.setName("客户");
        model.setFields(List.of(
                field("name", "string", 64, 0, 1, false, null),
                field("amount", "decimal", null, 2, 2, false, "0"),
                field("active", "boolean", null, 0, 3, false, null),
                field("created_at", "datetime", null, 0, 4, false, null),
                field("extra", "json", null, 0, 5, false, null)));
        return model;
    }

    private LowCodeDataFieldEntity field(
            String code,
            String type,
            Integer length,
            Integer precision,
            int sort,
            boolean nullable,
            String defaultValue) {
        LowCodeDataFieldEntity field = new LowCodeDataFieldEntity();
        field.setFieldCode(code);
        field.setLabel(code);
        field.setType(type);
        field.setLength(length);
        field.setPrecision(precision);
        field.setSort(sort);
        field.setNullable(nullable);
        field.setIndexed("name".equals(code));
        field.setDefaultValue(defaultValue);
        return field;
    }
}
