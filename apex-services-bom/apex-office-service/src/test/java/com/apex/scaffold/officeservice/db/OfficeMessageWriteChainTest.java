package com.apex.scaffold.officeservice.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.office.domain.message.MessageTarget;
import com.apex.scaffold.office.domain.message.MessageType;
import com.apex.scaffold.office.domain.message.OfficeMessage;
import com.apex.scaffold.office.domain.message.TextMessageContent;
import com.apex.scaffold.office.infrastructure.config.AuditFieldFillHandler;
import com.apex.scaffold.office.infrastructure.config.OfficeMybatisPlusConfig;
import com.apex.scaffold.office.infrastructure.persistence.converter.OfficeMessageConverter;
import com.apex.scaffold.office.infrastructure.persistence.mapper.OfficeMessageMapper;
import com.apex.scaffold.office.infrastructure.persistence.repository.OfficeMessageRepositoryImpl;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import reactor.test.StepVerifier;

/**
 * 平台消息写入链回归（BE-108）：真实 H2 表上的 {@code save → updateStatus} 全链路。
 *
 * <p>修复前的两处缺陷让这条链不可用：{@code office_message.app_id} 非空而实体没有该字段，
 * 插入即失败；插入后不回填库生成的 {@code version}，{@code updateStatus} 的乐观锁条件恒不命中
 * 并抛「消息状态更新冲突」。本测试同时固定这两点。
 *
 * @author Apex Team
 * @since 1.3.2
 */
@DisplayName("平台消息写入链")
class OfficeMessageWriteChainTest {
    private static final String TENANT = "default";
    private static final long APP_ID = 77L;

    @Test
    @DisplayName("保存后可按 version 更新状态，且租户编码落在 tenant_code、历史数值列为空")
    void savesThenUpdatesStatusThroughOptimisticLock() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var jdbc = new JdbcTemplate(source);
            var repository = repository(source);
            var scope = TenantContext.withTenant(TENANT);

            // 仓储只接受已带归属的实体；服务层会用可信租户赋值，这里直接调用需显式给出。
            OfficeMessage pending = OfficeMessage.builder()
                    .tenantCode(TENANT)
                    .platform(com.apex.scaffold.office.domain.OfficePlatform.FEISHU)
                    .appId(APP_ID)
                    .messageType(MessageType.TEXT)
                    .target(MessageTarget.builder()
                            .targetType("USER")
                            .userIds(java.util.List.of("u1"))
                            .build())
                    .content(TextMessageContent.builder().text("hello").build())
                    .sendStatus("PENDING")
                    .retryCount(0)
                    .build();

            OfficeMessage saved = repository.save(pending).contextWrite(scope).block();
            assertThat(saved).isNotNull();
            assertThat(saved.getId()).isPositive();
            // 关键：插入后版本已回填，否则下一步 CAS 恒不命中。
            assertThat(saved.getVersion()).isNotNull();
            assertThat(saved.getTenantCode()).isEqualTo(TENANT);

            assertThat(jdbc.queryForObject(
                            "SELECT tenant_code FROM office_message WHERE id = ?", String.class, saved.getId()))
                    .isEqualTo(TENANT);
            assertThat(jdbc.queryForObject(
                            "SELECT tenant_id FROM office_message WHERE id = ?", Long.class, saved.getId()))
                    .isNull();
            assertThat(jdbc.queryForObject("SELECT app_id FROM office_message WHERE id = ?", Long.class, saved.getId()))
                    .isEqualTo(APP_ID);

            saved.markAsSent("platform-msg-1");
            StepVerifier.create(repository.updateStatus(saved).contextWrite(scope))
                    .assertNext(updated -> {
                        assertThat(updated.getSendStatus()).isEqualTo("SUCCESS");
                        assertThat(updated.getPlatformMessageId()).isEqualTo("platform-msg-1");
                        assertThat(updated.getVersion()).isEqualTo(saved.getVersion() + 1);
                    })
                    .verifyComplete();

            assertThat(jdbc.queryForObject(
                            "SELECT send_status FROM office_message WHERE id = ?", String.class, saved.getId()))
                    .isEqualTo("SUCCESS");
        }
    }

    @Test
    @DisplayName("缺少 app_id 时数据库拒绝写入，不再静默产生不可用记录")
    void rejectsRowWithoutApplicationId() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var repository = repository(source);

            OfficeMessage withoutApp = OfficeMessage.builder()
                    .tenantCode(TENANT)
                    .platform(com.apex.scaffold.office.domain.OfficePlatform.FEISHU)
                    .messageType(MessageType.TEXT)
                    .target(MessageTarget.builder()
                            .targetType("USER")
                            .userIds(java.util.List.of("u1"))
                            .build())
                    .content(TextMessageContent.builder().text("hello").build())
                    .sendStatus("PENDING")
                    .build();

            // 数据库非空约束拒绝：不静默产生一条没有应用归属的记录。
            StepVerifier.create(repository.save(withoutApp).contextWrite(TenantContext.withTenant(TENANT)))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class))
                    .verify();
        }
    }

    private static OfficeMessageRepositoryImpl repository(DriverManagerDataSource source) throws Exception {
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setGlobalConfig(GlobalConfigUtils.defaults().setMetaObjectHandler(new AuditFieldFillHandler()));
        // 生产环境由 OfficeMybatisPlusConfig 注册乐观锁与分页插件；不装插件时 @Version 不参与更新，
        // 「版本回填」这条缺陷不会被捕获。
        factory.setPlugins(new OfficeMybatisPlusConfig().mybatisPlusInterceptor());
        var sessions = factory.getObject();
        sessions.getConfiguration().addMapper(OfficeMessageMapper.class);
        return new OfficeMessageRepositoryImpl(
                new SqlSessionTemplate(sessions).getMapper(OfficeMessageMapper.class),
                Mappers.getMapper(OfficeMessageConverter.class),
                org.mockito.Mockito.mock(com.apex.scaffold.common.scheduler.BlockingIoSchedulers.class));
    }
}
