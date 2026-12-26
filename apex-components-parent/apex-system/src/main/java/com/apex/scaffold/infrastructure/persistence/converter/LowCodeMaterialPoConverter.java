package com.apex.scaffold.infrastructure.persistence.converter;

import com.apex.scaffold.domain.model.lowcode.LowCodeMaterialEntity;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeMaterialPO;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码物料实体与持久化对象转换器。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface LowCodeMaterialPoConverter {

    /**
     * 实体转持久化对象。
     *
     * @param entity 实体
     * @return 持久化对象
     */
    LowCodeMaterialPO toPo(LowCodeMaterialEntity entity);

    /**
     * 持久化对象转实体。
     *
     * @param po 持久化对象
     * @return 实体
     */
    LowCodeMaterialEntity toEntity(LowCodeMaterialPO po);

    /**
     * 持久化对象列表转实体列表。
     *
     * @param pos 持久化对象列表
     * @return 实体列表
     */
    List<LowCodeMaterialEntity> toEntityList(List<LowCodeMaterialPO> pos);
}
