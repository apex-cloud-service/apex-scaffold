package com.apex.scaffold.application.assembler.lowcode;

import com.apex.scaffold.application.dto.lowcode.PageSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.PublishedPageDTO;
import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码页面 Schema 对象转换器。
 *
 * <p>使用 MapStruct 在页面领域实体与请求/响应 DTO 之间进行编译期代码生成转换，
 * 同时提供已发布页面摘要的转换能力。</p>
 *
 * <h2>映射规则</h2>
 * <ul>
 *   <li>请求转实体时忽略系统托管字段：{@code id}、{@code tenantId}、{@code status}、
 *       {@code createTime}、{@code updateTime}、{@code lockVersion}、{@code deleted}</li>
 *   <li>更新实体时仅覆盖请求允许编辑的业务字段，保持租户、主键、状态与审计字段不变</li>
 *   <li>已发布摘要仅暴露 {@code code/name/routePath/icon/perms}</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaEntity
 * @see PageSchemaDTO
 * @see PublishedPageDTO
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PageSchemaAssembler {

    /**
     * 将页面领域实体转换为响应 DTO。
     *
     * @param entity 页面领域实体
     * @return 页面响应 DTO，入参为空时返回 {@code null}
     */
    @Mapping(
            target = "registerMenu",
            expression = "java(entity.getMenuEnabled() != null && entity.getMenuEnabled() == 1)")
    PageSchemaDTO toDTO(PageSchemaEntity entity);

    /**
     * 将页面领域实体列表批量转换为响应 DTO 列表。
     *
     * @param entities 页面领域实体列表
     * @return 页面响应 DTO 列表，入参为空时返回 {@code null}
     */
    List<PageSchemaDTO> toDTOList(List<PageSchemaEntity> entities);

    /**
     * 将创建请求转换为新的页面领域实体。
     *
     * <p>系统托管字段（主键、租户、状态、审计时间、乐观锁与逻辑删除）不参与映射，
     * 由应用服务与持久层负责初始化。</p>
     *
     * @param request 页面创建请求
     * @return 页面领域实体，入参为空时返回 {@code null}
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantId", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "lockVersion", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    @Mapping(target = "menuId", ignore = true)
    @Mapping(target = "menuEnabled", ignore = true)
    @Mapping(target = "menuParentId", ignore = true)
    @Mapping(target = "menuSort", ignore = true)
    @Mapping(target = "menuVisible", ignore = true)
    PageSchemaEntity toEntity(PageSchemaRequest request);

    /**
     * 将更新请求覆盖到既有页面领域实体。
     *
     * <p>仅覆盖业务可编辑字段（编码、名称、路由路径、图标、权限码、Schema JSON、描述），
     * 保留主键、租户、状态与审计字段。</p>
     *
     * @param request 页面更新请求
     * @param entity 待更新的页面领域实体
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
    @Mapping(target = "menuId", ignore = true)
    @Mapping(target = "menuEnabled", ignore = true)
    @Mapping(target = "menuParentId", ignore = true)
    @Mapping(target = "menuSort", ignore = true)
    @Mapping(target = "menuVisible", ignore = true)
    void updateEntity(PageSchemaRequest request, @MappingTarget PageSchemaEntity entity);

    /**
     * 将页面领域实体转换为已发布页面摘要。
     *
     * @param entity 页面领域实体
     * @return 已发布页面摘要，入参为空时返回 {@code null}
     */
    PublishedPageDTO toPublishedDTO(PageSchemaEntity entity);

    /**
     * 将页面领域实体列表批量转换为已发布页面摘要列表。
     *
     * @param entities 页面领域实体列表
     * @return 已发布页面摘要列表，入参为空时返回 {@code null}
     */
    List<PublishedPageDTO> toPublishedDTOList(List<PageSchemaEntity> entities);
}
