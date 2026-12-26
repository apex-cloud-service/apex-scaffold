package com.apex.scaffold.infrastructure.persistence.mapper;

import com.apex.scaffold.infrastructure.persistence.po.FormSchemaPO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 低代码表单元数据 Mapper。
 *
 * <p>继承 MyBatis-Plus {@link BaseMapper}，提供 {@link FormSchemaPO} 的基础 CRUD 与分页能力，
 * 复杂条件查询通过通用 Wrapper 构造，不额外编写 XML 映射。</p>
 *
 * <p>逻辑删除采用「删除标记置为记录主键」方案（{@code deleted = id}），
 * 使同一编码可重复「删除→重建→再删除」而不触发
 * {@code (tenant_id, code, deleted)} 唯一键冲突。</p>
 *
 * @author Apex Team
 * @version 1.1.0
 * @since 1.0.0
 * @see FormSchemaPO
 */
@Mapper
public interface FormSchemaMapper extends BaseMapper<FormSchemaPO> {

    /**
     * 按记录主键执行逻辑删除（{@code deleted = id}）。
     *
     * <p>仅更新未删除记录；MySQL 与 PostgreSQL 通用。</p>
     *
     * @param id 表单元数据主键
     * @return 影响行数
     */
    @Update("UPDATE lowcode_form_schema SET deleted = id, update_time = CURRENT_TIMESTAMP "
            + "WHERE id = #{id} AND deleted = 0")
    int softDeleteById(@Param("id") Long id);
}
