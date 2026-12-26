package com.apex.scaffold.domain.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * 低代码数据模型元数据仓储端口。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
public interface LowCodeDataModelRepository {

    /**
     * 按主键查询模型（含字段与关系）。
     *
     * @param id 主键
     * @return 模型实体
     */
    Mono<LowCodeDataModelEntity> findById(Long id);

    /**
     * 按租户与编码查询模型（含字段与关系）。
     *
     * @param tenantId 租户
     * @param code 模型编码
     * @return 模型实体
     */
    Mono<LowCodeDataModelEntity> findByCode(String tenantId, String code);

    /**
     * 分页查询模型（仅主表信息）。
     *
     * @param tenantId 租户
     * @param keyword 关键字
     * @param status 状态
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    Mono<PageResponse<LowCodeDataModelEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize);

    /**
     * 查询租户全部模型（含字段与关系，用于导出）。
     *
     * @param tenantId 租户
     * @return 模型列表
     */
    Mono<List<LowCodeDataModelEntity>> findAllWithDetails(String tenantId);

    /**
     * 新增模型（含字段与关系）。
     *
     * @param entity 模型实体
     * @return 影响行数
     */
    Mono<Integer> insert(LowCodeDataModelEntity entity);

    /**
     * 更新模型（整体替换字段与关系）。
     *
     * @param entity 模型实体
     * @return 影响行数
     */
    Mono<Integer> updateById(LowCodeDataModelEntity entity);

    /**
     * 逻辑删除模型及其字段与关系。
     *
     * @param id 主键
     * @return 影响行数
     */
    Mono<Integer> deleteById(Long id);
}
