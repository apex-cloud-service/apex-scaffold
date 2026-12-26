package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 低代码数据模型创建/更新请求对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Schema(description = "低代码数据模型请求")
public class LowCodeDataModelRequest {

    /** 模型编码。 */
    @NotBlank(message = "模型编码不能为空")
    @Size(max = 100, message = "模型编码长度不能超过100")
    @Pattern(regexp = "^[a-z][a-z0-9_]*$", message = "模型编码需小写字母开头，仅允许小写字母、数字与下划线")
    @Schema(description = "模型编码（租户内唯一）", example = "customer")
    private String code;

    /** 模型名称。 */
    @NotBlank(message = "模型名称不能为空")
    @Size(max = 200, message = "模型名称长度不能超过200")
    @Schema(description = "模型名称", example = "客户")
    private String name;

    /** 物理表名。 */
    @NotBlank(message = "物理表名不能为空")
    @Size(max = 100, message = "物理表名长度不能超过100")
    @Pattern(regexp = "^[a-z][a-z0-9_]*$", message = "物理表名需小写字母开头，仅允许小写字母、数字与下划线")
    @Schema(description = "物理表名", example = "lc_customer")
    private String physicalTable;

    /** 描述。 */
    @Size(max = 500, message = "描述长度不能超过500")
    @Schema(description = "描述说明")
    private String description;

    /** 字段列表。 */
    @Valid
    @Schema(description = "字段元数据列表")
    private List<LowCodeDataFieldRequest> fields = new ArrayList<>();

    /** 关系列表。 */
    @Valid
    @Schema(description = "关系元数据列表")
    private List<LowCodeDataRelationRequest> relations = new ArrayList<>();

    /** 乐观锁版本号（更新时必填）。 */
    @Schema(description = "乐观锁版本号（更新时必填）")
    private Integer version;
}
