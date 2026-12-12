package com.apex.scaffold.office.infrastructure.persistence.mapper;

import com.apex.scaffold.office.infrastructure.persistence.po.OfficeMessagePO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 办公消息 Mapper 接口
 *
 * <p>提供办公消息的数据库访问操作。
 *
 * @author Apex Team
 * @since 1.3.0
 */
@Mapper
public interface OfficeMessageMapper extends BaseMapper<OfficeMessagePO> {

    /**
     * 根据平台消息ID查询
     *
     * @param platformMessageId 平台消息ID
     * @param tenantCode 可信上下文中的租户编码
     * @return 消息PO
     */
    @Select("SELECT * FROM office_message WHERE platform_message_id = #{platformMessageId} "
            + "AND tenant_code = #{tenantCode} AND deleted = 0 LIMIT 1")
    OfficeMessagePO findByPlatformMessageId(
            @Param("platformMessageId") String platformMessageId, @Param("tenantCode") String tenantCode);
}
