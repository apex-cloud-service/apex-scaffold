package com.apex.scaffold.infrastructure.persistence.converter;

import com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity;
import com.apex.scaffold.infrastructure.persistence.po.SchemaReleasePO;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * {@link SchemaReleaseEntity} 与 {@link SchemaReleasePO} 之间的 MapStruct 转换器。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SchemaReleasePoConverter {

    /**
     * 实体转持久化对象。
     *
     * @param entity 发布快照实体
     * @return 持久化对象
     */
    SchemaReleasePO toPo(SchemaReleaseEntity entity);

    /**
     * 持久化对象转实体。
     *
     * @param po 持久化对象
     * @return 发布快照实体
     */
    SchemaReleaseEntity toEntity(SchemaReleasePO po);

    /**
     * 持久化对象列表转实体列表。
     *
     * @param pos 持久化对象列表
     * @return 实体列表
     */
    List<SchemaReleaseEntity> toEntityList(List<SchemaReleasePO> pos);
}
