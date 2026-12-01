package com.apex.scaffold.authservice;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;

/** 真实 MySQL：验证认证库 V65 升级时只改变列类型。 */
class AuthDatetimeMigrationIntegrationTest {

    @Test
    void preservesWallClockColumnAttributesAndIndexesWhenUpgrading() throws SQLException {
        try (var mysql = new MySQLContainer<>("mysql:8.0")
                .withUsername("root")
                .withDatabaseName("apex_datetime")
                .withCommand("--default-time-zone=+08:00")) {
            mysql.start();
            var config = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("filesystem:"
                            + Path.of("src/main/resources/db/migration/mysql").toAbsolutePath());
            var baseline = config.target("65").load();
            baseline.migrate();

            var old = LocalDateTime.parse("2026-11-30T23:59:59");
            var future = LocalDateTime.parse("2040-01-02T03:04:05");
            try (var connection = baseline.getConfiguration().getDataSource().getConnection()) {
                var columns = query(
                        connection,
                        "SELECT CONCAT_WS('|', table_name, column_name, is_nullable, "
                                + "COALESCE(column_default, '<null>'), extra, datetime_precision, column_comment) "
                                + "FROM information_schema.columns WHERE table_schema=DATABASE() AND data_type='timestamp' "
                                + "AND table_name <> 'flyway_schema_history' ORDER BY table_name, column_name");
                assertThat(columns).hasSize(23);
                var indexes = indexes(connection);
                assertThat(indexes).isNotEmpty();
                var seed = "UPDATE auth_user SET last_login_at=?, locked_until=NULL, updated_at=? WHERE id=1001";
                try (var statement = connection.prepareStatement(seed)) {
                    statement.setObject(1, old);
                    statement.setObject(2, old);
                    assertThat(statement.executeUpdate()).isEqualTo(1);
                }
                verifyUser(connection, old, old);

                var upgrade = config.target("66").load();
                assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(1);
                upgrade.validate();
                assertThat(upgrade.info().pending()).isEmpty();
                assertThat(upgrade.migrate().migrationsExecuted).isZero();
                var actual = query(
                        connection,
                        "SELECT CONCAT_WS('|', table_name, column_name, is_nullable, "
                                + "COALESCE(column_default, '<null>'), extra, datetime_precision, column_comment) "
                                + "FROM information_schema.columns WHERE table_schema=DATABASE() AND data_type='datetime' "
                                + "ORDER BY table_name, column_name");
                assertThat(actual).containsAll(columns);
                assertThat(query(
                                connection,
                                "SELECT table_name FROM information_schema.columns "
                                        + "WHERE table_schema=DATABASE() AND data_type='timestamp' "
                                        + "AND table_name <> 'flyway_schema_history'"))
                        .isEmpty();
                assertThat(indexes(connection)).isEqualTo(indexes);
                verifyUser(connection, old, old);
                try (var statement = connection.createStatement()) {
                    statement.execute("SET SESSION time_zone='+00:00'");
                }
                verifyUser(connection, old, old);
                try (var statement =
                        connection.prepareStatement("UPDATE auth_user SET last_login_at=? WHERE id=1001")) {
                    statement.setObject(1, future);
                    assertThat(statement.executeUpdate()).isEqualTo(1);
                }
                try (var st = connection.createStatement();
                        var row = st.executeQuery("SELECT last_login_at, updated_at FROM auth_user WHERE id=1001")) {
                    assertThat(row.next()).isTrue();
                    assertThat(row.getObject(1, LocalDateTime.class)).isEqualTo(future);
                    assertThat(row.getObject(2, LocalDateTime.class)).isAfter(old);
                }
            }
        }
    }

    private static List<String> indexes(Connection connection) throws SQLException {
        return query(
                connection,
                "SELECT CONCAT_WS('|', table_name, index_name, seq_in_index, column_name, non_unique) "
                        + "FROM information_schema.statistics WHERE table_schema=DATABASE() "
                        + "ORDER BY table_name, index_name, seq_in_index");
    }

    private static List<String> query(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery(sql)) {
            var values = new ArrayList<String>();
            while (rows.next()) {
                values.add(rows.getString(1));
            }
            return values;
        }
    }

    private static void verifyUser(Connection connection, LocalDateTime login, LocalDateTime updated)
            throws SQLException {
        try (var statement = connection.createStatement();
                var row = statement.executeQuery(
                        "SELECT last_login_at,locked_until,updated_at FROM auth_user WHERE id=1001")) {
            assertThat(row.next()).isTrue();
            assertThat(row.getObject(1, LocalDateTime.class)).isEqualTo(login);
            assertThat(row.getObject(2, LocalDateTime.class)).isNull();
            assertThat(row.getObject(3, LocalDateTime.class)).isEqualTo(updated);
        }
    }
}
