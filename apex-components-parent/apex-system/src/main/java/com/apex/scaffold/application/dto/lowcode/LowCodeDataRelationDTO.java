package com.apex.scaffold.application.dto.lowcode;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码数据模型关系传输对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码数据模型关系信息")
public class LowCodeDataRelationDTO {

    /** 主键。 */
    @Schema(description = "关系主键")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属模型ID。 */
    @Schema(description = "所属数据模型主键")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long modelId;

    /** 关联字段编码。 */
    @Schema(description = "关联字段编码")
    private String fieldCode;

    /** 目标模型编码。 */
    @Schema(description = "目标模型编码")
    private String targetModelCode;

    /** 关系类型。 */
    @Schema(description = "关系类型：many-to-one / one-to-many")
    private String relationType;

    /** 目标表名（可选）。 */
    @Schema(description = "目标表名（可选）")
    private String targetTable;

    /** 目标展示字段（可选）。 */
    @Schema(description = "目标展示字段（可选）")
    private String targetDisplayField;
}
