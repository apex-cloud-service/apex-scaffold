package com.apex.scaffold.application.dto.lowcode;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码页面 Schema 响应 DTO。
 *
 * <p>用于管理端查询、创建及状态流转后返回的页面元数据视图，
 * 包含页面编码、路由路径、权限码、原始 JSON Schema 与发布状态。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaRequest
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码页面 Schema 响应")
public class PageSchemaDTO {

    @Schema(description = "页面主键 ID", example = "1")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "租户 ID", example = "tenant-001")
    private String tenantId;

    @Schema(description = "页面编码（租户内唯一）", example = "customer_page")
    private String code;

    @Schema(description = "页面名称", example = "客户管理")
    private String name;

    @Schema(description = "前端路由路径", example = "/lowcode/render/customer_page")
    private String routePath;

    @Schema(description = "菜单图标名", example = "User")
    private String icon;

    @Schema(description = "访问权限码", example = "lowcode:page:read")
    private String perms;

    @Schema(
            description = "页面 JSON Schema（纯数据契约，禁止函数值）",
            example = "{\"key\":\"customer\",\"title\":\"客户管理\",\"form\":[],\"columns\":[]}")
    private String schemaJson;

    @Schema(description = "业务发布版本号（每次发布递增）", example = "1")
    private Integer version;

    @Schema(description = "当前线上发布快照版本号（无 ACTIVE 快照时为空）", example = "1")
    private Integer releaseVersion;

    @Schema(description = "乐观锁版本号（更新时回传）", example = "0")
    private Integer lockVersion;

    @Schema(description = "发布状态：0 草稿 / 1 已发布", example = "0")
    private Integer status;

    @Schema(description = "描述说明", example = "客户管理低代码页面")
    private String description;

    @Schema(description = "关联 sys_menu 主键（未登记菜单时为空）", example = "7231")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long menuId;

    @Schema(description = "发布时是否登记为菜单", example = "false")
    private Boolean registerMenu;

    @Schema(description = "登记菜单的父级菜单 ID", example = "0")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long menuParentId;

    @Schema(description = "登记菜单的显示顺序", example = "10")
    private Integer menuSort;

    @Schema(description = "登记菜单是否显示：0-隐藏，1-显示", example = "1")
    private Integer menuVisible;

    @Schema(description = "创建时间", example = "2026-01-01T10:00:00")
    private LocalDateTime createTime;

    @Schema(description = "更新时间", example = "2026-01-15T15:30:00")
    private LocalDateTime updateTime;
}
