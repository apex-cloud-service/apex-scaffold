package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码 Schema 校验错误项。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码 Schema 校验错误项")
public class ValidationErrorDTO {

    @Schema(description = "错误路径（与 Schema JSON 路径一致，如 form[1].prop）", example = "form[1].prop")
    private String path;

    @Schema(description = "错误信息", example = "字段 prop 重复: name")
    private String message;
}
