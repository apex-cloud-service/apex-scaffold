package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码 Schema 导出包 DTO。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码 Schema 导出包")
public class LowCodeExportPackageDTO {

    @Schema(description = "导出包格式版本", example = "1")
    private String exportVersion;

    @Schema(description = "导出时间")
    private LocalDateTime exportedAt;

    @Schema(description = "表单列表")
    private List<FormSchemaDTO> forms;

    @Schema(description = "页面列表")
    private List<PageSchemaDTO> pages;
}
