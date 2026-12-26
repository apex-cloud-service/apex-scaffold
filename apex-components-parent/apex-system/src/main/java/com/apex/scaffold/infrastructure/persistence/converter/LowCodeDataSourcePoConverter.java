package com.apex.scaffold.infrastructure.persistence.converter;

import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity;
import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataSourcePO;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码数据源实体与持久化对象转换器。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface LowCodeDataSourcePoConverter {

    /**
     * 实体转持久化对象。
     *
     * @param entity 实体
     * @return 持久化对象
     */
    LowCodeDataSourcePO toPo(LowCodeDataSourceEntity entity);

    /**
     * 持久化对象转实体。
     *
     * @param po 持久化对象
     * @return 实体
     */
    LowCodeDataSourceEntity toEntity(LowCodeDataSourcePO po);

    /**
     * 实体列表转持久化对象列表。
     *
     * @param entities 实体列表
     * @return 持久化对象列表
     */
    List<LowCodeDataSourcePO> toPoList(List<LowCodeDataSourceEntity> entities);

    /**
     * 持久化对象列表转实体列表。
     *
     * @param pos 持久化对象列表
     * @return 实体列表
     */
    List<LowCodeDataSourceEntity> toEntityList(List<LowCodeDataSourcePO> pos);
}
