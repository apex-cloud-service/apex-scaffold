package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码物料传输对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码物料信息")
public class LowCodeMaterialDTO {

    /** 物料键。 */
    @Schema(description = "物料唯一键", example = "input")
    private String code;

    /** 物料名称。 */
    @Schema(description = "物料名称", example = "单行文本")
    private String name;

    /** 物料分类。 */
    @Schema(description = "物料分类", example = "basic")
    private String category;

    /** 对应字段控件类型。 */
    @Schema(description = "对应字段控件类型", example = "input")
    private String control;

    /** 属性定义 JSON。 */
    @Schema(description = "属性定义 JSON")
    private String propsSchema;

    /** 物料版本号。 */
    @Schema(description = "物料版本号")
    private Integer version;

    /** 状态。 */
    @Schema(description = "状态：1 已发布 / 0 停用")
    private Integer status;

    /** 是否内置物料。 */
    @Schema(description = "是否内置物料")
    private Boolean builtin;
}
