package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.HashMap;
import java.util.Map;
import lombok.Data;

/**
 * 低代码数据源服务端代理请求对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Schema(description = "低代码数据源代理请求")
public class LowCodeDataSourceProxyRequest {

    /** URL 占位参数（如 {id}）。 */
    @Schema(description = "URL 占位参数")
    private Map<String, String> pathParams = new HashMap<>();

    /** 查询参数。 */
    @Schema(description = "查询参数")
    private Map<String, Object> queryParams = new HashMap<>();

    /** 请求体（非 GET 操作）。 */
    @Schema(description = "请求体")
    private Object body;
}
