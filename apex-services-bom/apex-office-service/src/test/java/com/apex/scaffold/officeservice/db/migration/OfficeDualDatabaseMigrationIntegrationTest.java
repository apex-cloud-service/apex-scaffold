package com.apex.scaffold.officeservice.db.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.office.application.OfficeDocumentService;
import com.apex.scaffold.office.domain.document.DocumentInfo;
import com.apex.scaffold.office.domain.document.DocumentType;
import com.apex.scaffold.office.infrastructure.config.AuditFieldFillHandler;
import com.apex.scaffold.office.infrastructure.config.OfficeMybatisPlusConfig;
import com.apex.scaffold.office.infrastructure.converter.DocumentInfoConverter;
import com.apex.scaffold.office.infrastructure.mapper.DocumentInfoMapper;
import com.apex.scaffold.office.infrastructure.repository.DocumentInfoRepositoryImpl;
import com.apex.scaffold.officeservice.interfaces.assembler.office.DocumentInfoAssembler;
import com.apex.scaffold.officeservice.interfaces.handler.office.OfficeDocumentHandler;
import com.apex.scaffold.officeservice.interfaces.router.office.OfficeDocumentRouter;
import com.apex.scaffold.officeservice.interfaces.util.RequestHandlerUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import reactor.test.StepVerifier;

/**
 * 办公域双库迁移真实回归（V1–V12）。
 *
 * <p>在真实 MySQL 9 / PostgreSQL 15 容器上执行 {@code apex-office-service} 的完整迁移链，
 * 重点覆盖 2026-11-12 引入的审批撤销编排表与 V12 的遗留数值租户表收口：
 * <ul>
 *   <li>V9 建表与 V10 主键自增修正可在两种方言上顺序执行（MySQL {@code AUTO_INCREMENT}、
 *       PostgreSQL {@code BIGSERIAL}），主键可省略由数据库生成——与 PO 的 {@code IdType.AUTO} 对齐；</li>
 *   <li>幂等键唯一约束真实生效：V12 起以 {@code (tenant_code, idempotency_key, deleted)} 为准，
 *       旧唯一键 {@code (tenant_id, idempotency_key, deleted)} 保留；</li>
 *   <li>状态列默认值与长度可容纳 PENDING/REMOTE_CANCELLED/COMPLETED/FAILED；</li>
 *   <li>V12：日历、审批流程、撤销编排、平台消息四张表的 {@code tenant_code} 为精确比较
 *       （区分大小写、不忽略尾部空格），{@code tenant_id} 放宽可空，两种租户标识都为空的行被拒绝；</li>
 *   <li>从 V11 升级：历史数值原样保留、既有索引不丢、未绑定租户编码的行不进入租户查询；</li>
 *   <li>迁移版本连续且 {@code validate()} 无 pending。</li>
 * </ul>
 *
 * <p>本测试不依赖 Spring 上下文，直接对容器执行 Flyway；用于补充 H2 basic 与静态 SQL 一致性
 * 测试无法覆盖的「真实方言 DDL 语义」缺口。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@org.junit.jupiter.api.parallel.ResourceLock("dual-database-container")
class OfficeDualDatabaseMigrationIntegrationTest {

    /** 撤销编排表名。 */
    private static final String CANCEL_TABLE = "off_approval_cancel_operation";

    /**
     * 双库全链迁移与撤销编排结构断言。
     *
     * @param vendor 数据库类型（mysql / postgresql）
     * @throws Exception 连接或断言失败
     */
    @ParameterizedTest
    @ValueSource(strings = {"mysql", "postgresql"})
    void shouldMigrateOfficeSchemaOnBothDatabases(String vendor) throws Exception {
        try (JdbcDatabaseContainer<?> container = vendor.equals("mysql")
                ? new MySQLContainer<>("mysql:9.0").withUsername("root")
                : new PostgreSQLContainer<>("postgres:15")) {
            container
                    .withDatabaseName("apex_office_test")
                    .withUrlParam("connectTimeout", vendor.equals("mysql") ? "5000" : "5")
                    .withUrlParam("socketTimeout", vendor.equals("mysql") ? "10000" : "10");
            if (vendor.equals("postgresql")) {
                container.withUrlParam("loginTimeout", "10");
            }
            container.start();
            verifyMigrations(vendor, container);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"mysql", "postgresql"})
    void preservesUnresolvedLegacyDocumentsOnUpgrade(String vendor) throws Exception {
        try (JdbcDatabaseContainer<?> container = vendor.equals("mysql")
                ? new MySQLContainer<>("mysql:9.0").withUsername("root")
                : new PostgreSQLContainer<>("postgres:15")) {
            container.withDatabaseName("apex_office_upgrade");
            container.start();
            Flyway v10 = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations("classpath:db/migration/" + vendor)
                    .target("10")
                    .cleanDisabled(true)
                    .load();
            v10.migrate();
            try (Connection connection = v10.getConfiguration().getDataSource().getConnection();
                    Statement statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO office_document_info (tenant_id, platform, platform_document_id, "
                        + "document_type, title, owner_id, owner_name) VALUES (41, 'feishu', 'legacy-doc', 'DOC', "
                        + "'Legacy', 'owner', 'Owner')");
            }
            Flyway latest = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations("classpath:db/migration/" + vendor)
                    .cleanDisabled(true)
                    .load();
            // V11（文档收口）与其后的 V12（四张遗留表收口）一并执行。
            assertThat(latest.migrate().migrationsExecuted).isEqualTo(2);
            latest.validate();
            try (Connection connection =
                            latest.getConfiguration().getDataSource().getConnection();
                    Statement statement = connection.createStatement()) {
                try (ResultSet row = statement.executeQuery("SELECT tenant_id, tenant_code FROM office_document_info "
                        + "WHERE platform_document_id = 'legacy-doc'")) {
                    assertThat(row.next()).isTrue();
                    assertThat(row.getLong("tenant_id")).isEqualTo(41);
                    assertThat(row.getString("tenant_code")).isNull();
                }
                assertThat(scopedCount(connection, "41", "legacy-doc")).isZero();
                assertThat(scopedCount(connection, "041", "legacy-doc")).isZero();
                // Synthetic fixture with a known owner; no equivalent data repair is part of V11.
                assertThat(statement.executeUpdate("UPDATE office_document_info SET tenant_code = '041' "
                                + "WHERE platform_document_id = 'legacy-doc' AND tenant_code IS NULL"))
                        .isEqualTo(1);
                assertThat(scopedCount(connection, "041", "legacy-doc")).isEqualTo(1);
                assertThat(scopedCount(connection, "41", "legacy-doc")).isZero();
            }
        }
    }

    /**
     * 从 V11 升级到最新：四张遗留数值租户表的历史行原样保留，只有显式绑定了租户编码的行才进入租户查询。
     *
     * @param vendor 数据库类型（mysql / postgresql）
     * @throws Exception 连接或断言失败
     */
    @ParameterizedTest
    @ValueSource(strings = {"mysql", "postgresql"})
    void preservesLegacyNumericRowsOnUpgradeAndScopesOnlyBoundRows(String vendor) throws Exception {
        boolean mysql = vendor.equals("mysql");
        try (JdbcDatabaseContainer<?> container = vendor.equals("mysql")
                ? new MySQLContainer<>("mysql:9.0").withUsername("root")
                : new PostgreSQLContainer<>("postgres:15")) {
            container.withDatabaseName("apex_office_legacy_upgrade");
            container.start();
            Flyway v11 = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations("classpath:db/migration/" + vendor)
                    .target("11")
                    .cleanDisabled(true)
                    .load();
            v11.migrate();
            Map<String, Set<String>> indexesBefore = new HashMap<>();
            try (Connection connection = v11.getConfiguration().getDataSource().getConnection()) {
                for (String table : LEGACY_TABLES) {
                    indexesBefore.put(table, indexNames(connection, table, mysql));
                    // 升级前只有数值租户列：夹具确实是 V11 形态的历史行。
                    insertRow(connection, table, "tenant_id", 7100, "41", "legacy-upgrade");
                    assertThatThrownBy(() -> tenantCodeCount(connection, table, "41"))
                            .isInstanceOf(SQLException.class);
                }
            }

            Flyway latest = Flyway.configure()
                    .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                    .locations("classpath:db/migration/" + vendor)
                    .cleanDisabled(true)
                    .load();
            assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
            latest.validate();
            assertThat(latest.info().pending()).isEmpty();

            try (Connection connection =
                            latest.getConfiguration().getDataSource().getConnection();
                    Statement statement = connection.createStatement()) {
                for (String table : LEGACY_TABLES) {
                    try (ResultSet row = statement.executeQuery(
                            "SELECT tenant_id, tenant_code FROM " + table + " WHERE id = 7100")) {
                        assertThat(row.next()).isTrue();
                        // 历史数值原样保留，不推断、不回填租户编码。
                        assertThat(row.getLong("tenant_id")).isEqualTo(41L);
                        assertThat(row.wasNull()).isFalse();
                        assertThat(row.getString("tenant_code")).isNull();
                    }
                    // 既有索引全部保留，并新增租户编码索引。
                    assertThat(indexNames(connection, table, mysql))
                            .as("%s 表 %s 升级后的索引", vendor, table)
                            .containsAll(indexesBefore.get(table))
                            .containsAll(LEGACY_CODE_INDEXES.get(table));
                    // 未绑定：数字与租户编码相同也不进入租户查询。
                    assertThat(tenantCodeCount(connection, table, "41"))
                            .as("%s 表 %s 未绑定行不应可见", vendor, table)
                            .isZero();
                    assertThat(statement.executeUpdate("UPDATE " + table
                                    + " SET tenant_code = '41' WHERE id = 7100 AND tenant_code IS NULL"))
                            .isEqualTo(1);
                    assertThat(tenantCodeCount(connection, table, "41"))
                            .as("%s 表 %s 绑定后对本租户可见", vendor, table)
                            .isEqualTo(1);
                    assertThat(tenantCodeCount(connection, table, "041")).isZero();
                    // 新版本只写租户编码；回退到旧版本口径、只写数值的行仍被数据库接受。
                    insertRow(connection, table, "tenant_code", 7101, "default", "fresh-after-upgrade");
                    insertRow(connection, table, "tenant_id", 7102, "41", "old-writer");
                    assertThat(tenantCodeCount(connection, table, "default")).isEqualTo(1);
                    assertThat(tenantCodeCount(connection, table, "41")).isEqualTo(1);
                    // 两种租户标识都为空的行被拒绝。
                    assertThatThrownBy(() -> insertRow(connection, table, null, 7103, null, "orphan"))
                            .isInstanceOf(SQLException.class);
                }
                // 幂等键的租户内唯一性以 tenant_code 为准：同租户重复被拒，不同租户同键互不冲突。
                insertRow(connection, CANCEL_TABLE, "tenant_code", 7110, "041", "legacy-upgrade");
                assertThatThrownBy(
                                () -> insertRow(connection, CANCEL_TABLE, "tenant_code", 7111, "041", "legacy-upgrade"))
                        .isInstanceOf(SQLException.class);
                // 旧唯一键继续约束只带数值的行。
                assertThatThrownBy(() -> insertRow(connection, CANCEL_TABLE, "tenant_id", 7112, "41", "legacy-upgrade"))
                        .isInstanceOf(SQLException.class);
            }
        }
    }

    private static void verifyDocumentTenants(Connection connection, boolean mysql) throws Exception {
        String table = "office_document_info";
        for (String index : java.util.List.of(
                "tenant", "platform_doc", "owner", "parent", "title", "archived", "create_time", "tenant_code")) {
            assertThat(hasIndex(connection, table, "idx_office_document_" + index, mysql))
                    .isTrue();
        }
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO office_document_info "
                + "(tenant_code, platform, platform_document_id, document_type, title, owner_id, owner_name, "
                + "parent_folder_id) VALUES (?, 'feishu', 'same-doc', 'DOC', 'Scoped', 'owner', 'Owner', 'folder')")) {
            for (String tenant : java.util.List.of("default", "Acme", "acme", "41", "041")) {
                statement.setString(1, tenant);
                assertThat(statement.executeUpdate()).isEqualTo(1);
            }
        }
        for (String tenant : java.util.List.of("default", "Acme", "acme", "41", "041")) {
            assertThat(scopedCount(connection, tenant, "same-doc")).isEqualTo(1);
        }
        assertThat(scopedCount(connection, "ACME", "same-doc")).isZero();
        assertThat(scopedCount(connection, "41 ", "same-doc")).isZero();
    }

    private static void verifyRepositoryTenants(DataSource dataSource) {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setEnvironment(new Environment("office-it", new JdbcTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addInterceptor(new OfficeMybatisPlusConfig().mybatisPlusInterceptor());
        GlobalConfigUtils.setGlobalConfig(
                configuration, GlobalConfigUtils.defaults().setMetaObjectHandler(new AuditFieldFillHandler()));
        configuration.addMapper(DocumentInfoMapper.class);
        try (SqlSession session =
                new MybatisSqlSessionFactoryBuilder().build(configuration).openSession(true)) {
            var repository = new DocumentInfoRepositoryImpl(
                    session.getMapper(DocumentInfoMapper.class), Mappers.getMapper(DocumentInfoConverter.class));
            var tenant = TenantContext.withTenant("default");
            var otherTenant = TenantContext.withTenant("Acme");
            DocumentInfo document = DocumentInfo.builder()
                    .tenantCode("default")
                    .platform("feishu")
                    .platformDocumentId("repo-doc")
                    .documentType(DocumentType.DOC)
                    .title("Original")
                    .ownerId("repo-owner")
                    .ownerName("Owner")
                    .parentFolderId("repo-folder")
                    .versionNumber(0)
                    .deleted(false)
                    .build();
            var saved = repository.save(document).contextWrite(tenant).block(java.time.Duration.ofSeconds(5));
            assertThat(saved).isNotNull();
            assertThat(saved.getId()).isPositive();
            assertThat(saved.getTenantId()).isNull();
            var handler = new OfficeDocumentHandler(
                    new OfficeDocumentService(repository, java.util.Map.of()),
                    Mappers.getMapper(DocumentInfoAssembler.class),
                    new RequestHandlerUtil(null));
            var routes = new OfficeDocumentRouter(handler).officeDocumentRoutes();
            var client = WebTestClient.bindToRouterFunction(routes)
                    .webFilter((exchange, chain) -> chain.filter(exchange).contextWrite(tenant))
                    .build();
            client.get()
                    .uri("/api/office/documents/my?ownerId=repo-owner")
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath("$.data.length()")
                    .isEqualTo(1)
                    .jsonPath("$.data[0].tenantCode")
                    .isEqualTo("default")
                    .jsonPath("$.data[0].tenantId")
                    .doesNotExist();
            client.get()
                    .uri("/api/office/documents/folder?folderId=repo-folder")
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath("$.data[0].tenantCode")
                    .isEqualTo("default");

            StepVerifier.create(repository.findById(saved.getId()).contextWrite(otherTenant))
                    .verifyComplete();
            StepVerifier.create(repository.deleteById(saved.getId()).contextWrite(otherTenant))
                    .expectNext(false)
                    .verifyComplete();
            saved.setTenantCode("Acme");
            saved.setTitle("Must not be persisted");
            StepVerifier.create(repository.update(saved).contextWrite(otherTenant))
                    .expectError(com.apex.scaffold.common.exception.BusinessException.class)
                    .verify();
            StepVerifier.create(repository.findById(saved.getId()).contextWrite(tenant))
                    .assertNext(row -> {
                        assertThat(row.getTenantCode()).isEqualTo("default");
                        assertThat(row.getTitle()).isEqualTo("Original");
                    })
                    .verifyComplete();

            saved.setTenantCode("default");
            saved.setTitle("Updated");
            StepVerifier.create(repository.update(saved).contextWrite(tenant))
                    .assertNext(
                            updated -> assertThat(updated.getVersionNumber()).isEqualTo(1))
                    .verifyComplete();
            StepVerifier.create(repository.deleteById(saved.getId()).contextWrite(tenant))
                    .expectNext(true)
                    .verifyComplete();
            StepVerifier.create(repository.findById(saved.getId()).contextWrite(tenant))
                    .verifyComplete();
        }
    }

    private static int scopedCount(Connection connection, String tenant, String document) throws Exception {
        try (PreparedStatement query = connection.prepareStatement("SELECT COUNT(*) FROM office_document_info "
                + "WHERE tenant_code = ? AND platform_document_id = ? AND owner_id = 'owner' AND deleted = 0")) {
            query.setString(1, tenant);
            query.setString(2, document);
            try (ResultSet rows = query.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    private static void verifyMigrations(String vendor, JdbcDatabaseContainer<?> container) throws Exception {
        boolean mysql = vendor.equals("mysql");
        Flyway flyway = Flyway.configure()
                .dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
                .locations("classpath:db/migration/" + vendor)
                .baselineOnMigrate(false)
                .cleanDisabled(true)
                .validateMigrationNaming(true)
                .load();

        int executed = flyway.migrate().migrationsExecuted;
        assertThat(executed).as("%s 迁移版本数应覆盖 V1–V12", vendor).isGreaterThanOrEqualTo(12);
        flyway.validate();
        assertThat(flyway.info().pending()).isEmpty();

        verifyRepositoryTenants(flyway.getConfiguration().getDataSource());
        try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
            verifyDocumentTenants(connection, mysql);
            verifyLegacyTenantCodeColumns(connection, vendor, mysql);
            assertThat(tableExists(connection, CANCEL_TABLE)).as("V9 应创建撤销编排表").isTrue();
            assertThat(hasUniqueKey(connection, CANCEL_TABLE, "uk_off_approval_cancel_operation", mysql))
                    .as("幂等键唯一约束应真实存在")
                    .isTrue();
            assertThat(hasIndex(connection, CANCEL_TABLE, "idx_off_approval_cancel_operation_status", mysql))
                    .as("状态索引应真实存在")
                    .isTrue();
            assertThat(insertsWithoutPrimaryKey(connection, mysql))
                    .as("主键应由数据库生成（V10 自增修正生效）")
                    .isTrue();
            assertThat(defaultStatus(connection, mysql))
                    .as("status 默认值应为 PENDING")
                    .isEqualTo("PENDING");
        }
    }

    /**
     * 全新安装后的四张遗留表：租户编码列精确比较、数值列可空、无租户标识的行被拒绝。
     *
     * @param connection 数据库连接
     * @param vendor 数据库类型（用于断言文案）
     * @param mysql 是否 MySQL 方言
     * @throws Exception 连接或断言失败
     */
    private static void verifyLegacyTenantCodeColumns(Connection connection, String vendor, boolean mysql)
            throws Exception {
        for (String table : LEGACY_TABLES) {
            assertThat(columnNullable(connection, table, "tenant_id", mysql))
                    .as("%s 表 %s.tenant_id 应放宽为可空", vendor, table)
                    .isTrue();
            assertThat(columnNullable(connection, table, "tenant_code", mysql))
                    .as("%s 表 %s.tenant_code 允许历史行为空", vendor, table)
                    .isTrue();
            assertThat(columnLength(connection, table, "tenant_code", mysql))
                    .as("%s 表 %s.tenant_code 列宽", vendor, table)
                    .isEqualTo(64L);
            assertThat(indexNames(connection, table, mysql)).containsAll(LEGACY_CODE_INDEXES.get(table));
            assertThat(columnCollation(connection, table, "tenant_code", mysql))
                    .as("%s 表 %s.tenant_code 应为精确比较的排序规则", vendor, table)
                    .isEqualTo(mysql ? "utf8mb4_0900_bin" : "C");

            long id = 7000;
            for (String code : List.of("41", "041", "Acme", "acme", "default")) {
                insertRow(connection, table, "tenant_code", id++, code, "key-" + code);
            }
            // 历史数值行：数字与租户编码相同，但不进入任何租户编码查询。
            insertRow(connection, table, "tenant_id", id++, "41", "legacy-numeric");
            for (String code : List.of("41", "041", "Acme", "acme", "default")) {
                assertThat(tenantCodeCount(connection, table, code))
                        .as("%s 表 %s 租户编码 %s 应精确命中一行", vendor, table, code)
                        .isEqualTo(1);
            }
            for (String notMatching : List.of("ACME", "41 ", " 41", "4", "Default")) {
                assertThat(tenantCodeCount(connection, table, notMatching))
                        .as("%s 表 %s 不应匹配 %s", vendor, table, notMatching)
                        .isZero();
            }
            long orphanId = id;
            assertThatThrownBy(() -> insertRow(connection, table, null, orphanId, null, "orphan"))
                    .as("%s 表 %s 不允许两种租户标识都为空", vendor, table)
                    .isInstanceOf(SQLException.class);
        }
        // 同租户重复幂等键被拒，不同租户同键互不冲突；旧唯一键继续约束只带数值的行。
        insertRow(connection, CANCEL_TABLE, "tenant_code", 7200, "41", "shared-key");
        assertThatThrownBy(() -> insertRow(connection, CANCEL_TABLE, "tenant_code", 7201, "41", "shared-key"))
                .isInstanceOf(SQLException.class);
        insertRow(connection, CANCEL_TABLE, "tenant_code", 7202, "acme", "shared-key");
        insertRow(connection, CANCEL_TABLE, "tenant_id", 7203, "41", "legacy-shared-key");
        assertThatThrownBy(() -> insertRow(connection, CANCEL_TABLE, "tenant_id", 7204, "41", "legacy-shared-key"))
                .isInstanceOf(SQLException.class);
    }

    /** 四张由数值租户改为租户编码隔离的遗留表。 */
    private static final List<String> LEGACY_TABLES =
            List.of("office_calendar_event", "office_approval_process", CANCEL_TABLE, "office_message");

    /** 各表 V12 新增的租户编码索引名。 */
    private static final Map<String, Set<String>> LEGACY_CODE_INDEXES = Map.of(
            "office_calendar_event",
            Set.of("idx_office_calendar_tenant_code"),
            "office_approval_process",
            Set.of("idx_office_approval_tenant_code"),
            CANCEL_TABLE,
            Set.of(
                    "uk_off_approval_cancel_operation_code",
                    "idx_off_approval_cancel_operation_process_code",
                    "idx_off_approval_cancel_operation_status_code"),
            "office_message",
            Set.of("idx_office_message_tenant_code_status", "idx_office_message_tenant_code_platform"));

    /**
     * 各表写入一行所需的最小业务列。占位符：{@code %1$s} 为租户列片段，{@code %2$s} 为对应的取值占位符；
     * 第一个参数固定是主键，最后一个参数是各表的业务键（幂等键 / 流程实例 / 平台事件 / 内容）。
     */
    private static final Map<String, String> LEGACY_ROW_INSERTS = Map.of(
            "office_calendar_event",
            "INSERT INTO office_calendar_event (%1$splatform, platform_event_id, title, event_type, organizer_id, "
                    + "organizer_name, start_time, end_time) VALUES (%2$s'feishu', ?, 'fixture', 'MEETING', 'user', "
                    + "'fixture', TIMESTAMP '2030-05-01 09:00:00', TIMESTAMP '2030-05-01 10:00:00')",
            "office_approval_process",
            "INSERT INTO office_approval_process (%1$splatform, process_instance_id, status) "
                    + "VALUES (%2$s'feishu', ?, 'PENDING')",
            CANCEL_TABLE,
            "INSERT INTO off_approval_cancel_operation (%1$sprocess_instance_id, idempotency_key, status) "
                    + "VALUES (%2$s'legacy-process', ?, 'PENDING')",
            "office_message",
            "INSERT INTO office_message (%1$splatform, app_id, message_type, target_type, target_user_ids, content) "
                    + "VALUES (%2$s'feishu', 1, 'TEXT', 'USER', '[\"u1\"]', ?)");

    /**
     * 按指定租户列形态写入一行夹具。
     *
     * @param connection 数据库连接
     * @param table 目标表
     * @param tenantColumn {@code tenant_id}（历史数值形态）、{@code tenant_code}（新形态）或 {@code null}（不带租户）
     * @param id 主键
     * @param tenant 租户值；{@code tenantColumn} 为 {@code null} 时忽略
     * @param businessKey 业务键
     * @throws Exception 写入失败（用于断言数据库约束）
     */
    private static void insertRow(
            Connection connection, String table, String tenantColumn, long id, String tenant, String businessKey)
            throws Exception {
        String columns = tenantColumn == null ? "id, " : "id, " + tenantColumn + ", ";
        String values = tenantColumn == null ? "?, " : "?, ?, ";
        String sql = LEGACY_ROW_INSERTS.get(table).formatted(columns, values);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            int next = 2;
            if (tenantColumn != null) {
                if (tenantColumn.equals("tenant_id")) {
                    statement.setLong(next++, Long.parseLong(tenant));
                } else {
                    statement.setString(next++, tenant);
                }
            }
            statement.setString(next, businessKey);
            statement.executeUpdate();
        }
    }

    private static int tenantCodeCount(Connection connection, String table, String tenantCode) throws Exception {
        try (PreparedStatement query =
                connection.prepareStatement("SELECT COUNT(*) FROM " + table + " WHERE tenant_code = ?")) {
            query.setString(1, tenantCode);
            try (ResultSet rows = query.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    /** 列是否可空（两种方言的 information_schema.columns 同名字段）。 */
    private static boolean columnNullable(Connection connection, String table, String column, boolean mysql)
            throws Exception {
        return "YES".equals(columnMetadata(connection, table, column, "is_nullable", mysql));
    }

    /** 字符列声明宽度。 */
    private static long columnLength(Connection connection, String table, String column, boolean mysql)
            throws Exception {
        return Long.parseLong(columnMetadata(connection, table, column, "character_maximum_length", mysql));
    }

    /**
     * 列排序规则：MySQL 读取 {@code information_schema.columns.collation_name}，PostgreSQL 读取
     * {@code pg_collation.collcollate}（"C" 排序规则在各版本均为 C）。
     */
    private static String columnCollation(Connection connection, String table, String column, boolean mysql)
            throws Exception {
        String sql = mysql
                ? "SELECT collation_name FROM information_schema.columns WHERE table_schema = DATABASE() "
                        + "AND table_name = ? AND column_name = ?"
                : "SELECT c.collcollate FROM pg_attribute a JOIN pg_class cls ON cls.oid = a.attrelid "
                        + "JOIN pg_collation c ON c.oid = a.attcollation WHERE cls.relname = ? AND a.attname = ?";
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, table);
            query.setString(2, column);
            try (ResultSet rows = query.executeQuery()) {
                rows.next();
                return rows.getString(1);
            }
        }
    }

    private static String columnMetadata(
            Connection connection, String table, String column, String metadataColumn, boolean mysql) throws Exception {
        String sql = mysql
                ? "SELECT " + metadataColumn + " FROM information_schema.columns WHERE table_schema = DATABASE() "
                        + "AND table_name = ? AND column_name = ?"
                : "SELECT " + metadataColumn + " FROM information_schema.columns WHERE table_schema = current_schema() "
                        + "AND table_name = ? AND column_name = ?";
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, table);
            query.setString(2, column);
            try (ResultSet rows = query.executeQuery()) {
                rows.next();
                return rows.getString(1);
            }
        }
    }

    /** 指定表的全部索引名（含主键与唯一索引）。 */
    private static Set<String> indexNames(Connection connection, String table, boolean mysql) throws Exception {
        String sql = mysql
                ? "SELECT DISTINCT index_name FROM information_schema.statistics WHERE table_schema = DATABASE() "
                        + "AND table_name = ?"
                : "SELECT indexname FROM pg_indexes WHERE schemaname = current_schema() AND tablename = ?";
        Set<String> names = new LinkedHashSet<>();
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, table);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    names.add(rows.getString(1));
                }
            }
        }
        return names;
    }

    /** 表是否存在。 */
    private static boolean tableExists(Connection connection, String table) throws Exception {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(
                        "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = '" + table + "'")) {
            rows.next();
            return rows.getInt(1) >= 1;
        }
    }

    /**
     * 指定唯一约束/唯一索引是否存在。
     *
     * <p>PG 侧 V9/V10 以 {@code CREATE UNIQUE INDEX} 建唯一性（未建 constraint），因此必须查
     * {@code pg_indexes}；{@code pg_constraint} 只覆盖显式 {@code UNIQUE} 约束，查它会误判缺失。
     */
    private static boolean hasUniqueKey(Connection connection, String table, String name, boolean mysql)
            throws Exception {
        String sql = mysql
                ? "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics WHERE table_name = '" + table
                        + "' AND index_name = '" + name + "'"
                : "SELECT COUNT(*) FROM pg_indexes WHERE tablename = '" + table + "' AND indexname = '" + name + "'";
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getInt(1) >= 1;
        }
    }

    /** 指定普通索引是否存在（PG 的唯一约束同时建索引，普通索引用 pg_indexes）。 */
    private static boolean hasIndex(Connection connection, String table, String name, boolean mysql) throws Exception {
        String sql = mysql
                ? "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics WHERE table_name = '" + table
                        + "' AND index_name = '" + name + "'"
                : "SELECT COUNT(*) FROM pg_indexes WHERE tablename = '" + table + "' AND indexname = '" + name + "'";
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getInt(1) >= 1;
        }
    }

    /**
     * 以省略主键的插入验证自增：MySQL 需 {@code AUTO_INCREMENT}，PostgreSQL 需序列默认值。
     * 插入后回读主键非空即视为通过；异常向上抛出以暴露真实 DDL 缺陷。
     */
    private static boolean insertsWithoutPrimaryKey(Connection connection, boolean mysql) throws Exception {
        String insert = "INSERT INTO " + CANCEL_TABLE
                + " (tenant_id, process_instance_id, idempotency_key, status) VALUES (1, 'PI-V10', 'idem-v10', 'PENDING')";
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(insert);
        }
        String select = "SELECT id FROM " + CANCEL_TABLE + " WHERE idempotency_key = 'idem-v10'";
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(select)) {
            return rows.next() && rows.getLong(1) > 0;
        }
    }

    /** 读取 status 列默认值（MySQL 为 COLUMN_DEFAULT，PG 为 column_default 的引号包裹值）。 */
    private static String defaultStatus(Connection connection, boolean mysql) throws Exception {
        String sql = mysql
                ? "SELECT column_default FROM information_schema.columns WHERE table_name = '" + CANCEL_TABLE
                        + "' AND column_name = 'status'"
                : "SELECT column_default FROM information_schema.columns WHERE table_name = '" + CANCEL_TABLE
                        + "' AND column_name = 'status'";
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            String value = rows.getString(1);
            return value == null ? null : value.replace("'", "").replace("::character varying", "");
        }
    }
}
