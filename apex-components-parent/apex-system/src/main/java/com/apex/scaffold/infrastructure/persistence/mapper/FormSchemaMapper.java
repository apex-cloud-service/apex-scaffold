package com.apex.scaffold.infrastructure.persistence.mapper;

import com.apex.scaffold.infrastructure.persistence.po.FormSchemaPO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 低代码表单元数据 Mapper。
 *
 * <p>继承 MyBatis-Plus {@link BaseMapper}，提供 {@link FormSchemaPO} 的基础 CRUD 与分页能力，
 * 复杂条件查询通过通用 Wrapper 构造，不额外编写 XML 映射。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaPO
 */
@Mapper
public interface FormSchemaMapper extends BaseMapper<FormSchemaPO> {}
