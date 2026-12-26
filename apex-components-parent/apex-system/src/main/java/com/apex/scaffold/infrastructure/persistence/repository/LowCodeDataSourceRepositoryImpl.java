package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.LowCodeDataSourceRepository;
import com.apex.scaffold.infrastructure.persistence.converter.LowCodeDataSourcePoConverter;
import com.apex.scaffold.infrastructure.persistence.mapper.LowCodeDataSourceMapper;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataSourcePO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * 低代码数据源注册仓储实现。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class LowCodeDataSourceRepositoryImpl implements LowCodeDataSourceRepository {

    /** 数据源 Mapper。 */
    private final LowCodeDataSourceMapper lowCodeDataSourceMapper;

    /** 数据源转换器。 */
    private final LowCodeDataSourcePoConverter converter;

    @Override
    public Mono<LowCodeDataSourceEntity> findById(Long id) {
        return Mono.fromCallable(() -> lowCodeDataSourceMapper.selectById(id))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(converter.toEntity(po)));
    }

    @Override
    public Mono<LowCodeDataSourceEntity> findByCode(String code) {
        return Mono.fromCallable(() -> lowCodeDataSourceMapper.selectOne(
                        ConditionUtil.lambda(LowCodeDataSourcePO.class).eq(LowCodeDataSourcePO::getCode, code)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(converter.toEntity(po)));
    }

    @Override
    public Mono<LowCodeDataSourceEntity> findPublishedByCode(String tenantId, String code) {
        return Mono.fromCallable(() -> lowCodeDataSourceMapper.selectOne(ConditionUtil.lambda(LowCodeDataSourcePO.class)
                        .eq(LowCodeDataSourcePO::getTenantId, tenantId)
                        .eq(LowCodeDataSourcePO::getCode, code)
                        .eq(LowCodeDataSourcePO::getStatus, SchemaStatus.PUBLISHED.getCode())))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(converter.toEntity(po)));
    }

    @Override
    public Mono<PageResponse<LowCodeDataSourceEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize) {
        return Mono.fromCallable(() -> {
                    Page<LowCodeDataSourcePO> page = new Page<>(pageNum, pageSize);
                    var wrapper = ConditionUtil.lambda(LowCodeDataSourcePO.class)
                            .eq(LowCodeDataSourcePO::getTenantId, tenantId)
                            .eq(status != null, LowCodeDataSourcePO::getStatus, status)
                            .orderByDesc(LowCodeDataSourcePO::getCreateTime);
                    if (keyword != null && !keyword.isBlank()) {
                        wrapper.and(w -> w.like(LowCodeDataSourcePO::getCode, keyword)
                                .or()
                                .like(LowCodeDataSourcePO::getName, keyword));
                    }
                    lowCodeDataSourceMapper.selectPage(page, wrapper);
                    return PageResponse.of(
                            converter.toEntityList(page.getRecords()), page.getTotal(), pageNum, pageSize);
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> insert(LowCodeDataSourceEntity entity) {
        return Mono.fromCallable(() -> {
                    LowCodeDataSourcePO po = converter.toPo(entity);
                    int rows = lowCodeDataSourceMapper.insert(po);
                    if (rows > 0) {
                        entity.setId(po.getId());
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> updateById(LowCodeDataSourceEntity entity) {
        return Mono.fromCallable(() -> {
                    LowCodeDataSourcePO po = converter.toPo(entity);
                    int rows = lowCodeDataSourceMapper.updateById(po);
                    if (rows > 0 && po.getVersion() != null) {
                        entity.setLockVersion(po.getVersion());
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> deleteById(Long id) {
        return Mono.fromCallable(() -> lowCodeDataSourceMapper.softDeleteById(id))
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }
}
