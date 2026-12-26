package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 已发布低代码页面摘要 DTO。
 *
 * <p>供前端在登录后并行拉取已发布页面清单以注册动态路由，
 * 仅暴露路由注册所需的轻量元数据，不包含完整 schema 内容。</p>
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
@Schema(description = "已发布低代码页面摘要")
public class PublishedPageDTO {

    @Schema(description = "页面编码", example = "customer_page")
    private String code;

    @Schema(description = "页面名称", example = "客户管理")
    private String name;

    @Schema(description = "前端路由路径", example = "/lowcode/render/customer_page")
    private String routePath;

    @Schema(description = "菜单图标名", example = "User")
    private String icon;

    @Schema(description = "访问权限码", example = "lowcode:page:read")
    private String perms;

    @Schema(description = "线上发布快照版本号", example = "1")
    private Integer releaseVersion;

    @Schema(description = "关联的已发布表单编码", example = "customer_form")
    private String formCode;
}
