package com.apex.scaffold.tools.deployment;

import static com.apex.scaffold.tools.deployment.TokenV42Constants.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

/**
 * V42 契约表解析器。
 *
 * <p>解析 V42 迁移脚本中单张契约表的字段、索引与重建 DDL，产出与
 * information_schema 等价的 {@link SourceTable} 结构。</p>
 *
 * @author Apex Team
 * @since 1.3.1
 */
final class TokenV42SourceParser {

    private TokenV42SourceParser() {}

    /**
     * 解析单张契约表的字段、索引与重建 DDL。
     *
     * @param name 表名
     * @param body 建表语句括号内定义
     * @return 契约表
     * @throws RejectedException 出现无法识别的定义时抛出
     */
    static SourceTable parseTable(String name, String body) throws RejectedException {
        SourceTable table =
                new SourceTable("CREATE TABLE " + name + " (" + body + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");
        for (String raw : body.split(NEWLINE)) {
            String line = stripTrailingCommas(raw.strip());
            if (line.isEmpty()) {
                continue;
            }
            Matcher index = INDEX_CLAUSE_PATTERN.matcher(line);
            if (index.matches()) {
                table.getIndexes()
                        .put(index.group(1), new ArrayList<>(List.of(V42Contract.indexRow(1, index.group(2)))));
                continue;
            }
            Matcher field = FIELD_PATTERN.matcher(line);
            if (!field.lookingAt()) {
                throw new RejectedException("unrecognized V42 table definition: " + line);
            }
            String fieldName = field.group(1);
            String kind = normalizeKind(field.group(2));
            String rest = field.group(3);
            String value = defaultValue(rest);
            String extra = extra(rest, value);
            String nullable = rest.contains("NOT NULL") || rest.contains("PRIMARY KEY") ? "NO" : "YES";
            table.getFields().put(fieldName, V42Contract.field(kind, nullable, value, extra));
            if (rest.contains("PRIMARY KEY")) {
                table.getIndexes().put("PRIMARY", new ArrayList<>(List.of(V42Contract.indexRow(0, fieldName))));
            }
            if (rest.contains("UNIQUE")) {
                table.getIndexes().put(fieldName, new ArrayList<>(List.of(V42Contract.indexRow(0, fieldName))));
            }
        }
        return table;
    }

    /**
     * 去除行尾逗号，兼容多行定义。
     *
     * @param line 已裁剪空白的定义行
     * @return 去除尾逗号后的定义行
     */
    static String stripTrailingCommas(String line) {
        String stripped = line;
        while (stripped.endsWith(COMMA)) {
            stripped = stripped.substring(0, stripped.length() - 1);
        }
        return stripped;
    }

    /**
     * 归一化列类型：BOOLEAN 在 MySQL 中落为 tinyint(1)。
     *
     * @param kind 原始类型
     * @return 归一化后的类型
     */
    static String normalizeKind(String kind) {
        String normalized = kind.toLowerCase(Locale.ROOT);
        return BOOLEAN.equals(normalized) ? TINYINT_ONE : normalized;
    }

    /**
     * 解析默认值，剥离成对引号并把布尔字面量映射为 1/0。
     *
     * @param rest 类型之后的定义片段
     * @return 默认值；未声明时为 null
     */
    static String defaultValue(String rest) {
        Matcher defaults = DEFAULT_PATTERN.matcher(rest);
        if (!defaults.find()) {
            return null;
        }
        String value = defaults.group(1);
        if (value.length() >= QUOTED_VALUE_LENGTH && value.startsWith(SINGLE_QUOTE) && value.endsWith(SINGLE_QUOTE)) {
            value = value.substring(1, value.length() - 1);
        }
        if (TRUE_LITERAL.equals(value)) {
            return "1";
        }
        if (FALSE_LITERAL.equals(value)) {
            return "0";
        }
        return value;
    }

    /**
     * 计算 information_schema 的 extra 语义。
     *
     * @param rest  类型之后的定义片段
     * @param value 默认值
     * @return extra 取值
     */
    static String extra(String rest, String value) {
        if (rest.contains(AUTO_INCREMENT)) {
            return "auto_increment";
        }
        return "CURRENT_TIMESTAMP".equals(value) ? "DEFAULT_GENERATED" : "";
    }
}
