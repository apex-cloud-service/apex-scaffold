package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码内置模板 DTO。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码内置模板")
public class LowCodeTemplateDTO {

    @Schema(description = "模板标识", example = "customer-crud")
    private String key;

    @Schema(description = "模板名称", example = "客户管理 CRUD")
    private String name;

    @Schema(description = "模板类型：FORM / PAGE", example = "PAGE")
    private String type;

    @Schema(description = "模板说明")
    private String description;

    @Schema(description = "模板 Schema JSON")
    private String schemaJson;
}
