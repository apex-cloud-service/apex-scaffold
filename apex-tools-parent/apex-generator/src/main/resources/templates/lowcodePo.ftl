package com.apex.scaffold.${modelCode}.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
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
<#if relation.collection && relation.targetInPackage>import ${relation.targetPoFqn};
</#if>
</#list>
import lombok.Data;

/**
 * ${name}持久化对象。
 *
 * <p>对应数据库物理表 {@code ${tableName}}，由低代码数据模型 {@code ${modelCode}} 生成。</p>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@TableName("${tableName}")
public class ${entityName}PO {

    /**
     * 主键 ID。
     */
    @TableId(type = IdType.ASSIGN_ID)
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
     * 联表展示字段：关联 ${relation.targetModelCode} 模型（${relation.relationType}），非物理列。
     */
    @TableField(exist = false)
    private String ${relation.refName};

</#if>
<#if relation.collection>
    /**
     * 一对多子表集合：关联 ${relation.targetModelCode} 模型（子表外键 ${relation.fieldCode}），非物理列。
     */
    @TableField(exist = false)
    private List<<#if relation.targetInPackage>${relation.targetEntityName}PO<#else>Map<String, Object></#if>> ${relation.listName};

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
