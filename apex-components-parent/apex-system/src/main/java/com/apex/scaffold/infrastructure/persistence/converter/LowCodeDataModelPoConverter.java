package com.apex.scaffold.infrastructure.persistence.converter;

import com.apex.scaffold.domain.model.lowcode.LowCodeDataFieldEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataRelationEntity;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataFieldPO;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataModelPO;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataRelationPO;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码数据模型实体与持久化对象转换器。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface LowCodeDataModelPoConverter {

    /**
     * 模型实体转持久化对象。
     *
     * @param entity 模型实体
     * @return 模型持久化对象
     */
    LowCodeDataModelPO toPo(LowCodeDataModelEntity entity);

    /**
     * 模型持久化对象转实体。
     *
     * @param po 模型持久化对象
     * @return 模型实体
     */
    LowCodeDataModelEntity toEntity(LowCodeDataModelPO po);

    /**
     * 模型持久化对象列表转实体列表。
     *
     * @param pos 持久化对象列表
     * @return 实体列表
     */
    List<LowCodeDataModelEntity> toEntityList(List<LowCodeDataModelPO> pos);

    /**
     * 字段实体转持久化对象。
     *
     * @param entity 字段实体
     * @return 字段持久化对象
     */
    @Mapping(source = "type", target = "fieldType")
    @Mapping(source = "length", target = "fieldLength")
    @Mapping(source = "precision", target = "fieldPrecision")
    LowCodeDataFieldPO fieldToPo(LowCodeDataFieldEntity entity);

    /**
     * 字段持久化对象转实体。
     *
     * @param po 字段持久化对象
     * @return 字段实体
     */
    @Mapping(source = "fieldType", target = "type")
    @Mapping(source = "fieldLength", target = "length")
    @Mapping(source = "fieldPrecision", target = "precision")
    LowCodeDataFieldEntity fieldToEntity(LowCodeDataFieldPO po);

    /**
     * 字段持久化对象列表转实体列表。
     *
     * @param pos 字段持久化对象列表
     * @return 字段实体列表
     */
    List<LowCodeDataFieldEntity> fieldToEntityList(List<LowCodeDataFieldPO> pos);

    /**
     * 关系实体转持久化对象。
     *
     * @param entity 关系实体
     * @return 关系持久化对象
     */
    LowCodeDataRelationPO relationToPo(LowCodeDataRelationEntity entity);

    /**
     * 关系持久化对象转实体。
     *
     * @param po 关系持久化对象
     * @return 关系实体
     */
    LowCodeDataRelationEntity relationToEntity(LowCodeDataRelationPO po);

    /**
     * 关系持久化对象列表转实体列表。
     *
     * @param pos 关系持久化对象列表
     * @return 关系实体列表
     */
    List<LowCodeDataRelationEntity> relationToEntityList(List<LowCodeDataRelationPO> pos);
}
