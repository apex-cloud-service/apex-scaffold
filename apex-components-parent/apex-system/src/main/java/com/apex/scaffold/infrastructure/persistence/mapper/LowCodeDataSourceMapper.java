package com.apex.scaffold.infrastructure.persistence.mapper;

import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataSourcePO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 低代码数据源注册 Mapper。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper
public interface LowCodeDataSourceMapper extends BaseMapper<LowCodeDataSourcePO> {

    /**
     * 按主键执行逻辑删除（{@code deleted = id}）。
     *
     * @param id 主键
     * @return 影响行数
     */
    @Update("UPDATE lowcode_data_source SET deleted = id, update_time = CURRENT_TIMESTAMP "
            + "WHERE id = #{id} AND deleted = 0")
    int softDeleteById(@Param("id") Long id);
}
