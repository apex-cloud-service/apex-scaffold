package com.apex.scaffold.application.dto.lowcode;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码数据模型字段传输对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码数据模型字段信息")
public class LowCodeDataFieldDTO {

    /** 主键。 */
    @Schema(description = "字段主键")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属模型ID。 */
    @Schema(description = "所属数据模型主键")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long modelId;

    /** 字段编码。 */
    @Schema(description = "字段编码", example = "customer_name")
    private String fieldCode;

    /** 字段标签。 */
    @Schema(description = "字段标签", example = "客户名称")
    private String label;

    /** 字段类型。 */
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
    @Schema(description = "默认值")
    private String defaultValue;

    /** 枚举选项。 */
    @Schema(description = "枚举选项（逗号分隔）")
    private String enumOptions;

    /** 是否索引。 */
    @Schema(description = "是否建普通索引")
    private Boolean indexed;

    /** 排序。 */
    @Schema(description = "排序号")
    private Integer sort;
}
