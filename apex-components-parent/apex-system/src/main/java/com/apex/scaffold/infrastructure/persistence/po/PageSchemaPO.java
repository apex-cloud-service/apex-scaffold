package com.apex.scaffold.infrastructure.persistence.po;

import com.apex.scaffold.common.persistence.po.BasePO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 低代码页面元数据持久化对象。
 *
 * <p>对应数据库表 {@code lowcode_page_schema}，存储页面编码、名称、路由路径、
 * 图标、权限码、JSON Schema 与发布状态。租户字段 {@link #tenantId} 由既有租户拦截器维护，
 * 乐观锁版本列与逻辑删除列继承自 {@link BasePO}。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see com.apex.scaffold.domain.model.lowcode.PageSchemaEntity
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@TableName("lowcode_page_schema")
public class PageSchemaPO extends BasePO {

    /** 租户标识。 */
    private String tenantId;

    /** 页面编码（租户内唯一）。 */
    private String code;

    /** 页面名称。 */
    private String name;

    /** 前端路由路径。 */
    private String routePath;

    /** 菜单图标名。 */
    private String icon;

    /** 访问权限码。 */
    private String perms;

    /** 页面 JSON Schema。 */
    private String schemaJson;

    /** 发布状态：0 草稿 / 1 已发布。 */
    private Integer status;

    /** 描述说明。 */
    private String description;
}
