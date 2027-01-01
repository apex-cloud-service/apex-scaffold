package com.apex.scaffold.application.assembler.lowcode;

import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceRequest;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * 低代码数据源 DTO 与领域实体转换器。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface LowCodeDataSourceAssembler {

    /**
     * 实体转 DTO。
     *
     * @param entity 实体
     * @return DTO
     */
    LowCodeDataSourceDTO toDTO(LowCodeDataSourceEntity entity);

    /**
     * 请求转实体。
     *
     * @param request 请求
     * @return 实体
     */
    LowCodeDataSourceEntity toEntity(LowCodeDataSourceRequest request);

    /**
     * 将请求字段应用到已有实体。
     *
     * @param request 请求
     * @param entity 目标实体
     * @return 完成信号
     */
    void updateEntity(LowCodeDataSourceRequest request, @MappingTarget LowCodeDataSourceEntity entity);
}
