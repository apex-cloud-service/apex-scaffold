package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataFieldEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataRelationEntity;
import com.apex.scaffold.domain.repository.LowCodeDataModelRepository;
import com.apex.scaffold.infrastructure.persistence.converter.LowCodeDataModelPoConverter;
import com.apex.scaffold.infrastructure.persistence.mapper.LowCodeDataFieldMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.LowCodeDataModelMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.LowCodeDataRelationMapper;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataFieldPO;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataModelPO;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataRelationPO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * 低代码数据模型元数据仓储实现。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class LowCodeDataModelRepositoryImpl implements LowCodeDataModelRepository {

    /** 模型 Mapper。 */
    private final LowCodeDataModelMapper modelMapper;

    /** 字段 Mapper。 */
    private final LowCodeDataFieldMapper fieldMapper;

    /** 关系 Mapper。 */
    private final LowCodeDataRelationMapper relationMapper;

    /** 转换器。 */
    private final LowCodeDataModelPoConverter converter;

    @Override
    public Mono<LowCodeDataModelEntity> findById(Long id) {
        return Mono.fromCallable(() -> loadDetail(modelMapper.selectById(id)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(entity -> entity == null ? Mono.empty() : Mono.just(entity));
    }

    @Override
    public Mono<LowCodeDataModelEntity> findByCode(String tenantId, String code) {
        return Mono.fromCallable(() -> modelMapper.selectOne(ConditionUtil.lambda(LowCodeDataModelPO.class)
                        .eq(LowCodeDataModelPO::getTenantId, tenantId)
                        .eq(LowCodeDataModelPO::getCode, code)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .map(this::loadDetail)
                .flatMap(entity -> entity == null ? Mono.empty() : Mono.just(entity));
    }

    @Override
    public Mono<PageResponse<LowCodeDataModelEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize) {
        return Mono.fromCallable(() -> {
                    Page<LowCodeDataModelPO> page = new Page<>(pageNum, pageSize);
                    var wrapper = ConditionUtil.lambda(LowCodeDataModelPO.class)
                            .eq(LowCodeDataModelPO::getTenantId, tenantId)
                            .eq(status != null, LowCodeDataModelPO::getStatus, status)
                            .orderByDesc(LowCodeDataModelPO::getCreateTime);
                    if (keyword != null && !keyword.isBlank()) {
                        wrapper.and(w -> w.like(LowCodeDataModelPO::getCode, keyword)
                                .or()
                                .like(LowCodeDataModelPO::getName, keyword));
                    }
                    modelMapper.selectPage(page, wrapper);
                    return PageResponse.of(
                            converter.toEntityList(page.getRecords()), page.getTotal(), pageNum, pageSize);
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<List<LowCodeDataModelEntity>> findAllWithDetails(String tenantId) {
        return Mono.fromCallable(() -> {
                    List<LowCodeDataModelPO> models =
                            modelMapper.selectList(ConditionUtil.lambda(LowCodeDataModelPO.class)
                                    .eq(LowCodeDataModelPO::getTenantId, tenantId)
                                    .orderByAsc(LowCodeDataModelPO::getId));
                    return models.stream().map(this::loadDetail).toList();
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> insert(LowCodeDataModelEntity entity) {
        return Mono.fromCallable(() -> {
                    LowCodeDataModelPO po = converter.toPo(entity);
                    int rows = modelMapper.insert(po);
                    if (rows > 0) {
                        entity.setId(po.getId());
                        replaceChildren(entity);
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> updateById(LowCodeDataModelEntity entity) {
        return Mono.fromCallable(() -> {
                    LowCodeDataModelPO po = converter.toPo(entity);
                    int rows = modelMapper.updateById(po);
                    if (rows > 0) {
                        if (po.getVersion() != null) {
                            entity.setLockVersion(po.getVersion());
                        }
                        replaceChildren(entity);
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Integer> deleteById(Long id) {
        return Mono.fromCallable(() -> {
                    int rows = modelMapper.softDeleteById(id);
                    fieldMapper.deleteByModelId(id);
                    relationMapper.deleteByModelId(id);
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 加载模型主表对应的字段与关系明细。
     *
     * @param po 模型持久化对象
     * @return 带明细的模型实体，po 为空时返回 {@code null}
     */
    private LowCodeDataModelEntity loadDetail(LowCodeDataModelPO po) {
        if (po == null) {
            return null;
        }
        LowCodeDataModelEntity entity = converter.toEntity(po);
        List<LowCodeDataFieldPO> fieldPos = fieldMapper.selectList(Wrappers.<LowCodeDataFieldPO>lambdaQuery()
                .eq(LowCodeDataFieldPO::getModelId, po.getId())
                .orderByAsc(LowCodeDataFieldPO::getSort)
                .orderByAsc(LowCodeDataFieldPO::getId));
        List<LowCodeDataRelationPO> relationPos =
                relationMapper.selectList(Wrappers.<LowCodeDataRelationPO>lambdaQuery()
                        .eq(LowCodeDataRelationPO::getModelId, po.getId())
                        .orderByAsc(LowCodeDataRelationPO::getId));
        entity.setFields(converter.fieldToEntityList(fieldPos));
        entity.setRelations(converter.relationToEntityList(relationPos));
        return entity;
    }

    /**
     * 整体替换模型的字段与关系子表数据。
     *
     * @param entity 模型实体
     */
    private void replaceChildren(LowCodeDataModelEntity entity) {
        Long modelId = entity.getId();
        fieldMapper.deleteByModelId(modelId);
        relationMapper.deleteByModelId(modelId);
        List<LowCodeDataFieldEntity> fields = entity.getFields();
        if (fields != null) {
            for (int i = 0; i < fields.size(); i++) {
                LowCodeDataFieldEntity field = fields.get(i);
                field.setModelId(modelId);
                if (field.getSort() == null) {
                    field.setSort(i);
                }
                if (field.getNullable() == null) {
                    field.setNullable(Boolean.FALSE);
                }
                if (field.getIndexed() == null) {
                    field.setIndexed(Boolean.FALSE);
                }
                LowCodeDataFieldPO po = converter.fieldToPo(field);
                fieldMapper.insert(po);
                field.setId(po.getId());
            }
        }
        List<LowCodeDataRelationEntity> relations = entity.getRelations();
        if (relations != null) {
            for (LowCodeDataRelationEntity relation : relations) {
                relation.setModelId(modelId);
                LowCodeDataRelationPO po = converter.relationToPo(relation);
                relationMapper.insert(po);
                relation.setId(po.getId());
            }
        }
    }
}
