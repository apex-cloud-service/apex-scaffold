package com.apex.scaffold.domain.repository;

import com.apex.scaffold.domain.model.lowcode.LowCodeMaterialEntity;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * 低代码物料注册仓储接口。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
public interface LowCodeMaterialRepository {

    /**
     * 查询指定租户已发布物料。
     *
     * @param tenantId 租户 ID
     * @return 已发布物料列表
     */
    Mono<List<LowCodeMaterialEntity>> findPublished(String tenantId);

    /**
     * 判断指定租户是否存在已发布物料键。
     *
     * @param tenantId 租户 ID
     * @param code 物料键
     * @return 存在返回 {@code true}
     */
    Mono<Boolean> existsPublishedCode(String tenantId, String code);
}
