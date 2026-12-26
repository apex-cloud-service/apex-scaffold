package com.apex.scaffold.infrastructure.persistence.po;

import com.apex.scaffold.common.persistence.po.BasePO;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 低代码数据模型字段持久化对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@TableName("lowcode_data_field")
public class LowCodeDataFieldPO extends BasePO {

    /** 所属数据模型ID。 */
    private Long modelId;

    /** 字段编码。 */
    private String fieldCode;

    /** 字段标签。 */
    private String label;

    /** 字段类型。 */
    private String fieldType;

    /** 字符串或枚举长度。 */
    private Integer fieldLength;

    /** 小数位数。 */
    private Integer fieldPrecision;

    /** 是否可空。 */
    @TableField("is_nullable")
    private Boolean nullable;

    /** 默认值。 */
    private String defaultValue;

    /** 枚举选项。 */
    private String enumOptions;

    /** 是否建普通索引。 */
    @TableField("is_indexed")
    private Boolean indexed;

    /** 排序号。 */
    private Integer sort;
}
