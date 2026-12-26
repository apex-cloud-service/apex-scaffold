package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码数据模型导出包传输对象（供 apex-generator --from-lowcode 使用）。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码数据模型导出包")
public class LowCodeDataModelExportDTO {

    /** 数据模型列表。 */
    @Schema(description = "数据模型列表")
    private List<LowCodeDataModelDTO> models;
}
