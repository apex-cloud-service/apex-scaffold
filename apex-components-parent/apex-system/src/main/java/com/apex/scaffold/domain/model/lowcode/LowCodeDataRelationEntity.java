package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 低代码数据模型关系元数据实体。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class LowCodeDataRelationEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 所属数据模型ID。 */
    private Long modelId;

    /** 关联字段编码。 */
    private String fieldCode;

    /** 目标模型编码。 */
    private String targetModelCode;

    /** 关系类型：many-to-one / one-to-many。 */
    private String relationType;

    /** 目标表名（可选，目标模型不在当前包时用于联表/子表查询）。 */
    private String targetTable;

    /** 目标展示字段（可选，many-to-one 联表展示列，缺省取目标模型首个 string 字段或 name）。 */
    private String targetDisplayField;
}
