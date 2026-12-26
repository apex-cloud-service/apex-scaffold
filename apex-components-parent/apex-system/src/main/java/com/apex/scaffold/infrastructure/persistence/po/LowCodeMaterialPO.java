package com.apex.scaffold.infrastructure.persistence.po;

import com.apex.scaffold.common.persistence.po.BasePO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 低代码物料注册持久化对象。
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
@TableName("lowcode_material")
public class LowCodeMaterialPO extends BasePO {

    /** 租户标识。 */
    private String tenantId;

    /** 物料键。 */
    private String code;

    /** 物料名称。 */
    private String name;

    /** 物料分类。 */
    private String category;

    /** 对应字段控件类型。 */
    private String control;

    /** 属性定义 JSON。 */
    private String propsSchema;

    /** 物料版本号。 */
    private Integer version;

    /** 状态：1 已发布 / 0 停用。 */
    private Integer status;
}
