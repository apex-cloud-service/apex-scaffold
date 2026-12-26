package com.apex.scaffold.application.dto.lowcode;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码 Schema 版本差异项 DTO。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Schema 版本差异项")
public class SchemaDiffChangeDTO {

    @Schema(description = "差异路径", example = "columns[1].label")
    private String path;

    @Schema(description = "变化类型：ADDED / REMOVED / CHANGED", example = "CHANGED")
    private String changeType;

    @Schema(description = "旧值")
    private JsonNode from;

    @Schema(description = "新值")
    private JsonNode to;
}
