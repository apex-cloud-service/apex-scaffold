package com.apex.scaffold.domain.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity;
import reactor.core.publisher.Mono;

/**
 * 低代码数据源注册仓储接口。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
public interface LowCodeDataSourceRepository {

    /**
     * 按主键查询数据源。
     *
     * @param id 主键
     * @return 数据源实体，不存在返回空
     */
    Mono<LowCodeDataSourceEntity> findById(Long id);

    /**
     * 按编码查询当前租户数据源（草稿或已发布）。
     *
     * @param code 数据源编码
     * @return 数据源实体，不存在返回空
     */
    Mono<LowCodeDataSourceEntity> findByCode(String code);

    /**
     * 按编码查询指定租户已发布数据源。
     *
     * @param tenantId 租户 ID
     * @param code 数据源编码
     * @return 已发布数据源实体，不存在返回空
     */
    Mono<LowCodeDataSourceEntity> findPublishedByCode(String tenantId, String code);

    /**
     * 分页搜索数据源。
     *
     * @param tenantId 租户 ID
     * @param keyword 关键字（编码或名称）
     * @param status 状态过滤（0 草稿 / 1 已发布）
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    Mono<PageResponse<LowCodeDataSourceEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize);

    /**
     * 新增数据源。
     *
     * @param entity 数据源实体
     * @return 影响行数
     */
    Mono<Integer> insert(LowCodeDataSourceEntity entity);

    /**
     * 更新数据源。
     *
     * @param entity 数据源实体
     * @return 影响行数
     */
    Mono<Integer> updateById(LowCodeDataSourceEntity entity);

    /**
     * 逻辑删除数据源。
     *
     * @param id 主键
     * @return 影响行数
     */
    Mono<Integer> deleteById(Long id);
}
