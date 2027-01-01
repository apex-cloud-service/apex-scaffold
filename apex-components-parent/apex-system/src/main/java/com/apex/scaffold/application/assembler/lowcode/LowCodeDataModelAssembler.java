package com.apex.scaffold.application.assembler.lowcode;

import com.apex.scaffold.application.dto.lowcode.LowCodeDataFieldDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataFieldRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataRelationDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataRelationRequest;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataFieldEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataRelationEntity;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码数据模型 DTO、请求与领域实体转换器。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface LowCodeDataModelAssembler {

    /**
     * 实体转 DTO。
     *
     * @param entity 模型实体
     * @return 模型 DTO
     */
    @Mapping(source = "lockVersion", target = "version")
    LowCodeDataModelDTO toDTO(LowCodeDataModelEntity entity);

    /**
     * 字段实体转 DTO。
     *
     * @param entity 字段实体
     * @return 字段 DTO
     */
    LowCodeDataFieldDTO fieldToDTO(LowCodeDataFieldEntity entity);

    /**
     * 关系实体转 DTO。
     *
     * @param entity 关系实体
     * @return 关系 DTO
     */
    LowCodeDataRelationDTO relationToDTO(LowCodeDataRelationEntity entity);

    /**
     * 实体列表转 DTO 列表。
     *
     * @param entities 实体列表
     * @return DTO 列表
     */
    List<LowCodeDataModelDTO> toDTOList(List<LowCodeDataModelEntity> entities);

    /**
     * 请求转实体。
     *
     * @param request 请求
     * @return 实体
     */
    LowCodeDataModelEntity toEntity(LowCodeDataModelRequest request);

    /**
     * 字段请求转实体。
     *
     * @param request 字段请求
     * @return 字段实体
     */
    LowCodeDataFieldEntity fieldToEntity(LowCodeDataFieldRequest request);

    /**
     * 关系请求转实体。
     *
     * @param request 关系请求
     * @return 关系实体
     */
    LowCodeDataRelationEntity relationToEntity(LowCodeDataRelationRequest request);

    /**
     * 将请求字段应用到已有实体。
     *
     * @param request 请求
     * @param entity 目标实体
     * @return 完成信号
     */
    void updateEntity(LowCodeDataModelRequest request, @MappingTarget LowCodeDataModelEntity entity);
}
