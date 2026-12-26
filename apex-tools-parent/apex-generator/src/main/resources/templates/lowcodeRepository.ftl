package com.apex.scaffold.${modelCode}.domain.repository;

import com.apex.scaffold.${modelCode}.domain.model.${entityName}Entity;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * ${name}仓储接口。
 *
 * <p>由低代码数据模型 {@code ${modelCode}} 生成，定义${name}的持久化读写契约，
 * 所有方法返回响应式 {@link Mono}。</p>
 *
 * @author ${author}
 * @version 1.0.0
 * @since 1.0.0
 */
public interface ${entityName}Repository {

    /**
     * 根据 ID 查询${name}。
     *
     * @param id ${name} ID
     * @return ${name}实体，未找到时返回 {@link Mono#empty()}
     */
    Mono<${entityName}Entity> findById(Long id);

    /**
     * 查询全部${name}。
     *
     * @return ${name}实体列表
     */
    Mono<List<${entityName}Entity>> findAll();

    /**
     * 新增${name}。
     *
     * @param entity ${name}实体
     * @return 影响行数
     */
    Mono<Integer> insert(${entityName}Entity entity);

    /**
     * 更新${name}。
     *
     * @param entity ${name}实体
     * @return 影响行数
     */
    Mono<Integer> updateById(${entityName}Entity entity);

    /**
     * 删除${name}。
     *
     * <p>基于 {@code deleted} 字段的逻辑删除。</p>
     *
     * @param id ${name} ID
     * @return 影响行数
     */
    Mono<Integer> deleteById(Long id);
}
