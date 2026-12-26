package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 低代码数据源创建/更新请求。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Schema(description = "低代码数据源创建或更新请求")
public class LowCodeDataSourceRequest {

    /** 数据源编码。 */
    @NotBlank(message = "数据源编码不能为空")
    @Size(max = 100, message = "数据源编码长度不能超过100")
    @Pattern(regexp = "^[A-Za-z_][A-Za-z0-9_:-]*$", message = "数据源编码格式不合法")
    @Schema(description = "数据源编码（租户内唯一）", example = "customer_api")
    private String code;

    /** 数据源名称。 */
    @NotBlank(message = "数据源名称不能为空")
    @Size(max = 200, message = "数据源名称长度不能超过200")
    @Schema(description = "数据源名称", example = "客户接口")
    private String name;

    /** 同源基础地址。 */
    @NotBlank(message = "数据源基础地址不能为空")
    @Size(max = 500, message = "数据源基础地址长度不能超过500")
    @Schema(description = "同源基础地址", example = "/admin-api/v1/customers")
    private String baseUrl;

    /** 操作定义 JSON。 */
    @NotBlank(message = "数据源操作定义不能为空")
    @Size(max = 262144, message = "数据源操作定义超过大小上限")
    @Schema(description = "操作定义 JSON")
    private String operationsJson;

    /** 描述。 */
    @Size(max = 500, message = "描述长度不能超过500")
    @Schema(description = "描述说明")
    private String description;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号（更新时必填）")
    private Integer version;
}
