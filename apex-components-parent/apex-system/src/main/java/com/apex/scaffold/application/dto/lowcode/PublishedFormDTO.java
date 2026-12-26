package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 已发布低代码表单摘要 DTO。
 *
 * <p>供页面设计器、工作流定义等场景选择已发布表单，仅暴露编码、名称与版本信息，
 * 不包含完整 schema 内容。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaDTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "已发布低代码表单摘要")
public class PublishedFormDTO {

    @Schema(description = "表单编码", example = "customer_form")
    private String code;

    @Schema(description = "表单名称", example = "客户信息表单")
    private String name;

    @Schema(description = "当前线上发布版本号", example = "1")
    private Integer version;

    @Schema(description = "当前线上发布版本号", example = "1")
    private Integer releaseVersion;
}
