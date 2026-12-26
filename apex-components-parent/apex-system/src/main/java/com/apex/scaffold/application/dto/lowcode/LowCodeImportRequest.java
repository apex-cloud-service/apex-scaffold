package com.apex.scaffold.application.dto.lowcode;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码 Schema 导入请求 DTO。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码 Schema 导入请求")
public class LowCodeImportRequest {

    @Schema(description = "导入模式：NEW（仅新建，冲突跳过）或 OVERWRITE_DRAFT（覆盖工作副本）", example = "NEW")
    @NotBlank(message = "导入模式不能为空")
    private String mode;

    @Schema(description = "导出包内容", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "导入包不能为空")
    @Valid
    @JsonProperty("package")
    private LowCodeExportPackageDTO packageData;
}
