package com.apex.scaffold.${modelCode}.domain.model;

import java.io.Serializable;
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
<#if relation.collection && relation.targetInPackage>import ${relation.targetEntityFqn};
</#if>
</#list>
import lombok.Data;

/**
 * ${name}聚合根实体。
 *
 * <p>由低代码数据模型 {@code ${modelCode}} 生成，对应物理表 {@code ${tableName}}。
 * 系统字段（主键、租户、乐观锁、逻辑删除与审计时间）统一内置。</p>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
public class ${entityName}Entity implements Serializable {

    /**
     * 序列化版本号。
     */
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    private Long id;

    /**
     * 租户 ID。
     */
    private String tenantId;

<#list fields as field>
    /**
     * ${field.label}。
     */
    private ${field.javaType} ${field.javaName};

</#list>
<#list relations as relation>
<#if relation.joinable>
    /**
     * 联表展示字段：关联 ${relation.targetModelCode} 模型（${relation.relationType}）。
     */
    private String ${relation.refName};

</#if>
<#if relation.collection>
    /**
     * 一对多子表集合：关联 ${relation.targetModelCode} 模型（子表外键 ${relation.fieldCode}）。
     */
    private List<<#if relation.targetInPackage>${relation.targetEntityName}Entity<#else>Map<String, Object></#if>> ${relation.listName};

</#if>
</#list>
    /**
     * 版本号（乐观锁）。
     */
    private Integer version;

    /**
     * 逻辑删除标记（0-未删,1-已删）。
     */
    private Integer deleted;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    private LocalDateTime updateTime;
}
