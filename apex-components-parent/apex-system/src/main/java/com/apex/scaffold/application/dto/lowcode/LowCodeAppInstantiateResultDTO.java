package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码应用模板实例化结果 DTO。
 *
 * <p>记录按应用模板一键落库创建的数据模型、表单与页面草稿。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码应用模板实例化结果")
public class LowCodeAppInstantiateResultDTO {

    /** 模板键。 */
    @Schema(description = "应用模板键", example = "customer-app")
    private String templateKey;

    /** 创建的数据模型列表。 */
    @Schema(description = "创建的数据模型列表")
    private List<LowCodeDataModelDTO> models;

    /** 创建的表单列表。 */
    @Schema(description = "创建的表单列表")
    private List<FormSchemaDTO> forms;

    /** 创建的页面列表。 */
    @Schema(description = "创建的页面列表")
    private List<PageSchemaDTO> pages;
}
