package com.apex.scaffold.infrastructure.persistence.converter;

import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import com.apex.scaffold.infrastructure.persistence.po.PageSchemaPO;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * {@link PageSchemaEntity} 与 {@link PageSchemaPO} 之间的 MapStruct 双向转换器。
 *
 * <p>显式将实体的并发版本 {@code lockVersion} 与继承自 {@code BasePO} 的乐观锁
 * {@code version} 列对应，避免与 {@code BasePO} 的同义访问器产生歧义。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PageSchemaPoConverter {

    /**
     * 将低代码页面实体转换为持久化对象。
     *
     * @param entity 低代码页面实体
     * @return 低代码页面持久化对象
     */
    @Mapping(target = "schemaVersion", source = "version")
    @Mapping(target = "version", source = "lockVersion")
    PageSchemaPO toPo(PageSchemaEntity entity);

    /**
     * 将低代码页面持久化对象转换为实体。
     *
     * @param po 低代码页面持久化对象
     * @return 低代码页面实体
     */
    @Mapping(target = "version", source = "schemaVersion")
    @Mapping(target = "lockVersion", source = "version")
    PageSchemaEntity toEntity(PageSchemaPO po);

    /**
     * 将低代码页面实体列表转换为持久化对象列表。
     *
     * @param entities 低代码页面实体列表
     * @return 低代码页面持久化对象列表
     */
    List<PageSchemaPO> toPoList(List<PageSchemaEntity> entities);

    /**
     * 将低代码页面持久化对象列表转换为实体列表。
     *
     * @param pos 低代码页面持久化对象列表
     * @return 低代码页面实体列表
     */
    List<PageSchemaEntity> toEntityList(List<PageSchemaPO> pos);
}
