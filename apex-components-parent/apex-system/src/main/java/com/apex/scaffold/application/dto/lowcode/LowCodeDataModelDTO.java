package com.apex.scaffold.application.dto.lowcode;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码数据模型元数据传输对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码数据模型元数据")
public class LowCodeDataModelDTO {

    /** 主键。 */
    @Schema(description = "数据模型主键")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 租户 ID。 */
    @Schema(description = "租户标识")
    private String tenantId;

    /** 模型编码。 */
    @Schema(description = "模型编码（租户内唯一）", example = "customer")
    private String code;

    /** 模型名称。 */
    @Schema(description = "模型名称", example = "客户")
    private String name;

    /** 物理表名。 */
    @Schema(description = "物理表名", example = "lc_customer")
    private String physicalTable;

    /** 描述。 */
    @Schema(description = "描述说明")
    private String description;

    /** 状态。 */
    @Schema(description = "状态：0 草稿 / 1 已发布")
    private Integer status;

    /** 版本号（与 lockVersion 一致，便于列表展示）。 */
    @Schema(description = "元数据版本号")
    private Integer version;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    private Integer lockVersion;

    /** 字段列表。 */
    @Schema(description = "字段元数据列表")
    private List<LowCodeDataFieldDTO> fields;

    /** 关系列表。 */
    @Schema(description = "关系元数据列表")
    private List<LowCodeDataRelationDTO> relations;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /** 更新时间。 */
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
