package com.apex.scaffold.office.infrastructure.mapper;

import com.apex.scaffold.office.infrastructure.po.ApprovalProcessPO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 审批流程Mapper接口
 *
 * <p>提供审批流程的数据库访问操作，继承MyBatis-Plus的BaseMapper获得基础CRUD能力。
 * 全部自定义查询都以 {@code tenant_code} 限定当前租户；历史数值列 {@code tenant_id} 仅为兼容保留。
 *
 * @author Apex Team
 * @since 1.3.0
 */
@Mapper
public interface ApprovalProcessMapper extends BaseMapper<ApprovalProcessPO> {

    /**
     * 根据平台实例ID查询
     *
     * @param platformInstanceId 平台实例ID
     * @param tenantCode 可信上下文中的租户编码
     * @return 审批流程PO
     */
    @Select(
            "SELECT * FROM office_approval_process WHERE platform_instance_id = #{platformInstanceId} AND tenant_code = #{tenantCode} AND deleted = 0")
    ApprovalProcessPO selectByPlatformInstanceId(
            @Param("platformInstanceId") String platformInstanceId, @Param("tenantCode") String tenantCode);

    /**
     * 根据流程实例ID查询
     *
     * @param processInstanceId 流程实例ID
     * @param tenantCode 可信上下文中的租户编码
     * @return 审批流程PO
     */
    @Select(
            "SELECT * FROM office_approval_process WHERE process_instance_id = #{processInstanceId} AND tenant_code = #{tenantCode} AND deleted = 0")
    ApprovalProcessPO selectByProcessInstanceId(
            @Param("processInstanceId") String processInstanceId, @Param("tenantCode") String tenantCode);

    /**
     * 查询租户下全部未删除审批流程。
     *
     * <p>已办筛选依赖 records JSON，统一在仓储层解析，避免不同数据库 JSON 查询方言差异。
     *
     * @param tenantCode 可信上下文中的租户编码
     * @return 审批流程列表
     */
    @Select(
            "SELECT * FROM office_approval_process WHERE tenant_code = #{tenantCode} AND deleted = 0 ORDER BY created_at DESC")
    List<ApprovalProcessPO> selectAllByTenant(@Param("tenantCode") String tenantCode);

    /**
     * 查询用户发起的审批流程列表
     *
     * @param initiatorId 发起人ID
     * @param tenantCode 可信上下文中的租户编码
     * @return 审批流程列表
     */
    @Select(
            "SELECT * FROM office_approval_process WHERE initiator_id = #{initiatorId} AND tenant_code = #{tenantCode} AND deleted = 0 ORDER BY created_at DESC")
    List<ApprovalProcessPO> selectByInitiator(
            @Param("initiatorId") String initiatorId, @Param("tenantCode") String tenantCode);

    /**
     * 查询租户下待审批与进行中的流程列表（含审批人字段原文）。
     *
     * <p>审批人归属由仓储层解析 {@code current_approver_ids} JSON 数组后过滤：
     * {@code JSON_CONTAINS}/{@code JSON_QUOTE} 为 MySQL 专有函数，H2 basic 档与
     * PostgreSQL 均不支持，与本文件 {@code selectAllByTenant} 的方言规避口径一致。
     *
     * @param tenantCode 可信上下文中的租户编码
     * @return 待审批与进行中的流程列表
     */
    @Select(
            "SELECT * FROM office_approval_process "
                    + "WHERE status IN ('PENDING', 'IN_PROGRESS') AND tenant_code = #{tenantCode} AND deleted = 0 ORDER BY created_at DESC")
    List<ApprovalProcessPO> selectPendingByTenant(@Param("tenantCode") String tenantCode);
}
