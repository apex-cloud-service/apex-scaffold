package com.apex.scaffold.officeservice.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.office.infrastructure.config.AuditFieldFillHandler;
import com.apex.scaffold.office.infrastructure.config.OfficeMybatisPlusConfig;
import com.apex.scaffold.office.off.domain.entity.OffMessageEntity;
import com.apex.scaffold.office.off.domain.repository.OffMessageRepository;
import com.apex.scaffold.office.off.infrastructure.persistence.converter.OffMessagePoConverter;
import com.apex.scaffold.office.off.infrastructure.persistence.mapper.OffMessageMapper;
import com.apex.scaffold.office.off.infrastructure.persistence.mapper.OffMessageRecipientMapper;
import com.apex.scaffold.office.off.infrastructure.persistence.repository.OffMessageRepositoryImpl;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.util.List;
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
 * 以真实站内信表和 Mapper 验证未读分页：未读条件在数据库侧生效后再分页。
 *
 * <p>修复前的口径是先取收件箱第一页、再在应用层过滤未读；未读消息集中在收件箱靠后位置时，
 * 第一页全是已读，得到的条目少于上限甚至为空。
 *
 * @author Apex Team
 * @since 1.3.2
 */
@DisplayName("站内信未读分页")
class OffMessageUnreadPagingTest {
    private static final long RECIPIENT = 7L;
    private static final long OTHER_RECIPIENT = 8L;

    @Test
    @DisplayName("未读集中在收件箱尾页时仍能取满一页未读")
    void returnsFullPageOfUnreadWhenUnreadSitsAtTheTailOfTheInbox() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var jdbc = new JdbcTemplate(source);
            // 收件箱按接收记录倒序：最新的 6 封已读，最早的 3 封未读，位于尾页。
            for (int i = 1; i <= 9; i++) {
                deliver(jdbc, i, RECIPIENT, i >= 4);
            }
            // 其他收件人的未读与已逻辑删除的接收记录都不属于本收件人。
            deliver(jdbc, 10, OTHER_RECIPIENT, false);
            deliver(jdbc, 11, RECIPIENT, false);
            jdbc.update("UPDATE off_message_recipient SET deleted = 1 WHERE message_id = 11");
            OffMessageRepository repository = repository(source);

            // 修复前的口径：收件箱第一页全是已读，应用层过滤后得不到任何未读。
            StepVerifier.create(inboxIds(repository, 1))
                    .assertNext(ids -> assertThat(ids).containsExactly(9L, 8L, 7L))
                    .verifyComplete();

            // 未读条件先在数据库侧生效，再分页：取满一页未读。
            StepVerifier.create(unreadIds(repository, 1))
                    .assertNext(ids -> assertThat(ids).containsExactly(3L, 2L, 1L))
                    .verifyComplete();
            StepVerifier.create(unreadIds(repository, 2))
                    .assertNext(ids -> assertThat(ids).isEmpty())
                    .verifyComplete();
        }
    }

    @Test
    @DisplayName("全部未读时按页取满，全部已读时为空")
    void returnsFullPagesWhenAllUnreadAndNothingWhenAllRead() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        try (var keepAlive = source.getConnection()) {
            new ResourceDatabasePopulator(new ClassPathResource("db/basic-schema.sql")).execute(source);
            var jdbc = new JdbcTemplate(source);
            OffMessageRepository repository = repository(source);

            for (int i = 1; i <= 5; i++) {
                deliver(jdbc, i, RECIPIENT, false);
            }
            StepVerifier.create(unreadIds(repository, 1))
                    .assertNext(ids -> assertThat(ids).hasSize(3))
                    .verifyComplete();
            StepVerifier.create(unreadIds(repository, 2))
                    .assertNext(ids -> assertThat(ids).hasSize(2))
                    .verifyComplete();

            jdbc.update("UPDATE off_message_recipient SET read_status = 1 WHERE recipient_id = ?", RECIPIENT);
            StepVerifier.create(unreadIds(repository, 1))
                    .assertNext(ids -> assertThat(ids).isEmpty())
                    .verifyComplete();
            StepVerifier.create(inboxIds(repository, 1))
                    .assertNext(ids -> assertThat(ids).hasSize(3))
                    .verifyComplete();
        }
    }

    private static reactor.core.publisher.Mono<List<Long>> inboxIds(OffMessageRepository repository, int page) {
        return repository
                .findByRecipientId(RECIPIENT, page, 3)
                .map(OffMessageEntity::getId)
                .collectList();
    }

    private static reactor.core.publisher.Mono<List<Long>> unreadIds(OffMessageRepository repository, int page) {
        return repository
                .findUnreadByRecipientId(RECIPIENT, page, 3)
                .map(OffMessageEntity::getId)
                .collectList();
    }

    /** 写入一封消息及其接收记录；发送时间随编号递增，收件箱按发送时间倒序。 */
    private static void deliver(JdbcTemplate jdbc, int index, long recipientId, boolean read) {
        jdbc.update(
                "INSERT INTO off_message (id, message_code, subject, content, message_type, sender_id, send_time, tenant_id) "
                        + "VALUES (?, ?, ?, '内容', 'NOTICE', 1, TIMESTAMPADD(MINUTE, ?, TIMESTAMP '2026-12-01 09:00:00'), 't1')",
                index,
                "MSG-" + index,
                "主题" + index,
                index);
        jdbc.update(
                "INSERT INTO off_message_recipient (message_id, recipient_id, read_status, tenant_id) VALUES (?, ?, ?, 't1')",
                index,
                recipientId,
                read);
    }

    private static OffMessageRepository repository(DriverManagerDataSource source) throws Exception {
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setGlobalConfig(GlobalConfigUtils.defaults().setMetaObjectHandler(new AuditFieldFillHandler()));
        factory.setPlugins(new OfficeMybatisPlusConfig().mybatisPlusInterceptor());
        var sessions = factory.getObject();
        sessions.getConfiguration().addMapper(OffMessageMapper.class);
        sessions.getConfiguration().addMapper(OffMessageRecipientMapper.class);
        var template = new SqlSessionTemplate(sessions);
        return new OffMessageRepositoryImpl(
                template.getMapper(OffMessageMapper.class),
                template.getMapper(OffMessageRecipientMapper.class),
                Mappers.getMapper(OffMessagePoConverter.class));
    }
}
