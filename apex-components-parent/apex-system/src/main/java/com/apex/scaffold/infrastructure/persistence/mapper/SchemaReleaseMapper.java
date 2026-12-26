package com.apex.scaffold.infrastructure.persistence.mapper;

import com.apex.scaffold.infrastructure.persistence.po.SchemaReleasePO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 低代码发布快照 Mapper。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper
public interface SchemaReleaseMapper extends BaseMapper<SchemaReleasePO> {

    /**
     * 查询指定租户、类型与编码下的最大发布版本号。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @return 最大版本号；无历史快照时返回 0
     */
    @Select("SELECT COALESCE(MAX(release_version), 0) FROM lowcode_schema_release "
            + "WHERE tenant_id = #{tenantId} AND schema_type = #{schemaType} AND schema_code = #{schemaCode}")
    int maxReleaseVersion(
            @Param("tenantId") String tenantId,
            @Param("schemaType") String schemaType,
            @Param("schemaCode") String schemaCode);

    /**
     * 将当前 ACTIVE 快照置为目标状态（下线/被新版本替换）。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @param newStatus 目标状态
     * @return 影响行数
     */
    @Update("UPDATE lowcode_schema_release SET status = #{newStatus} "
            + "WHERE tenant_id = #{tenantId} AND schema_type = #{schemaType} "
            + "AND schema_code = #{schemaCode} AND status = 'ACTIVE'")
    int deactivateActive(
            @Param("tenantId") String tenantId,
            @Param("schemaType") String schemaType,
            @Param("schemaCode") String schemaCode,
            @Param("newStatus") String newStatus);
}
