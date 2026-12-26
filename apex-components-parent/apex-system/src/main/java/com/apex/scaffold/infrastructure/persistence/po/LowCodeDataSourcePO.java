package com.apex.scaffold.infrastructure.persistence.po;

import com.apex.scaffold.common.persistence.po.BasePO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 低代码数据源注册持久化对象。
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
@TableName("lowcode_data_source")
public class LowCodeDataSourcePO extends BasePO {

    /** 租户标识。 */
    private String tenantId;

    /** 数据源编码。 */
    private String code;

    /** 数据源名称。 */
    private String name;

    /** 同源基础地址。 */
    private String baseUrl;

    /** 操作定义 JSON。 */
    private String operationsJson;

    /** 发布状态：0 草稿 / 1 已发布。 */
    private Integer status;

    /** 描述说明。 */
    private String description;
}
