package com.apex.scaffold.application.dto.lowcode;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码数据源注册传输对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码数据源注册信息")
public class LowCodeDataSourceDTO {

    /** 主键。 */
    @Schema(description = "数据源主键")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 租户 ID。 */
    @Schema(description = "租户标识")
    private String tenantId;

    /** 数据源编码。 */
    @Schema(description = "数据源编码（租户内唯一）", example = "customer_api")
    private String code;

    /** 数据源名称。 */
    @Schema(description = "数据源名称", example = "客户接口")
    private String name;

    /** 同源基础地址。 */
    @Schema(description = "同源基础地址", example = "/admin-api/v1/customers")
    private String baseUrl;

    /** 操作定义 JSON。 */
    @Schema(description = "操作定义 JSON（list/page/create/update/remove/toggleStatus）")
    private String operationsJson;

    /** 发布状态。 */
    @Schema(description = "状态：0 草稿 / 1 已发布")
    private Integer status;

    /** 描述。 */
    @Schema(description = "描述说明")
    private String description;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    private Integer lockVersion;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /** 更新时间。 */
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
