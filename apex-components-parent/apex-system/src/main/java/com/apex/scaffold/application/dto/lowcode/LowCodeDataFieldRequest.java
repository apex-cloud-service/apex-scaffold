package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 低代码数据模型字段请求对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Schema(description = "低代码数据模型字段请求")
public class LowCodeDataFieldRequest {

    /** 字段编码。 */
    @NotBlank(message = "字段编码不能为空")
    @Size(max = 100, message = "字段编码长度不能超过100")
    @Pattern(regexp = "^[a-z][a-z0-9_]*$", message = "字段编码需小写字母开头，仅允许小写字母、数字与下划线")
    @Schema(description = "字段编码", example = "customer_name")
    private String fieldCode;

    /** 字段标签。 */
    @NotBlank(message = "字段标签不能为空")
    @Size(max = 200, message = "字段标签长度不能超过200")
    @Schema(description = "字段标签", example = "客户名称")
    private String label;

    /** 字段类型。 */
    @NotBlank(message = "字段类型不能为空")
    @Schema(description = "字段类型：string/text/number/decimal/boolean/date/datetime/json/enum")
    private String type;

    /** 长度。 */
    @Schema(description = "字符串或枚举长度")
    private Integer length;

    /** 小数位数。 */
    @Schema(description = "decimal 小数位数")
    private Integer precision;

    /** 是否可空。 */
    @Schema(description = "是否可空")
    private Boolean nullable;

    /** 默认值。 */
    @Size(max = 500, message = "默认值长度不能超过500")
    @Schema(description = "默认值")
    private String defaultValue;

    /** 枚举选项。 */
    @Size(max = 1000, message = "枚举选项长度不能超过1000")
    @Schema(description = "枚举选项（逗号分隔）")
    private String enumOptions;

    /** 是否索引。 */
    @Schema(description = "是否建普通索引")
    private Boolean indexed;

    /** 排序。 */
    @Schema(description = "排序号")
    private Integer sort;
}
