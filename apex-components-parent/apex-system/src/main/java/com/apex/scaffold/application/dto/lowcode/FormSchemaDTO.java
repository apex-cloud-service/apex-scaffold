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
 * 低代码表单 Schema 响应 DTO。
 *
 * <p>用于管理端查询、创建及状态流转后返回的表单元数据视图，
 * 包含表单编码、名称、原始 JSON Schema、业务版本号与发布状态。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaRequest
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码表单 Schema 响应")
public class FormSchemaDTO {

    @Schema(description = "表单主键 ID", example = "1")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "租户 ID", example = "tenant-001")
    private String tenantId;

    @Schema(description = "表单编码（租户内唯一）", example = "customer_form")
    private String code;

    @Schema(description = "表单名称", example = "客户信息表单")
    private String name;

    @Schema(
            description = "表单 JSON Schema（纯数据契约，禁止函数值）",
            example = "{\"key\":\"customer\",\"title\":\"客户信息\",\"form\":[]}")
    private String schemaJson;

    @Schema(description = "业务发布版本号（每次发布递增）", example = "1")
    private Integer version;

    @Schema(description = "当前线上发布快照版本号（无 ACTIVE 快照时为空）", example = "1")
    private Integer releaseVersion;

    @Schema(description = "乐观锁版本号（更新时回传）", example = "0")
    private Integer lockVersion;

    @Schema(description = "发布状态：0 草稿 / 1 已发布", example = "0")
    private Integer status;

    @Schema(description = "描述说明", example = "客户管理模块基础表单")
    private String description;

    @Schema(description = "创建时间", example = "2026-01-01T10:00:00")
    private LocalDateTime createTime;

    @Schema(description = "更新时间", example = "2026-01-15T15:30:00")
    private LocalDateTime updateTime;
}
