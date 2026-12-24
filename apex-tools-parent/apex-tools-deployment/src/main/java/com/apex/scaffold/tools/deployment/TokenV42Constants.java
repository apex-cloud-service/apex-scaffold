package com.apex.scaffold.tools.deployment;

import java.util.regex.Pattern;

/**
 * V42 结构恢复工具常量与正则契约。
 *
 * <p>集中声明退出码、information_schema 查询、列/索引下标与解析正则，供
 * {@link TokenV42Recover} 与 {@link TokenV42SourceParser} 共享。</p>
 *
 * @author Apex Team
 * @since 1.3.1
 */
final class TokenV42Constants {

    private TokenV42Constants() {}

    /** 退出码：执行成功。 */
    static final int EXIT_OK = 0;

    /** 退出码：前置检查拒绝或执行失败。 */
    static final int EXIT_FAILURE = 1;

    /** 退出码：参数无效。 */
    static final int EXIT_USAGE = 2;

    /** 被校验的迁移脚本相对仓库根的路径（第二阶段嵌套布局：apex-system 位于 components 分组下）。 */
    static final String V42_SOURCE =
            "apex-components-parent/apex-system/src/main/resources/db/migration/mysql/V42__add_token_encryption.sql";

    /** 代码源上溯层数：嵌套布局下 {@code <分组父>/<模块>/target/classes} 与 {@code .../target/local-deployment.jar} 均为 4 级到仓库根。 */
    static final int SOURCE_PARENT_LEVELS = 4;

    /** 期望的新增列数量，防止源文件被静默改写。 */
    static final int EXPECTED_COLUMN_COUNT = 10;

    /** JSON 转义时低于该码点的字符使用 \\uXXXX 形式。 */
    static final int CONTROL_LIMIT = 0x20;

    static final String NEWLINE = "\n";
    static final String COMMA = ",";
    static final String TRUE_LITERAL = "TRUE";
    static final String FALSE_LITERAL = "FALSE";
    static final String AUTO_INCREMENT = "AUTO_INCREMENT";
    static final int QUOTED_VALUE_LENGTH = 2;
    static final String SINGLE_QUOTE = "'";

    static final String OAUTH2_AUTHORIZATION = "oauth2_authorization";

    static final String TOKEN = "token";

    static final String VIEW_NAME = "v_token_health";

    static final String KEY_VERSION_TABLE = "encryption_key_version";

    static final String ISSUED_AT = "access_token_issued_at";

    static final String EXPIRES_AT = "access_token_expires_at";

    static final String BASE_TABLE = "BASE TABLE";

    static final String VIEW_TABLE = "VIEW";

    static final String INNODB = "InnoDB";

    static final String UTF8MB4 = "utf8mb4";

    static final String UTF8MB4_PREFIX = "utf8mb4_";

    static final String DATETIME = "datetime";

    static final String TIMESTAMP = "timestamp";

    static final String VARCHAR = "varchar";

    static final String TEXT = "text";

    static final String BOOLEAN = "boolean";

    static final String TINYINT_ONE = "tinyint(1)";

    static final String MYSQL_VERSION_PREFIX = "8.0.";

    static final String CHECK_OPTION_NONE = "NONE";

    static final String SECURITY_TYPE_DEFINER = "DEFINER";

    static final String DEFAULT_MYSQL_COMMAND = "mysql";

    static final String NO_DEFAULTS = "--no-defaults";

    static final String DATABASE_OPTION = "--database";

    static final String DATABASE_PREFIX = "--database=";

    static final String OFFLINE_OPTION = "--offline";

    static final String APPLY_OPTION = "--apply";

    static final String MYSQL_COMMAND_OPTION = "--mysql-command";

    static final String MYSQL_COMMAND_PREFIX = "--mysql-command=";

    static final String FORCE_OPTION = "--force";

    static final String HELP_OPTION = "--help";

    static final String HELP_SHORT_OPTION = "-h";

    static final String VERSION_PROBE = "SELECT VERSION();";

    static final String VIEW_PROBE = "SELECT * FROM v_token_health LIMIT 0;";

    static final String KEY_VERSION_PROBE =
            "SELECT JSON_ARRAY(key_version) FROM encryption_key_version WHERE key_version=1;";

    static final String KEY_VERSION_INSERT =
            "INSERT INTO encryption_key_version(key_version,key_id,active) SELECT 1,'default-key-v1',TRUE"
                    + " WHERE NOT EXISTS (SELECT 1 FROM encryption_key_version WHERE key_version=1);";

    static final String APPLY_COMPLETE =
            "structure recovery complete; original V42 replay and Flyway history remain unresolved";

    static final String TABLES_QUERY = "SELECT JSON_ARRAY(table_name,table_type,engine,table_collation)"
            + " FROM information_schema.tables WHERE table_schema=DATABASE()";

    static final String COLUMNS_QUERY =
            "SELECT JSON_ARRAY(table_name,column_name,column_type,is_nullable,column_default,extra,"
                    + "generation_expression,character_set_name,collation_name)"
                    + " FROM information_schema.columns WHERE table_schema=DATABASE() ORDER BY ordinal_position";

    static final String INDEXES_QUERY =
            "SELECT JSON_ARRAY(table_name,index_name,non_unique,column_name,sub_part,collation,index_type,"
                    + "is_visible,expression) FROM information_schema.statistics"
                    + " WHERE table_schema=DATABASE() ORDER BY index_name,seq_in_index";

    static final String TRIGGERS_QUERY = "SELECT JSON_ARRAY(trigger_name) FROM information_schema.triggers"
            + " WHERE trigger_schema=DATABASE() AND event_object_table='";

    static final String CONSTRAINTS_QUERY =
            "SELECT JSON_ARRAY(constraint_name) FROM information_schema.table_constraints"
                    + " WHERE table_schema=DATABASE() AND table_name='";

    static final String CONSTRAINTS_FILTER = "' AND constraint_type IN ('CHECK','FOREIGN KEY')";

    static final String VIEW_QUERY = "SELECT JSON_ARRAY(view_definition,check_option,security_type)"
            + " FROM information_schema.views WHERE table_schema=DATABASE() AND table_name='";

    /** information_schema.tables 行下标。 */
    static final int TABLE_NAME = 0;

    static final int TABLE_TYPE = 1;

    static final int TABLE_ENGINE = 2;

    static final int TABLE_COLLATION = 3;

    /** information_schema.columns 行下标，与 {@link #COLUMNS_QUERY} 的 JSON_ARRAY 顺序一致。 */
    static final int COLUMN_TABLE = 0;

    static final int COLUMN_NAME = 1;

    static final int COLUMN_TYPE = 2;

    static final int COLUMN_NULLABLE = 3;

    static final int COLUMN_DEFAULT = 4;

    static final int COLUMN_EXTRA = 5;

    static final int COLUMN_GENERATION = 6;

    static final int COLUMN_CHARSET = 7;

    /** information_schema.statistics 行下标；{@code non_unique} 之后整段保留为索引行。 */
    static final int INDEX_TABLE = 0;

    static final int INDEX_NAME = 1;

    static final int INDEX_NON_UNIQUE = 2;

    /** information_schema.views 行下标。 */
    static final int VIEW_DEFINITION = 0;

    static final int VIEW_CHECK_OPTION = 1;

    static final int VIEW_SECURITY_TYPE = 2;

    static final Pattern DATABASE_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    /** mysql 客户端短选项中携带 force 的组合，如 {@code -vf}。 */
    static final Pattern SHORT_FORCE_PATTERN = Pattern.compile("^-[vNst]*f");

    static final Pattern QUOTED_TOKEN_PATTERN = Pattern.compile("(`(?:``|[^`])*`|'(?:''|[^'])*')");

    static final Pattern SIMPLE_IDENTIFIER_PATTERN = Pattern.compile("`[A-Za-z0-9_]+`");

    static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    static final Pattern COLUMN_CLAUSE_PATTERN = Pattern.compile("(?m)^ADD COLUMN (.*?)(?:,|;)$");

    static final Pattern TABLE_PATTERN =
            Pattern.compile("(?s)CREATE TABLE IF NOT EXISTS (\\w+) \\((.*?)\\) ENGINE=InnoDB[^;]*;");

    static final Pattern VIEW_PATTERN = Pattern.compile("(?s)CREATE OR REPLACE VIEW v_token_health AS(.*?);");

    static final Pattern INDEX_CLAUSE_PATTERN = Pattern.compile("INDEX (\\w+) \\((\\w+)\\)");

    static final Pattern FIELD_PATTERN =
            Pattern.compile("(?i)(\\w+) (BIGINT|INT|VARCHAR\\(\\d+\\)|TEXT|JSON|DATETIME|BOOLEAN)(.*)");

    static final Pattern DEFAULT_PATTERN = Pattern.compile("DEFAULT ('[^']*'|\\w+)");
}
