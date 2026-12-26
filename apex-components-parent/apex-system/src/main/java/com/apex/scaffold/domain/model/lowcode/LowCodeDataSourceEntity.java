package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 低代码数据源注册实体。
 *
 * <p>描述租户级可复用数据源：编码在租户内唯一，{@code baseUrl} 与
 * {@code operationsJson} 在保存与发布前必须通过同源白名单与禁止前缀校验。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class LowCodeDataSourceEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 租户标识。 */
    private String tenantId;

    /** 数据源编码（租户内唯一）。 */
    private String code;

    /** 数据源名称。 */
    private String name;

    /** 同源基础地址。 */
    private String baseUrl;

    /** 操作定义 JSON（list/page/create/update/remove/toggleStatus）。 */
    private String operationsJson;

    /** 发布状态：0 草稿 / 1 已发布。 */
    private Integer status;

    /** 描述说明。 */
    private String description;

    /**
     * 判断数据源是否已发布。
     *
     * @return 已发布返回 {@code true}
     */
    public boolean isPublished() {
        return SchemaStatus.fromCode(this.status) == SchemaStatus.PUBLISHED;
    }
}
