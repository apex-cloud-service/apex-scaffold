package com.apex.scaffold.application.assembler.lowcode;

import com.apex.scaffold.application.dto.lowcode.LowCodeMaterialDTO;
import com.apex.scaffold.domain.model.lowcode.LowCodeMaterialEntity;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码物料 DTO 与领域实体转换器。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface LowCodeMaterialAssembler {

    /**
     * 实体转 DTO（非内置物料）。
     *
     * @param entity 实体
     * @return DTO
     */
    @Mapping(target = "builtin", constant = "false")
    LowCodeMaterialDTO toDTO(LowCodeMaterialEntity entity);

    /**
     * 实体列表转 DTO 列表。
     *
     * @param entities 实体列表
     * @return DTO 列表
     */
    List<LowCodeMaterialDTO> toDTOList(List<LowCodeMaterialEntity> entities);
}
