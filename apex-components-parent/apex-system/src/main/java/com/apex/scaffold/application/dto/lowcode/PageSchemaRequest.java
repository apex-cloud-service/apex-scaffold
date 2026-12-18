package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码页面 Schema 创建与更新请求 DTO。
 *
 * <p>用于草稿页面的新增与编辑，{@code schemaJson} 由应用服务调用领域校验器
 * 进行白名单结构校验，仅允许纯 JSON 数据，禁止函数表达式。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaDTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码页面 Schema 请求")
public class PageSchemaRequest {

    @Schema(description = "页面编码（租户内唯一）", example = "customer_page", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "页面编码不能为空")
    @Size(max = 100, message = "页面编码长度不能超过100")
    private String code;

    @Schema(description = "页面名称", example = "客户管理", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "页面名称不能为空")
    @Size(max = 200, message = "页面名称长度不能超过200")
    private String name;

    @Schema(description = "前端路由路径", example = "/lowcode/render/customer_page")
    @Size(max = 200, message = "路由路径长度不能超过200")
    private String routePath;

    @Schema(description = "菜单图标名", example = "User")
    @Size(max = 100, message = "图标名长度不能超过100")
    private String icon;

    @Schema(description = "访问权限码", example = "lowcode:page:read")
    @Size(max = 200, message = "权限码长度不能超过200")
    private String perms;

    @Schema(
            description = "页面 JSON Schema（纯数据契约，禁止函数值）",
            example = "{\"key\":\"customer\",\"title\":\"客户管理\",\"form\":[],\"columns\":[]}",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "页面 schemaJson 不能为空")
    private String schemaJson;

    @Schema(description = "描述说明", example = "客户管理低代码页面")
    @Size(max = 500, message = "描述长度不能超过500")
    private String description;

    @Schema(description = "乐观锁版本号（更新时回传，需与当前记录的 lockVersion 一致；创建时忽略）", example = "0")
    private Integer version;
}
