package com.apex.scaffold.${modelCode}.infrastructure.persistence.mapper;

import com.apex.scaffold.${modelCode}.infrastructure.persistence.po.${entityName}PO;
<#list relations as relation>
<#if relation.collection && relation.targetInPackage>import ${relation.targetPoFqn};
</#if>
</#list>
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
<#if hasCollectionRelations>import java.util.List;
</#if>
<#if hasExternalCollectionRelations>import java.util.Map;
</#if>
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * ${name} MyBatis Mapper 接口。
 *
 * <p>负责物理表 {@code ${tableName}} 的持久化操作，继承 MyBatis-Plus
 * {@link BaseMapper} 获得通用单表 CRUD 能力。</p>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper
public interface ${entityName}Mapper extends BaseMapper<${entityName}PO> {<#if hasJoinRelations>

    /**
     * 按主键查询并联表加载关联展示字段。
     *
     * @param id 主键
     * @return 含关联展示字段的持久化对象
     */
    @Select("${relationSelectSql}")
    ${entityName}PO selectWithRelationsById(@Param("id") Long id);
</#if><#list relations as relation><#if relation.collection>

    /**
     * 查询一对多子表集合：关联 ${relation.targetModelCode} 模型（子表外键 ${relation.fieldCode}）。
     *
     * @param id 主键
     * @return 子表记录列表
     */
    @Select("${relation.collectionSql}")
    List<<#if relation.targetInPackage>${relation.targetEntityName}PO<#else>Map<String, Object></#if>> select${relation.methodName}(@Param("id") Long id);
</#if></#list>}
