package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 低代码数据模型关系请求对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Schema(description = "低代码数据模型关系请求")
public class LowCodeDataRelationRequest {

    /** 关联字段编码。 */
    @NotBlank(message = "关联字段编码不能为空")
    @Size(max = 100, message = "关联字段编码长度不能超过100")
    @Schema(description = "关联字段编码")
    private String fieldCode;

    /** 目标模型编码。 */
    @NotBlank(message = "目标模型编码不能为空")
    @Size(max = 100, message = "目标模型编码长度不能超过100")
    @Schema(description = "目标模型编码")
    private String targetModelCode;

    /** 关系类型。 */
    @NotBlank(message = "关系类型不能为空")
    @Schema(description = "关系类型：many-to-one / one-to-many")
    private String relationType;

    /** 目标表名（可选）。 */
    @Size(max = 100, message = "目标表名长度不能超过100")
    @Schema(description = "目标表名（可选，目标模型不在当前包时显式指定）")
    private String targetTable;

    /** 目标展示字段（可选）。 */
    @Size(max = 100, message = "目标展示字段长度不能超过100")
    @Schema(description = "目标展示字段（可选，many-to-one 联表展示列）")
    private String targetDisplayField;
}
