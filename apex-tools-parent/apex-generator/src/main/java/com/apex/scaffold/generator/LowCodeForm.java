package com.apex.scaffold.generator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * 低代码表单定义。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LowCodeForm {

    /**
     * 表单编码。
     */
    private String code;

    /**
     * 表单名称。
     */
    private String name;

    /**
     * 表单 Schema JSON 字符串。
     */
    private String schemaJson;
}
