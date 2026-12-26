package com.apex.scaffold.domain.repository;

import com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * 低代码发布快照仓储接口。
 *
 * <p>所有查询均显式限定租户、类型与编码，租户隔离不依赖隐式拦截器。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
public interface SchemaReleaseRepository {

    /**
     * 查询当前最大发布版本号。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @return 最大版本号，无历史时返回 0
     */
    Mono<Integer> maxReleaseVersion(String tenantId, String schemaType, String schemaCode);

    /**
     * 新增发布快照。
     *
     * @param entity 快照实体
     * @return 影响行数
     */
    Mono<Integer> insert(SchemaReleaseEntity entity);

    /**
     * 将当前 ACTIVE 快照置为 INACTIVE。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @return 影响行数
     */
    Mono<Integer> deactivateActive(String tenantId, String schemaType, String schemaCode);

    /**
     * 查询当前 ACTIVE 快照。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @return ACTIVE 快照，不存在时返回空
     */
    Mono<SchemaReleaseEntity> findActive(String tenantId, String schemaType, String schemaCode);

    /**
     * 查询指定租户与类型下的全部 ACTIVE 快照。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @return ACTIVE 快照列表
     */
    Mono<List<SchemaReleaseEntity>> findActiveList(String tenantId, String schemaType);

    /**
     * 查询某编码的全部历史快照（按版本号倒序）。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @return 快照列表
     */
    Mono<List<SchemaReleaseEntity>> listReleases(String tenantId, String schemaType, String schemaCode);

    /**
     * 查询指定版本快照。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @param releaseVersion 版本号
     * @return 快照，不存在时返回空
     */
    Mono<SchemaReleaseEntity> findByVersion(
            String tenantId, String schemaType, String schemaCode, Integer releaseVersion);

    /**
     * 判断指定编码是否存在 ACTIVE 快照。
     *
     * @param tenantId 租户 ID
     * @param schemaType Schema 类型
     * @param schemaCode Schema 编码
     * @return true 表示存在
     */
    Mono<Boolean> existsActive(String tenantId, String schemaType, String schemaCode);
}
