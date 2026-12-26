package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseStatus;
import com.apex.scaffold.domain.repository.SchemaReleaseRepository;
import com.apex.scaffold.infrastructure.persistence.converter.SchemaReleasePoConverter;
import com.apex.scaffold.infrastructure.persistence.mapper.SchemaReleaseMapper;
import com.apex.scaffold.infrastructure.persistence.po.SchemaReleasePO;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * {@link SchemaReleaseRepository} 的 MyBatis-Plus 实现。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class SchemaReleaseRepositoryImpl implements SchemaReleaseRepository {

    /** 发布快照 Mapper。 */
    private final SchemaReleaseMapper schemaReleaseMapper;

    /** 发布快照转换器。 */
    private final SchemaReleasePoConverter converter;

    @Override
    public Mono<Integer> maxReleaseVersion(String tenantId, String schemaType, String schemaCode) {
        return Mono.fromCallable(() -> schemaReleaseMapper.maxReleaseVersion(tenantId, schemaType, schemaCode))
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> insert(SchemaReleaseEntity entity) {
        return Mono.fromCallable(() -> {
                    SchemaReleasePO po = converter.toPo(entity);
                    if (po.getCreateTime() == null) {
                        po.setCreateTime(LocalDateTime.now());
                    }
                    if (po.getPublishedTime() == null) {
                        po.setPublishedTime(LocalDateTime.now());
                    }
                    int rows = schemaReleaseMapper.insert(po);
                    entity.setId(po.getId());
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> deactivateActive(String tenantId, String schemaType, String schemaCode) {
        return Mono.fromCallable(() -> schemaReleaseMapper.deactivateActive(
                        tenantId, schemaType, schemaCode, SchemaReleaseStatus.INACTIVE.name()))
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<SchemaReleaseEntity> findActive(String tenantId, String schemaType, String schemaCode) {
        return Mono.fromCallable(() -> schemaReleaseMapper.selectOne(ConditionUtil.lambda(SchemaReleasePO.class)
                        .eq(SchemaReleasePO::getTenantId, tenantId)
                        .eq(SchemaReleasePO::getSchemaType, schemaType)
                        .eq(SchemaReleasePO::getSchemaCode, schemaCode)
                        .eq(SchemaReleasePO::getStatus, SchemaReleaseStatus.ACTIVE.name())
                        .last("LIMIT 1")))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(converter.toEntity(po)));
    }

    @Override
    public Mono<List<SchemaReleaseEntity>> findActiveList(String tenantId, String schemaType) {
        return Mono.fromCallable(() -> schemaReleaseMapper.selectList(ConditionUtil.lambda(SchemaReleasePO.class)
                        .eq(SchemaReleasePO::getTenantId, tenantId)
                        .eq(SchemaReleasePO::getSchemaType, schemaType)
                        .eq(SchemaReleasePO::getStatus, SchemaReleaseStatus.ACTIVE.name())
                        .orderByDesc(SchemaReleasePO::getPublishedTime)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .map(converter::toEntityList);
    }

    @Override
    public Mono<List<SchemaReleaseEntity>> listReleases(String tenantId, String schemaType, String schemaCode) {
        return Mono.fromCallable(() -> schemaReleaseMapper.selectList(ConditionUtil.lambda(SchemaReleasePO.class)
                        .eq(SchemaReleasePO::getTenantId, tenantId)
                        .eq(SchemaReleasePO::getSchemaType, schemaType)
                        .eq(SchemaReleasePO::getSchemaCode, schemaCode)
                        .orderByDesc(SchemaReleasePO::getReleaseVersion)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .map(converter::toEntityList);
    }

    @Override
    public Mono<SchemaReleaseEntity> findByVersion(
            String tenantId, String schemaType, String schemaCode, Integer releaseVersion) {
        return Mono.fromCallable(() -> schemaReleaseMapper.selectOne(ConditionUtil.lambda(SchemaReleasePO.class)
                        .eq(SchemaReleasePO::getTenantId, tenantId)
                        .eq(SchemaReleasePO::getSchemaType, schemaType)
                        .eq(SchemaReleasePO::getSchemaCode, schemaCode)
                        .eq(SchemaReleasePO::getReleaseVersion, releaseVersion)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(converter.toEntity(po)));
    }

    @Override
    public Mono<Boolean> existsActive(String tenantId, String schemaType, String schemaCode) {
        return Mono.fromCallable(() -> {
                    Long count = schemaReleaseMapper.selectCount(ConditionUtil.lambda(SchemaReleasePO.class)
                            .eq(SchemaReleasePO::getTenantId, tenantId)
                            .eq(SchemaReleasePO::getSchemaType, schemaType)
                            .eq(SchemaReleasePO::getSchemaCode, schemaCode)
                            .eq(SchemaReleasePO::getStatus, SchemaReleaseStatus.ACTIVE.name()));
                    return count != null && count > 0;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }
}
