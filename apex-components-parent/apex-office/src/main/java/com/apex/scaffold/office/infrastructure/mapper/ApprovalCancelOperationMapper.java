package com.apex.scaffold.office.infrastructure.mapper;

import com.apex.scaffold.office.infrastructure.po.ApprovalCancelOperationPO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 审批撤销操作编排状态 Mapper
 *
 * <p>显式声明租户条件（{@code tenant_code}），不使用数据库方言函数，保证 MySQL 与 PostgreSQL 语义一致。
 *
 * @author Apex Team
 * @since 1.3.2
 */
@Mapper
public interface ApprovalCancelOperationMapper extends BaseMapper<ApprovalCancelOperationPO> {

    /**
     * 按租户与幂等键查询撤销操作记录。
     *
     * @param tenantCode 可信上下文中的租户编码
     * @param idempotencyKey 幂等键
     * @return 撤销操作记录，不存在时返回 null
     */
    @Select("SELECT * FROM off_approval_cancel_operation"
            + " WHERE tenant_code = #{tenantCode}"
            + " AND idempotency_key = #{idempotencyKey}"
            + " AND deleted = 0")
    ApprovalCancelOperationPO selectByTenantAndKey(
            @Param("tenantCode") String tenantCode, @Param("idempotencyKey") String idempotencyKey);
}
