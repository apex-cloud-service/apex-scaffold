package com.apex.scaffold.infrastructure.persistence.po;

import com.apex.scaffold.common.persistence.po.BasePO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 低代码数据模型关系持久化对象。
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
@TableName("lowcode_data_relation")
public class LowCodeDataRelationPO extends BasePO {

    /** 所属数据模型ID。 */
    private Long modelId;

    /** 关联字段编码。 */
    private String fieldCode;

    /** 目标模型编码。 */
    private String targetModelCode;

    /** 关系类型。 */
    private String relationType;

    /** 目标表名（可选）。 */
    private String targetTable;

    /** 目标展示字段（可选）。 */
    private String targetDisplayField;
}
