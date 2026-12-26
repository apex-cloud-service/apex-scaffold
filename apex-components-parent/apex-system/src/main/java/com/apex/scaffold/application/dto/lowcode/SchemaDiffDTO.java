package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码 Schema 版本差异结果 DTO。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Schema 版本差异结果")
public class SchemaDiffDTO {

    @Schema(description = "起始版本号", example = "1")
    private Integer fromVersion;

    @Schema(description = "目标版本号", example = "2")
    private Integer toVersion;

    @Schema(description = "差异项列表")
    private List<SchemaDiffChangeDTO> changes;
}
