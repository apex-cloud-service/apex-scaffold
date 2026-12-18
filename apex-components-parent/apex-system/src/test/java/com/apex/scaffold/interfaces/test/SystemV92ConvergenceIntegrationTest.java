package com.apex.scaffold.interfaces.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * V92 收敛迁移的真实双库终态门禁。
 *
 * <p>验证 V91 存量库升级到 V92 后：workflow/office/认证域历史孤儿表与
 * {@code v_token_health} 视图均不存在，MySQL 侧不再残留该批 {@code TIMESTAMP} 列，
 * PostgreSQL 侧不改型；Flyway 历史连续、校验和不变、重复迁移零动作。
 *
 * <p>本类与 {@link SystemDualDatabaseMigrationIntegrationTest} 分别覆盖
 * “完整链可执行”与“收敛终态正确”两个维度，缺少任一维度都不得视为通过。
 *
 * @author Apex Team
 * @since 1.3.1
 */
class SystemV92ConvergenceIntegrationTest {

    private static final List<String> DROPPED_TABLES = List.of(
            "wf_task",
            "wf_task_history",
            "wf_rollback_history",
            "wf_process_instance",
            "wf_workflow_definition",
            "wf_approval_record",
            "office_platform_app",
            "office_identity_binding",
            "office_organization_mapping",
            "office_sync_task",
            "office_message",
            "office_approval_process",
            "office_calendar_event",
            "office_document_info",
            "off_message_recipient",
            "off_message_template",
            "off_message",
            "off_department",
            "off_employee",
            "off_sync_history",
            "biometric_auth",
            "device_trust",
            "ip_access_control",
            "mfa_config",
            "oauth2_registered_client",
            "oauth2_authorization",
            "oauth2_authorization_consent",
            "oauth2_scope_permission",
            "oauth2_audit_log",
            "oauth2_client_secret_history",
            // V92 亦删除该备份表名；历史迁移从未真正创建它，DROP IF EXISTS 无副作用。
            "oauth2_authorization_backup_v");

    /**
     * 在 MySQL 与 PostgreSQL 上分别执行 V91 → V92 升级并校验终态。
     *
     * @param vendor 数据库厂商，取值 {@code mysql} 或 {@code postgresql}
     * @throws Exception 容器启动、迁移或断言失败时抛出
     */
    @ParameterizedTest
    @ValueSource(strings = {"mysql", "postgresql"})
    void shouldReachConvergedV92StateWithoutLegacyTimestampColumns(String vendor) throws Exception {
        try (JdbcDatabaseContainer<?> container = newContainer(vendor)) {
            container.start();
            String migrations = "filesystem:"
                    + Path.of("src/main/resources/db/migration", vendor).toAbsolutePath();
            Flyway baseline = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations(migrations)
                    .target("91")
                    .load();
            baseline.migrate();
            assertThat(baseline.info().current().getVersion().toString()).isEqualTo("91");

            if (vendor.equals("mysql")) {
                assertThat(legacyTimestampColumns(container))
                        .as("V91 应存在 19 个旧 TIMESTAMP 列")
                        .hasSize(19);
            }

            Flyway upgrade = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations(migrations)
                    // 本用例聚焦 V91→V92 收敛终态；V93 起的后续迁移由空库全链用例与双库迁移用例覆盖。
                    .target("92")
                    .load();
            String[] checksumsBefore = appliedChecksums(container);
            assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(1);
            upgrade.validate();
            // V92 只新增一条迁移；已应用历史不得被改写（checksum 前缀必须完全一致）。
            String[] checksumsAfter = appliedChecksums(container);
            assertThat(checksumsAfter).hasSize(checksumsBefore.length + 1);
            assertThat(checksumsAfter).startsWith(checksumsBefore);
            assertThat(upgrade.info().current().getVersion().toString()).isEqualTo("92");
            assertThat(upgrade.info().pending()).isEmpty();
            assertThat(upgrade.migrate().migrationsExecuted).isZero();

            assertConverged(container, vendor);
        }
    }

    /**
     * 从空库直接迁移到 V92 时终态一致（全新部署路径）。
     *
     * @param vendor 数据库厂商，取值 {@code mysql} 或 {@code postgresql}
     * @throws Exception 容器启动、迁移或断言失败时抛出
     */
    @ParameterizedTest
    @ValueSource(strings = {"mysql", "postgresql"})
    void shouldConvergeWhenMigratingFromAnEmptyDatabase(String vendor) throws Exception {
        try (JdbcDatabaseContainer<?> container = newContainer(vendor)) {
            container.start();
            Flyway flyway = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations("filesystem:"
                            + Path.of("src/main/resources/db/migration", vendor).toAbsolutePath())
                    .load();
            flyway.migrate();
            flyway.validate();
            assertConverged(container, vendor);
        }
    }

    /**
     * 创建一次性数据库容器。
     *
     * @param vendor 数据库厂商
     * @return 尚未启动的容器
     */
    private static JdbcDatabaseContainer<?> newContainer(String vendor) {
        String database = "apex_v92_" + UUID.randomUUID().toString().replace("-", "");
        JdbcDatabaseContainer<?> container = vendor.equals("mysql")
                ? new MySQLContainer<>("mysql:9.0").withUsername("root")
                : new PostgreSQLContainer<>("postgres:15");
        return container.withDatabaseName(database);
    }

    /**
     * 校验 V92 收敛终态。
     *
     * @param container 已迁移的容器
     * @param vendor 数据库厂商
     * @throws SQLException 查询失败时抛出
     */
    private static void assertConverged(JdbcDatabaseContainer<?> container, String vendor) throws SQLException {
        boolean mysql = vendor.equals("mysql");
        String schema = mysql ? "DATABASE()" : "'public'";
        try (Connection connection = container.createConnection("")) {
            assertThat(query(
                            connection,
                            "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=" + schema
                                    + " AND table_name IN (" + quoted(DROPPED_TABLES) + ")"))
                    .as("V92 后孤儿表数量")
                    .isEqualTo("0");
            if (mysql) {
                assertThat(legacyTimestampColumns(container))
                        .as("V92 后不应残留旧 TIMESTAMP 列")
                        .isEmpty();
            }
            assertThat(query(
                            connection,
                            "SELECT COUNT(*) FROM information_schema.views WHERE table_schema=" + schema
                                    + " AND table_name='v_token_health'"))
                    .as("v_token_health 视图应已删除")
                    .isEqualTo("0");
            assertThat(query(
                            connection,
                            "SELECT COUNT(*) FROM flyway_schema_history WHERE success=" + (mysql ? "1" : "true")))
                    .as("Flyway 历史应全部成功")
                    .isEqualTo(query(connection, "SELECT COUNT(*) FROM flyway_schema_history"));
        }
    }

    /**
     * 查询 MySQL 中属于本批收敛表的旧 TIMESTAMP 列。
     *
     * @param container MySQL 容器
     * @return 形如 {@code table.column} 的列清单
     */
    private static List<String> legacyTimestampColumns(JdbcDatabaseContainer<?> container) {
        List<String> columns = new ArrayList<>();
        try (Connection connection = container.createConnection("");
                var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT table_name, column_name FROM information_schema.columns "
                        + "WHERE table_schema=DATABASE() AND data_type='timestamp' AND table_name IN ("
                        + quoted(DROPPED_TABLES) + ") ORDER BY table_name, column_name")) {
            while (rows.next()) {
                columns.add(rows.getString(1) + "." + rows.getString(2));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("查询 MySQL 列类型失败", exception);
        }
        return columns;
    }

    /**
     * 单值查询。
     *
     * @param connection 数据库连接
     * @param sql 单列查询
     * @return 第一列文本值
     * @throws SQLException 查询失败时抛出
     */
    private static String query(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery(sql)) {
            assertThat(rows.next()).isTrue();
            return rows.getString(1);
        }
    }

    /**
     * 读取已应用迁移的「版本:校验和」序列，用于证明历史未被改写。
     *
     * @param container 已迁移的容器
     * @return 按 installed_rank 排序的条目
     */
    private static String[] appliedChecksums(JdbcDatabaseContainer<?> container) {
        List<String> entries = new ArrayList<>();
        try (Connection connection = container.createConnection("");
                var statement = connection.createStatement();
                var rows = statement.executeQuery(
                        "SELECT version, checksum FROM flyway_schema_history ORDER BY installed_rank")) {
            while (rows.next()) {
                entries.add(rows.getString(1) + ":" + rows.getString(2));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("读取 Flyway 历史失败", exception);
        }
        return entries.toArray(String[]::new);
    }

    /**
     * 生成 SQL IN 列表。
     *
     * @param values 字符串值
     * @return 以单引号包裹、逗号分隔的列表
     */
    private static String quoted(List<String> values) {
        return values.stream()
                .map(value -> "'" + value + "'")
                .reduce((left, right) -> left + "," + right)
                .orElse("''");
    }
}
