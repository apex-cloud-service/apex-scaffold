package com.apex.scaffold.infrastructure.persistence.mapper;

import com.apex.scaffold.infrastructure.persistence.po.LowCodeDataRelationPO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 低代码数据模型关系 Mapper。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper
public interface LowCodeDataRelationMapper extends BaseMapper<LowCodeDataRelationPO> {

    /**
     * 物理清理指定模型的全部关系元数据（用于保存时整体替换）。
     *
     * @param modelId 模型主键
     * @return 影响行数
     */
    @Delete("DELETE FROM lowcode_data_relation WHERE model_id = #{modelId}")
    int deleteByModelId(@Param("modelId") Long modelId);
}
