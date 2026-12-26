package com.apex.scaffold.${modelCode}.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
<#if hasBigDecimal>import java.math.BigDecimal;
</#if>
<#if hasLocalDate>import java.time.LocalDate;
</#if>
import java.time.LocalDateTime;
<#if hasCollectionRelations>import java.util.List;
</#if>
<#if hasExternalCollectionRelations>import java.util.Map;
</#if>
<#list relations as relation>
<#if relation.collection && relation.targetInPackage>import ${relation.targetDtoFqn};
</#if>
</#list>
import lombok.Data;

/**
 * ${name}响应 DTO。
 *
 * <p>由低代码数据模型 {@code ${modelCode}} 生成，供接口层返回${name}数据。</p>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Schema(description = "${javaNameLiteral}响应")
public class ${entityName}DTO {

    /**
     * 主键 ID。
     */
    @Schema(description = "主键ID")
    private Long id;

    /**
     * 租户 ID。
     */
    @Schema(description = "租户ID")
    private String tenantId;

<#list fields as field>
    /**
     * ${field.label}。
     */
    @Schema(description = "${field.javaLabelLiteral}")
    private ${field.javaType} ${field.javaName};

</#list>
<#list relations as relation>
<#if relation.joinable>
    /**
     * 联表展示字段：关联 ${relation.targetModelCode} 模型（${relation.relationType}）。
     */
    @Schema(description = "关联 ${relation.targetModelCode} 展示字段")
    private String ${relation.refName};

</#if>
<#if relation.collection>
    /**
     * 一对多子表集合：关联 ${relation.targetModelCode} 模型（子表外键 ${relation.fieldCode}）。
     */
    @Schema(description = "关联 ${relation.targetModelCode} 子表集合")
    private List<<#if relation.targetInPackage>${relation.targetEntityName}DTO<#else>Map<String, Object></#if>> ${relation.listName};

</#if>
</#list>
    /**
     * 版本号（乐观锁）。
     */
    @Schema(description = "版本号（乐观锁）")
    private Integer version;

    /**
     * 逻辑删除标记（0-未删,1-已删）。
     */
    @Schema(description = "逻辑删除标记（0-未删,1-已删）")
    private Integer deleted;

    /**
     * 创建时间。
     */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
