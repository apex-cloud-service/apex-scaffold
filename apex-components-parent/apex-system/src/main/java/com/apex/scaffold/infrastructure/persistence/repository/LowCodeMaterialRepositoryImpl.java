package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.model.lowcode.LowCodeMaterialEntity;
import com.apex.scaffold.domain.repository.LowCodeMaterialRepository;
import com.apex.scaffold.infrastructure.persistence.converter.LowCodeMaterialPoConverter;
import com.apex.scaffold.infrastructure.persistence.mapper.LowCodeMaterialMapper;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeMaterialPO;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * 低代码物料注册仓储实现。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class LowCodeMaterialRepositoryImpl implements LowCodeMaterialRepository {

    /** 物料 Mapper。 */
    private final LowCodeMaterialMapper lowCodeMaterialMapper;

    /** 物料转换器。 */
    private final LowCodeMaterialPoConverter converter;

    @Override
    public Mono<List<LowCodeMaterialEntity>> findPublished(String tenantId) {
        return Mono.fromCallable(() -> lowCodeMaterialMapper.selectList(ConditionUtil.lambda(LowCodeMaterialPO.class)
                        .eq(LowCodeMaterialPO::getTenantId, tenantId)
                        .eq(LowCodeMaterialPO::getStatus, 1)
                        .orderByAsc(LowCodeMaterialPO::getCode)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .map(converter::toEntityList);
    }

    @Override
    public Mono<Boolean> existsPublishedCode(String tenantId, String code) {
        return Mono.fromCallable(() -> lowCodeMaterialMapper.selectCount(ConditionUtil.lambda(LowCodeMaterialPO.class)
                                .eq(LowCodeMaterialPO::getTenantId, tenantId)
                                .eq(LowCodeMaterialPO::getCode, code)
                                .eq(LowCodeMaterialPO::getStatus, 1))
                        > 0)
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }
}
