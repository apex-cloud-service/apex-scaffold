package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 低代码页面元数据实体（低代码平台领域模型）。
 *
 * <p>描述一个可在运行期注册为前端动态路由的低代码页面：页面编码在租户内唯一，
 * {@code routePath} 为前端路由路径，{@code perms} 为访问权限码（可空），
 * {@code schemaJson} 为经过结构校验的纯 JSON 描述（可引用 {@code formCode}）。
 *
 * <h2>领域规则</h2>
 * <ul>
 *   <li>schema JSON 必须合法且通过白名单结构校验（见 {@link SchemaJsonValidator}）</li>
 *   <li>已发布页面不可直接删除，只能先下线（{@link #unpublish()}）</li>
 *   <li>发布时状态置为已发布并刷新更新时间（{@link #publish()}）</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaEntity
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class PageSchemaEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 无参构造，默认逻辑删除标记由父类初始化。
     */
    public PageSchemaEntity() {
        super();
    }

    /** 租户标识，用于多租户数据隔离。 */
    private String tenantId;

    /** 页面编码，租户内唯一。 */
    private String code;

    /** 页面名称。 */
    private String name;

    /** 前端路由路径。 */
    private String routePath;

    /** 菜单图标名（可空）。 */
    private String icon;

    /** 访问权限码（可空）。 */
    private String perms;

    /** 页面 JSON Schema（纯数据契约，禁止函数值）。 */
    private String schemaJson;

    /** 业务发布版本号，每次发布递增（与发布快照 releaseVersion 对齐）。 */
    private Integer version;

    /** 发布状态：0 草稿 / 1 已发布，见 {@link SchemaStatus}。 */
    private Integer status;

    /** 描述说明。 */
    private String description;

    /** 关联 sys_menu 主键（发布登记菜单后写入）。 */
    private Long menuId;

    /** 发布时是否登记为菜单（0-否，1-是）。 */
    private Integer menuEnabled;

    /** 菜单父级 ID（0 表示顶级菜单）。 */
    private Long menuParentId;

    /** 菜单显示顺序。 */
    private Integer menuSort;

    /** 菜单是否显示（0-隐藏，1-显示）。 */
    private Integer menuVisible;

    /**
     * 发布页面。
     *
     * <p>将状态置为已发布并递增业务版本号，同时刷新更新时间。
     */
    public void publish() {
        this.status = SchemaStatus.PUBLISHED.getCode();
        this.version = (this.version == null ? 0 : this.version) + 1;
        touch();
    }

    /**
     * 下线页面。
     *
     * <p>将状态回退为草稿并刷新更新时间。
     */
    public void unpublish() {
        this.status = SchemaStatus.DRAFT.getCode();
        touch();
    }

    /**
     * 判断页面是否处于已发布状态。
     *
     * @return 状态为已发布时返回 {@code true}
     */
    public boolean isPublished() {
        return SchemaStatus.fromCode(this.status) == SchemaStatus.PUBLISHED;
    }
}
