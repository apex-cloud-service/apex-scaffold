package com.apex.scaffold.domain.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * 低代码页面元数据仓储接口。
 *
 * <p>定义页面 Schema 元数据的持久化操作契约，由基础设施层基于 MyBatis-Plus 实现。
 * 所有查询均限定在当前租户范围内，租户范围由持久化拦截器追加。</p>
 *
 * <h2>职责范围</h2>
 * <ul>
 *   <li>页面元数据的增删改查</li>
 *   <li>按编码查询与已发布页面清单查询</li>
 *   <li>分页搜索与状态流转后的持久化</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaEntity
 */
public interface PageSchemaRepository {

    /**
     * 根据主键查询页面元数据。
     *
     * @param id 页面元数据主键
     * @return 页面实体，不存在时返回 {@code Mono.empty()}
     */
    Mono<PageSchemaEntity> findById(Long id);

    /**
     * 根据编码查询页面元数据（租户内唯一）。
     *
     * @param code 页面编码
     * @return 页面实体，不存在时返回 {@code Mono.empty()}
     */
    Mono<PageSchemaEntity> findByCode(String code);

    /**
     * 根据编码查询已发布的页面元数据（租户内唯一）。
     *
     * <p>专供运行期只读端点使用，仅返回状态为已发布的记录；草稿状态视为不存在。</p>
     *
     * @param code 页面编码
     * @return 已发布页面实体，不存在或未发布时返回 {@code Mono.empty()}
     */
    Mono<PageSchemaEntity> findPublishedByCode(String code);

    /**
     * 查询指定租户下全部已发布的页面元数据。
     *
     * <p>按创建时间倒序排列，用于动态路由注册与运行期渲染；租户条件下推到 SQL。</p>
     *
     * @param tenantId 当前租户 ID
     * @return 已发布页面实体列表
     */
    Mono<List<PageSchemaEntity>> findPublishedList(String tenantId);

    /**
     * 分页搜索页面元数据。
     *
     * @param tenantId 当前租户 ID
     * @param keyword 关键字，模糊匹配编码或名称，可为 {@code null}
     * @param status 状态精确匹配条件（0 草稿 / 1 已发布），可为 {@code null}
     * @param pageNum 页码，从 1 开始
     * @param pageSize 每页大小
     * @return 分页结果
     */
    Mono<PageResponse<PageSchemaEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize);

    /**
     * 新增页面元数据。
     *
     * @param entity 页面实体
     * @return 影响行数
     */
    Mono<Integer> insert(PageSchemaEntity entity);

    /**
     * 根据主键更新页面元数据。
     *
     * @param entity 页面实体
     * @return 影响行数
     */
    Mono<Integer> updateById(PageSchemaEntity entity);

    /**
     * 根据主键逻辑删除页面元数据。
     *
     * @param id 页面元数据主键
     * @return 影响行数
     */
    Mono<Integer> deleteById(Long id);

    /**
     * 判断指定租户内路由路径是否已被其他未删除页面占用。
     *
     * @param tenantId 租户 ID
     * @param routePath 路由路径
     * @param excludeId 排除的页面主键（更新场景传当前页面 ID，创建场景为 {@code null}）
     * @return true 表示已存在占用
     */
    Mono<Boolean> existsByRoutePath(String tenantId, String routePath, Long excludeId);
}
