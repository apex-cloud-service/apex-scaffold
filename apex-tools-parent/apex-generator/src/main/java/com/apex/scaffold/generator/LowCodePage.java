package com.apex.scaffold.generator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * 低代码页面定义。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LowCodePage {

    /**
     * 页面编码（用作前端输出子目录名）。
     */
    private String code;

    /**
     * 页面名称。
     */
    private String name;

    /**
     * 前端路由路径，例如 {@code /lowcode/customer}。
     */
    private String routePath;

    /**
     * 页面 Schema JSON 字符串。
     */
    private String schemaJson;
}
