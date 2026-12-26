package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码表单 Schema 创建与更新请求 DTO。
 *
 * <p>用于草稿表单的新增与编辑，{@code schemaJson} 由应用服务调用领域校验器
 * 进行白名单结构校验，仅允许纯 JSON 数据，禁止函数表达式。</p>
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
@Schema(description = "低代码表单 Schema 请求")
public class FormSchemaRequest {

    @Schema(description = "表单编码（租户内唯一）", example = "customer_form", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "表单编码不能为空")
    @Size(max = 100, message = "表单编码长度不能超过100")
    private String code;

    @Schema(description = "表单名称", example = "客户信息表单", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "表单名称不能为空")
    @Size(max = 200, message = "表单名称长度不能超过200")
    private String name;

    @Schema(
            description = "表单 JSON Schema（纯数据契约，禁止函数值，最大 256KB）",
            example = "{\"key\":\"customer\",\"title\":\"客户信息\",\"form\":[]}",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "表单 schemaJson 不能为空")
    @Size(max = 262144, message = "表单 schemaJson 长度不能超过262144")
    private String schemaJson;

    @Schema(description = "描述说明", example = "客户管理模块基础表单")
    @Size(max = 500, message = "描述长度不能超过500")
    private String description;

    @Schema(description = "乐观锁版本号（更新时回传，需与当前记录的 lockVersion 一致；创建时忽略）", example = "0")
    private Integer version;
}
