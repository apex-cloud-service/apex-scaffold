package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 低代码表单元数据实体（低代码平台领域模型）。
 *
 * <p>描述一个可在运行期渲染的低代码表单：表单编码在租户内唯一，
 * {@code schemaJson} 为经过结构校验的纯 JSON 描述（不含函数），
 * {@code version} 为业务发布版本号（每次发布递增），{@code status} 为发布状态。
 *
 * <h2>领域规则</h2>
 * <ul>
 *   <li>schema JSON 必须合法且通过白名单结构校验（见 {@link SchemaJsonValidator}）</li>
 *   <li>已发布表单不可直接删除，只能先下线（{@link #unpublish()}）</li>
 *   <li>发布时状态置为已发布并递增业务版本号（{@link #publish()}）</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaEntity
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class FormSchemaEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 无参构造，默认逻辑删除标记由父类初始化。
     */
    public FormSchemaEntity() {
        super();
    }

    /** 租户标识，用于多租户数据隔离。 */
    private String tenantId;

    /** 表单编码，租户内唯一。 */
    private String code;

    /** 表单名称。 */
    private String name;

    /** 表单 JSON Schema（纯数据契约，禁止函数值）。 */
    private String schemaJson;

    /** 业务发布版本号，每次发布递增。 */
    private Integer version;

    /** 发布状态：0 草稿 / 1 已发布，见 {@link SchemaStatus}。 */
    private Integer status;

    /** 描述说明。 */
    private String description;

    /**
     * 发布表单。
     *
     * <p>将状态置为已发布并递增业务版本号，同时刷新更新时间。
     */
    public void publish() {
        this.status = SchemaStatus.PUBLISHED.getCode();
        this.version = (this.version == null ? 0 : this.version) + 1;
        touch();
    }

    /**
     * 下线表单。
     *
     * <p>将状态回退为草稿，不重置业务版本号，同时刷新更新时间。
     */
    public void unpublish() {
        this.status = SchemaStatus.DRAFT.getCode();
        touch();
    }

    /**
     * 判断表单是否处于已发布状态。
     *
     * @return 状态为已发布时返回 {@code true}
     */
    public boolean isPublished() {
        return SchemaStatus.fromCode(this.status) == SchemaStatus.PUBLISHED;
    }
}
