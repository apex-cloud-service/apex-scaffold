package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 低代码数据模型字段元数据实体。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class LowCodeDataFieldEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 所属数据模型ID。 */
    private Long modelId;

    /** 字段编码。 */
    private String fieldCode;

    /** 字段标签。 */
    private String label;

    /** 字段类型：string/text/number/decimal/boolean/date/datetime/json/enum。 */
    private String type;

    /** 字符串或枚举长度。 */
    private Integer length;

    /** 小数位数。 */
    private Integer precision;

    /** 是否可空。 */
    private Boolean nullable;

    /** 默认值。 */
    private String defaultValue;

    /** 枚举选项（逗号分隔）。 */
    private String enumOptions;

    /** 是否建普通索引。 */
    private Boolean indexed;

    /** 排序号。 */
    private Integer sort;
}
