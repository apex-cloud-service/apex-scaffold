package com.apex.scaffold.generator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 低代码导出包（代码生成器输入模型）。
 *
 * <p>描述低代码平台导出的数据模型、表单与页面定义，作为
 * {@code --from-lowcode} 模式的输入。{@code models}、{@code forms}、
 * {@code pages} 至少需要提供一项。</p>
 *
 * <pre>{@code
 * {
 *   "models": [
 *     {
 *       "code": "customer",
 *       "name": "客户",
 *       "physicalTable": "lc_customer",
 *       "fields": [
 *         {"fieldCode": "name", "label": "名称", "type": "string", "length": 64}
 *       ]
 *     }
 *   ],
 *   "forms": [{"code": "customer_form", "name": "客户表单", "schemaJson": "{}"}],
 *   "pages": [{"code": "customer_page", "name": "客户列表", "routePath": "/lowcode/customer"}]
 * }
 * }</pre>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodeModel
 * @see LowCodePackageGenerator
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LowCodePackage {

    /**
     * 数据模型定义列表。
     */
    private List<LowCodeModel> models = new ArrayList<>();

    /**
     * 表单定义列表。
     */
    private List<LowCodeForm> forms = new ArrayList<>();

    /**
     * 页面定义列表。
     */
    private List<LowCodePage> pages = new ArrayList<>();
}
