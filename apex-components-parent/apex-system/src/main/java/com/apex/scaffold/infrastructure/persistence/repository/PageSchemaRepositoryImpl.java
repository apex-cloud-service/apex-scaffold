package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.PageSchemaRepository;
import com.apex.scaffold.infrastructure.persistence.converter.PageSchemaPoConverter;
import com.apex.scaffold.infrastructure.persistence.mapper.PageSchemaMapper;
import com.apex.scaffold.infrastructure.persistence.po.PageSchemaPO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * {@link PageSchemaRepository} 的 MyBatis-Plus 实现（基础设施层）。
 *
 * <p>负责低代码页面元数据的持久化读写，通过 {@link PageSchemaPoConverter}
 * 在领域实体与 {@link PageSchemaPO} 之间转换，阻塞操作调度到 JDBC 专用线程池执行；
 * 租户范围由持久化拦截器追加。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaRepository
 */
@Repository
@RequiredArgsConstructor
public class PageSchemaRepositoryImpl implements PageSchemaRepository {

    /**
     * 低代码页面 Mapper。
     */
    private final PageSchemaMapper pageSchemaMapper;

    /**
     * 低代码页面实体与持久化对象转换器。
     */
    private final PageSchemaPoConverter pageSchemaPoConverter;

    /**
     * 根据 ID 查询低代码页面。
     *
     * @param id 页面主键
     * @return 页面实体，未找到时返回 {@link Mono#empty()}
     */
    @Override
    public Mono<PageSchemaEntity> findById(Long id) {
        return Mono.fromCallable(() -> pageSchemaMapper.selectById(id))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(pageSchemaPoConverter.toEntity(po)));
    }

    /**
     * 根据页面编码查询低代码页面。
     *
     * @param code 页面编码
     * @return 页面实体，未找到时返回 {@link Mono#empty()}
     */
    @Override
    public Mono<PageSchemaEntity> findByCode(String code) {
        return Mono.fromCallable(() -> pageSchemaMapper.selectOne(
                        ConditionUtil.lambda(PageSchemaPO.class).eq(PageSchemaPO::getCode, code)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(pageSchemaPoConverter.toEntity(po)));
    }

    /**
     * 根据编码查询已发布的低代码页面。
     *
     * @param code 页面编码
     * @return 已发布页面实体，不存在或未发布时返回 {@link Mono#empty()}
     */
    @Override
    public Mono<PageSchemaEntity> findPublishedByCode(String code) {
        return Mono.fromCallable(() -> pageSchemaMapper.selectOne(ConditionUtil.lambda(PageSchemaPO.class)
                        .eq(PageSchemaPO::getCode, code)
                        .eq(PageSchemaPO::getStatus, SchemaStatus.PUBLISHED.getCode())))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(pageSchemaPoConverter.toEntity(po)));
    }

    /**
     * 查询全部已发布的低代码页面。
     *
     * @return 已发布页面实体列表
     */
    @Override
    public Mono<List<PageSchemaEntity>> findPublishedList(String tenantId) {
        return Mono.fromCallable(() -> pageSchemaMapper.selectList(ConditionUtil.lambda(PageSchemaPO.class)
                        .eq(PageSchemaPO::getTenantId, tenantId)
                        .eq(PageSchemaPO::getStatus, SchemaStatus.PUBLISHED.getCode())
                        .orderByDesc(PageSchemaPO::getCreateTime)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .map(pageSchemaPoConverter::toEntityList);
    }

    /**
     * 分页查询低代码页面（显式按租户过滤，保证分页总数与列表同口径）。
     *
     * @param tenantId 当前租户 ID
     * @param keyword 关键字，模糊匹配编码或名称，可为 {@code null}
     * @param status 发布状态精确匹配条件，可为 {@code null}
     * @param pageNum 页码，从 1 开始
     * @param pageSize 每页大小
     * @return 分页结果
     */
    @Override
    public Mono<PageResponse<PageSchemaEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize) {
        return Mono.fromCallable(() -> {
                    Page<PageSchemaPO> page = new Page<>(pageNum, pageSize);
                    var wrapper = ConditionUtil.lambda(PageSchemaPO.class)
                            .eq(PageSchemaPO::getTenantId, tenantId)
                            .eq(status != null, PageSchemaPO::getStatus, status)
                            .orderByDesc(PageSchemaPO::getCreateTime);
                    if (keyword != null && !keyword.isBlank()) {
                        wrapper.and(
                                w -> w.like(PageSchemaPO::getCode, keyword).or().like(PageSchemaPO::getName, keyword));
                    }
                    pageSchemaMapper.selectPage(page, wrapper);
                    return PageResponse.of(
                            pageSchemaPoConverter.toEntityList(page.getRecords()), page.getTotal(), pageNum, pageSize);
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 新增低代码页面。
     *
     * @param entity 页面实体
     * @return 影响行数
     */
    @Override
    public Mono<Integer> insert(PageSchemaEntity entity) {
        return Mono.fromCallable(() -> {
                    PageSchemaPO po = pageSchemaPoConverter.toPo(entity);
                    int rows = pageSchemaMapper.insert(po);
                    if (rows > 0) {
                        entity.setId(po.getId());
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 更新低代码页面。
     *
     * @param entity 页面实体
     * @return 影响行数
     */
    @Override
    public Mono<Integer> updateById(PageSchemaEntity entity) {
        return Mono.fromCallable(() -> {
                    PageSchemaPO po = pageSchemaPoConverter.toPo(entity);
                    int rows = pageSchemaMapper.updateById(po);
                    if (rows > 0 && po.getLockVersion() != null) {
                        entity.setLockVersion(po.getLockVersion());
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 删除低代码页面。
     *
     * @param id 页面主键
     * @return 影响行数
     */
    @Override
    public Mono<Integer> deleteById(Long id) {
        return Mono.fromCallable(() -> pageSchemaMapper.softDeleteById(id)).subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 判断指定租户内路由路径是否已被其他未删除页面占用。
     *
     * @param tenantId 租户 ID
     * @param routePath 路由路径
     * @param excludeId 排除的页面主键（更新场景传当前页面 ID，创建场景为 {@code null}）
     * @return true 表示已存在占用
     */
    @Override
    public Mono<Boolean> existsByRoutePath(String tenantId, String routePath, Long excludeId) {
        return Mono.fromCallable(() -> {
                    var wrapper = ConditionUtil.lambda(PageSchemaPO.class)
                            .eq(PageSchemaPO::getTenantId, tenantId)
                            .eq(PageSchemaPO::getRoutePath, routePath)
                            .ne(excludeId != null, PageSchemaPO::getId, excludeId);
                    Long count = pageSchemaMapper.selectCount(wrapper);
                    return count != null && count > 0;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }
}
