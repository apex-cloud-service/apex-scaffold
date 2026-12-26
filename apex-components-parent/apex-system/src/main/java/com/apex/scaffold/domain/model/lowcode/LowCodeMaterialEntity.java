package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 低代码物料注册实体。
 *
 * <p>物料用于扩展设计器字段面板与自定义渲染键：{@code code} 为物料唯一键，
 * {@code control} 对应字段控件类型，{@code propsSchema} 为属性定义 JSON。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class LowCodeMaterialEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 租户标识。 */
    private String tenantId;

    /** 物料键（租户内唯一）。 */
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
