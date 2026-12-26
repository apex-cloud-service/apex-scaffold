package com.apex.scaffold.domain.model.lowcode;

import com.apex.scaffold.domain.model.entity.BaseEntity;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 低代码数据模型元数据聚合根。
 *
 * <p>承载租户级数据模型的基础信息、字段与关系元数据；批次 D 采用
 * 「代码生成优先」路线，元数据用于生成 DDL 与独立 DDD 模块代码，不提供运行期动态表操作。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class LowCodeDataModelEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 租户标识。 */
    private String tenantId;

    /** 模型编码（租户内唯一）。 */
    private String code;

    /** 模型名称。 */
    private String name;

    /** 物理表名。 */
    private String physicalTable;

    /** 描述说明。 */
    private String description;

    /** 状态：0 草稿 / 1 已发布。 */
    private Integer status;

    /** 字段元数据列表。 */
    private List<LowCodeDataFieldEntity> fields = new ArrayList<>();

    /** 关系元数据列表。 */
    private List<LowCodeDataRelationEntity> relations = new ArrayList<>();

    /**
     * 判断模型是否已发布。
     *
     * @return 已发布返回 {@code true}
     */
    public boolean isPublished() {
        return SchemaStatus.fromCode(this.status) == SchemaStatus.PUBLISHED;
    }
}
