package com.apex.scaffold.domain.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.domain.model.lowcode.FormSchemaEntity;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * 低代码表单元数据仓储接口。
 *
 * <p>定义表单 Schema 元数据的持久化操作契约，由基础设施层基于 MyBatis-Plus 实现。
 * 所有查询均限定在当前租户范围内，租户范围由持久化拦截器追加。</p>
 *
 * <h2>职责范围</h2>
 * <ul>
 *   <li>表单元数据的增删改查</li>
 *   <li>按编码查询与已发布表单清单查询</li>
 *   <li>分页搜索与状态流转后的持久化</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaEntity
 */
public interface FormSchemaRepository {

    /**
     * 根据主键查询表单元数据。
     *
     * @param id 表单元数据主键
     * @return 表单实体，不存在时返回 {@code Mono.empty()}
     */
    Mono<FormSchemaEntity> findById(Long id);

    /**
     * 根据编码查询表单元数据（租户内唯一）。
     *
     * @param code 表单编码
     * @return 表单实体，不存在时返回 {@code Mono.empty()}
     */
    Mono<FormSchemaEntity> findByCode(String code);

    /**
     * 根据编码查询已发布的表单元数据（租户内唯一）。
     *
     * <p>专供运行期只读端点使用，仅返回状态为已发布的记录；草稿状态视为不存在。</p>
     *
     * @param code 表单编码
     * @return 已发布表单实体，不存在或未发布时返回 {@code Mono.empty()}
     */
    Mono<FormSchemaEntity> findPublishedByCode(String code);

    /**
     * 查询指定租户下全部已发布的表单元数据。
     *
     * <p>按创建时间倒序排列，用于运行时下拉选择与页面绑定；租户条件下推到 SQL。</p>
     *
     * @param tenantId 当前租户 ID
     * @return 已发布表单实体列表
     */
    Mono<List<FormSchemaEntity>> findPublished(String tenantId);

    /**
     * 分页搜索表单元数据。
     *
     * @param tenantId 当前租户 ID
     * @param keyword 关键字，模糊匹配编码或名称，可为 {@code null}
     * @param status 状态精确匹配条件（0 草稿 / 1 已发布），可为 {@code null}
     * @param pageNum 页码，从 1 开始
     * @param pageSize 每页大小
     * @return 分页结果
     */
    Mono<PageResponse<FormSchemaEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize);

    /**
     * 新增表单元数据。
     *
     * @param entity 表单实体
     * @return 影响行数
     */
    Mono<Integer> insert(FormSchemaEntity entity);

    /**
     * 根据主键更新表单元数据。
     *
     * @param entity 表单实体
     * @return 影响行数
     */
    Mono<Integer> updateById(FormSchemaEntity entity);

    /**
     * 根据主键逻辑删除表单元数据。
     *
     * @param id 表单元数据主键
     * @return 影响行数
     */
    Mono<Integer> deleteById(Long id);
}
