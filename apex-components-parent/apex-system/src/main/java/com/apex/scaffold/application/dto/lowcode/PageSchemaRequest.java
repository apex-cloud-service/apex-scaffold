package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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

    @Schema(
            description = "前端路由路径（必填，以 / 开头，仅允许字母数字下划线连字符与 /）",
            example = "/lowcode/render/customer_page",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "路由路径不能为空")
    @Size(max = 200, message = "路由路径长度不能超过200")
    @Pattern(regexp = "^/[A-Za-z0-9_\\-/]*$", message = "路由路径格式不合法：必须以 / 开头，仅允许字母、数字、下划线、连字符与 /")
    private String routePath;

    @Schema(description = "菜单图标名", example = "User")
    @Size(max = 100, message = "图标名长度不能超过100")
    private String icon;

    @Schema(description = "访问权限码（逗号分隔，单条总长不超过 100 字符）", example = "lowcode:page:read")
    @Size(max = 100, message = "权限码长度不能超过100")
    private String perms;

    @Schema(
            description = "页面 JSON Schema（纯数据契约，禁止函数值，最大 256KB）",
            example = "{\"key\":\"customer\",\"title\":\"客户管理\",\"form\":[],\"columns\":[]}",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "页面 schemaJson 不能为空")
    @Size(max = 262144, message = "页面 schemaJson 长度不能超过262144")
    private String schemaJson;

    @Schema(description = "描述说明", example = "客户管理低代码页面")
    @Size(max = 500, message = "描述长度不能超过500")
    private String description;

    @Schema(description = "发布时是否登记为 sys_menu 菜单", example = "false")
    private Boolean registerMenu;

    @Schema(description = "登记菜单的父级菜单 ID（0 或缺省表示顶级菜单）", example = "0")
    private Long menuParentId;

    @Schema(description = "登记菜单的显示顺序（越小越靠前）", example = "10")
    private Integer menuSort;

    @Schema(description = "登记菜单是否显示：0-隐藏，1-显示（缺省显示）", example = "1")
    private Integer menuVisible;

    @Schema(description = "乐观锁版本号（更新时回传，需与当前记录的 lockVersion 一致；创建时忽略）", example = "0")
    private Integer version;
}
