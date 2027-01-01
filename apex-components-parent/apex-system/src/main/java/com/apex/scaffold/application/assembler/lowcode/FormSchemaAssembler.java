package com.apex.scaffold.application.assembler.lowcode;

import com.apex.scaffold.application.dto.lowcode.FormSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.FormSchemaRequest;
import com.apex.scaffold.domain.model.lowcode.FormSchemaEntity;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码表单 Schema 对象转换器。
 *
 * <p>使用 MapStruct 在领域实体与请求/响应 DTO 之间进行编译期代码生成转换，
 * 避免手写逐字段拷贝与反射拷贝。</p>
 *
 * <h2>映射规则</h2>
 * <ul>
 *   <li>请求转实体时忽略系统托管字段：{@code id}、{@code tenantId}、{@code version}、
 *       {@code status}、{@code createTime}、{@code updateTime}、{@code lockVersion}、{@code deleted}</li>
 *   <li>更新实体时仅覆盖请求允许编辑的业务字段，保持租户、主键、版本号与审计字段不变</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaEntity
 * @see FormSchemaDTO
 * @see FormSchemaRequest
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface FormSchemaAssembler {

    /**
     * 将表单领域实体转换为响应 DTO。
     *
     * @param entity 表单领域实体
     * @return 表单响应 DTO，入参为空时返回 {@code null}
     */
    FormSchemaDTO toDTO(FormSchemaEntity entity);

    /**
     * 将表单领域实体列表批量转换为响应 DTO 列表。
     *
     * @param entities 表单领域实体列表
     * @return 表单响应 DTO 列表，入参为空时返回 {@code null}
     */
    List<FormSchemaDTO> toDTOList(List<FormSchemaEntity> entities);

    /**
     * 将创建请求转换为新的表单领域实体。
     *
     * <p>系统托管字段（主键、租户、版本、状态、审计时间、乐观锁与逻辑删除）不参与映射，
     * 由应用服务与持久层负责初始化。</p>
     *
     * @param request 表单创建请求
     * @return 表单领域实体，入参为空时返回 {@code null}
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "lockVersion", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    FormSchemaEntity toEntity(FormSchemaRequest request);

    /**
     * 将更新请求覆盖到既有表单领域实体。
     *
     * <p>仅覆盖业务可编辑字段（编码、名称、Schema JSON、描述），
     * 保留主键、租户、版本号、状态与审计字段。</p>
     *
     * @param request 表单更新请求
     * @param entity 待更新的表单领域实体
     * @return 完成信号
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "lockVersion", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    void updateEntity(FormSchemaRequest request, @MappingTarget FormSchemaEntity entity);
}
