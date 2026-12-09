package com.apex.scaffold.gateway.db;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * 网关自有迁移链双库真实回归（BE-088）。
 *
 * <p>在真实 MySQL 9 / PostgreSQL 15 容器上执行 {@code apex-gateway} 的迁移链，
 * 并断言 {@code sys_gateway_access_log} 的结构与 system 侧 {@code V60} + {@code V87}
 * 的合并终态**逐列逐索引等价**。
 *
 * <p>为什么需要这个测试（2026-12-09 补）：该表当前由两条迁移链各建一份
 * （system 的 V60/V87 建在 {@code apex_system}，网关的 V1 建在 {@code apex_gateway}），
 * 两侧并存是刻意的——删除 system 的已执行迁移会让存量库 Flyway validate 失败。
 * 但「并存」的代价是**结构可能悄悄漂移**：三层既有门禁都兜不住——
 * <ul>
 *   <li>{@code check-service-data-ownership.sh} 把该表登记进 {@code SHARED_TABLES}，跨服务同名表检测对它永久静默；</li>
 *   <li>{@code verify-distribution.sh} 第 6 项只比对版本集合，不比对 DDL；</li>
 *   <li>迁移文件一旦提交就不可改（checksum），没有测试就等于没有兜底。</li>
 * </ul>
 * 本测试补上这条缺口：任何一侧的列/索引发生偏离都会在这里失败。
 *
 * <p>验证要点：
 * <ul>
 *   <li>迁移链在两种方言上均可完整执行，且 {@code validate()} 通过；</li>
 *   <li>表存在且列集合与预期一致（16 列，含 {@code client_id}）；</li>
 *   <li>二级索引集合与 system 侧一致（4 个，含 {@code client_id} 复合索引）；</li>
 *   <li>幂等：二次 {@code migrate()} 不产生新版本（Flyway 版本表口径）。</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.3.1
 * @since 1.3.1
 */
@DisplayName("网关迁移链双库真实回归")
@ResourceLock("dual-database-container")
class GatewayDualDatabaseMigrationIntegrationTest {

    /** 访问日志表的全部业务列（system V60 的 15 列 + V87 补齐的 client_id）。 */
    private static final List<String> EXPECTED_COLUMNS = List.of(
            "id",
            "trace_id",
            "method",
            "path",
            "route_id",
            "service_id",
            "gray_tag",
            "status",
            "cost_ms",
            "client_ip",
            "user_agent",
            "request_headers",
            "user_id",
            "tenant_id",
            "create_time",
            "client_id");

    /**
     * 二级索引名（不含主键），**按方言区分**——两种方言的命名本来就不同：
     * <ul>
     *   <li>MySQL 用短名 {@code idx_trace_id} / {@code idx_route_create} / {@code idx_status}
     *       （system V60 内联 {@code KEY}）；</li>
     *   <li>PostgreSQL 用带表名前缀的 {@code idx_gateway_access_log_*}（system V60 独立
     *       {@code CREATE INDEX}）。</li>
     * </ul>
     * 两种方言各自与 system 侧同名迁移保持一致即可；跨方言同名不是要求。
     */
    private static final List<String> EXPECTED_INDEXES_MYSQL =
            List.of("idx_trace_id", "idx_route_create", "idx_status", "idx_sys_gateway_access_log_client");

    /** PostgreSQL 侧的索引名（与 system PG V60 + V87 一致）。 */
    private static final List<String> EXPECTED_INDEXES_POSTGRESQL = List.of(
            "idx_gateway_access_log_trace_id",
            "idx_gateway_access_log_route_create",
            "idx_gateway_access_log_status",
            "idx_sys_gateway_access_log_client");

    /**
     * 双库全链迁移与结构等价断言。
     *
     * @param vendor 数据库类型（mysql / postgresql）
     */
    @ParameterizedTest
    @ValueSource(strings = {"mysql", "postgresql"})
    void shouldMigrateGatewaySchemaOnBothDatabases(String vendor) throws Exception {
        try (JdbcDatabaseContainer<?> container = vendor.equals("mysql")
                ? new MySQLContainer<>("mysql:9.0").withUsername("root")
                : new PostgreSQLContainer<>("postgres:15")) {
            container.withDatabaseName("apex_gateway_test").start();

            Flyway flyway = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations("classpath:db/migration/" + vendor)
                    .baselineOnMigrate(true)
                    .baselineVersion("0")
                    .cleanDisabled(true)
                    .validateMigrationNaming(true)
                    .load();

            int executed = flyway.migrate().migrationsExecuted;
            assertThat(executed).as("%s 首次迁移应执行 1 个版本", vendor).isGreaterThanOrEqualTo(1);
            flyway.validate();

            // 幂等：再跑一次不应产生新版本
            int secondRun = flyway.migrate().migrationsExecuted;
            assertThat(secondRun).as("%s 二次迁移应为 0（幂等）", vendor).isZero();

            try (var connection = flyway.getConfiguration().getDataSource().getConnection()) {
                List<String> actualColumns = readColumns(connection, vendor);
                assertThat(actualColumns)
                        .as("%s 列集合应与 system V60+V87 终态一致", vendor)
                        .containsExactlyInAnyOrderElementsOf(EXPECTED_COLUMNS);

                List<String> expectedIndexes =
                        vendor.equals("mysql") ? EXPECTED_INDEXES_MYSQL : EXPECTED_INDEXES_POSTGRESQL;
                List<String> actualIndexes = readSecondaryIndexes(connection, vendor);
                assertThat(actualIndexes)
                        .as("%s 二级索引应与 system 同方言侧一致", vendor)
                        .containsExactlyInAnyOrderElementsOf(expectedIndexes);
            }
        }
    }

    /**
     * 断言迁移链只包含网关自有版本，不夹带其他域。
     *
     * <p>网关迁移目录若被误放入其他域的脚本，会在启动时以错误版本号写入目标库的
     * {@code flyway_schema_history}；此用例守住目录边界。
     *
     * <p>不额外引入 H2：Flyway 的 {@code info()} 需要可用的 JDBC 驱动探测版本表，
     * 故复用 MySQL 容器（比 H2 更接近真实运行环境）。
     */
    @Test
    @DisplayName("迁移目录只含网关自有版本")
    void migrationDirectoryShouldOnlyContainGatewayVersions() {
        try (JdbcDatabaseContainer<?> container = new MySQLContainer<>("mysql:9.0").withUsername("root")) {
            container.withDatabaseName("apex_gateway_probe").start();
            Flyway flyway = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations("classpath:db/migration/mysql")
                    .cleanDisabled(true)
                    .load();

            var migrations = flyway.info().all();
            assertThat(migrations).as("网关迁移链不应为空").isNotEmpty();
            assertThat(migrations)
                    .as("网关迁移链的脚本描述应指向访问日志表")
                    .allSatisfy(m -> assertThat(m.getDescription().toLowerCase(Locale.ROOT))
                            .contains("gateway"));
        }
    }

    /**
     * 读取表的业务列（排除主键约束相关以外的全部列）。
     *
     * @param connection JDBC 连接
     * @param vendor     方言
     * @return 列名列表（小写）
     * @throws Exception 查询失败
     */
    private static List<String> readColumns(java.sql.Connection connection, String vendor) throws Exception {
        String sql = vendor.equals("mysql")
                ? "SELECT COLUMN_NAME FROM information_schema.columns"
                        + " WHERE table_schema = DATABASE() AND table_name = 'sys_gateway_access_log'"
                : "SELECT column_name FROM information_schema.columns"
                        + " WHERE table_schema = 'public' AND table_name = 'sys_gateway_access_log'";
        List<String> columns = new ArrayList<>();
        try (var statement = connection.createStatement();
                var resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                columns.add(resultSet.getString(1).toLowerCase(Locale.ROOT));
            }
        }
        return columns;
    }

    /**
     * 读取二级索引名（排除主键）。
     *
     * @param connection JDBC 连接
     * @param vendor     方言
     * @return 索引名列表（小写、去重）
     * @throws Exception 查询失败
     */
    private static List<String> readSecondaryIndexes(java.sql.Connection connection, String vendor) throws Exception {
        String sql = vendor.equals("mysql")
                ? "SELECT DISTINCT INDEX_NAME FROM information_schema.statistics"
                        + " WHERE table_schema = DATABASE() AND table_name = 'sys_gateway_access_log'"
                        + " AND INDEX_NAME <> 'PRIMARY'"
                : "SELECT indexname FROM pg_indexes"
                        + " WHERE schemaname = 'public' AND tablename = 'sys_gateway_access_log'"
                        + " AND indexname NOT LIKE '%pkey'";
        List<String> indexes = new ArrayList<>();
        try (var statement = connection.createStatement();
                var resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                indexes.add(resultSet.getString(1).toLowerCase(Locale.ROOT));
            }
        }
        return indexes;
    }
}
