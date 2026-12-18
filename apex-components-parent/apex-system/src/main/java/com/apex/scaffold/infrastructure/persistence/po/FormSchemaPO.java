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
 * 低代码表单元数据持久化对象。
 *
 * <p>对应数据库表 {@code lowcode_form_schema}，存储表单编码、名称、JSON Schema、
 * 业务发布版本号与发布状态。租户字段 {@link #tenantId} 由既有租户拦截器维护，
 * 乐观锁版本列与逻辑删除列继承自 {@link BasePO}。</p>
 *
 * <p><strong>字段映射说明</strong></p>
 * <ul>
 *   <li>{@link #schemaVersion} 对应列 {@code schema_version}，承载领域实体的业务版本号</li>
 *   <li>{@code version} 列（继承自 {@link BasePO}）仅用于乐观锁，对应领域实体的 {@code lockVersion}</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see com.apex.scaffold.domain.model.lowcode.FormSchemaEntity
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@TableName("lowcode_form_schema")
public class FormSchemaPO extends BasePO {

    /** 租户标识。 */
    private String tenantId;

    /** 表单编码（租户内唯一）。 */
    private String code;

    /** 表单名称。 */
    private String name;

    /** 表单 JSON Schema。 */
    private String schemaJson;

    /** 表单业务版本号（发布时递增，对应列 {@code schema_version}）。 */
    @TableField("schema_version")
    private Integer schemaVersion;

    /** 发布状态：0 草稿 / 1 已发布。 */
    private Integer status;

    /** 描述说明。 */
    private String description;
}
