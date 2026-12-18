package com.apex.scaffold.infrastructure.persistence.converter;

import com.apex.scaffold.domain.model.lowcode.FormSchemaEntity;
import com.apex.scaffold.infrastructure.persistence.po.FormSchemaPO;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * {@link FormSchemaEntity} 与 {@link FormSchemaPO} 之间的 MapStruct 双向转换器。
 *
 * <p>显式区分两个版本属性：实体的业务版本 {@code version} 映射到持久化对象的
 * {@code schemaVersion} 列，实体的并发版本 {@code lockVersion} 映射到继承自
 * {@code BasePO} 的乐观锁 {@code version} 列。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface FormSchemaPoConverter {

    /**
     * 将低代码表单实体转换为持久化对象。
     *
     * @param entity 低代码表单实体
     * @return 低代码表单持久化对象
     */
    @Mapping(target = "schemaVersion", source = "version")
    @Mapping(target = "version", source = "lockVersion")
    FormSchemaPO toPo(FormSchemaEntity entity);

    /**
     * 将低代码表单持久化对象转换为实体。
     *
     * @param po 低代码表单持久化对象
     * @return 低代码表单实体
     */
    @Mapping(target = "version", source = "schemaVersion")
    @Mapping(target = "lockVersion", source = "version")
    FormSchemaEntity toEntity(FormSchemaPO po);

    /**
     * 将低代码表单实体列表转换为持久化对象列表。
     *
     * @param entities 低代码表单实体列表
     * @return 低代码表单持久化对象列表
     */
    List<FormSchemaPO> toPoList(List<FormSchemaEntity> entities);

    /**
     * 将低代码表单持久化对象列表转换为实体列表。
     *
     * @param pos 低代码表单持久化对象列表
     * @return 低代码表单实体列表
     */
    List<FormSchemaEntity> toEntityList(List<FormSchemaPO> pos);
}
