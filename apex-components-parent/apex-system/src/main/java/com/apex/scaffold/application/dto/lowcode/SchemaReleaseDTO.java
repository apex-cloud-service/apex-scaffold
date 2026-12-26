package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码发布快照详情 DTO（含 Schema 与元数据快照）。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码发布快照详情")
public class SchemaReleaseDTO {

    @Schema(description = "发布版本号", example = "1")
    private Integer releaseVersion;

    @Schema(description = "快照状态：ACTIVE / INACTIVE / ROLLED_BACK", example = "ACTIVE")
    private String status;

    @Schema(description = "发布时的 Schema JSON 快照")
    private String schemaJson;

    @Schema(description = "发布时的元数据快照 JSON")
    private String metaJson;

    @Schema(description = "发布人", example = "admin")
    private String publishedBy;

    @Schema(description = "发布时间")
    private LocalDateTime publishedTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
