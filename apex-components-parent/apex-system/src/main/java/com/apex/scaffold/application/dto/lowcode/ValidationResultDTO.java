package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码表单/页面发布前校验结果 DTO。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码发布前校验结果")
public class ValidationResultDTO {

    @Schema(description = "是否通过校验", example = "true")
    private Boolean valid;

    @Schema(description = "校验错误列表，通过时为空数组")
    private List<ValidationErrorDTO> errors;
}
