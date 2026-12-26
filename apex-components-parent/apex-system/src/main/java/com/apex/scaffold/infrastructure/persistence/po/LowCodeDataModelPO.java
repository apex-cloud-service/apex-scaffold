package com.apex.scaffold.infrastructure.persistence.po;

import com.apex.scaffold.common.persistence.po.BasePO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 低代码数据模型元数据持久化对象。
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
@TableName("lowcode_data_model")
public class LowCodeDataModelPO extends BasePO {

    /** 租户标识。 */
    private String tenantId;

    /** 模型编码。 */
    private String code;

    /** 模型名称。 */
    private String name;

    /** 物理表名。 */
    private String physicalTable;

    /** 描述说明。 */
    private String description;

    /** 状态：0 草稿 / 1 已发布。 */
    private Integer status;
}
