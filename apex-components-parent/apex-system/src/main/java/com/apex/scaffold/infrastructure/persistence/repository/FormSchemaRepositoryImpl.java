package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.model.lowcode.FormSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.FormSchemaRepository;
import com.apex.scaffold.infrastructure.persistence.converter.FormSchemaPoConverter;
import com.apex.scaffold.infrastructure.persistence.mapper.FormSchemaMapper;
import com.apex.scaffold.infrastructure.persistence.po.FormSchemaPO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * {@link FormSchemaRepository} 的 MyBatis-Plus 实现（基础设施层）。
 *
 * <p>负责低代码表单元数据的持久化读写，通过 {@link FormSchemaPoConverter}
 * 在领域实体与 {@link FormSchemaPO} 之间转换，阻塞操作调度到 JDBC 专用线程池执行；
 * 租户范围由持久化拦截器追加。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see FormSchemaRepository
 */
@Repository
@RequiredArgsConstructor
public class FormSchemaRepositoryImpl implements FormSchemaRepository {

    /**
     * 低代码表单 Mapper。
     */
    private final FormSchemaMapper formSchemaMapper;

    /**
     * 低代码表单实体与持久化对象转换器。
     */
    private final FormSchemaPoConverter formSchemaPoConverter;

    /**
     * 根据 ID 查询低代码表单。
     *
     * @param id 表单主键
     * @return 表单实体，未找到时返回 {@link Mono#empty()}
     */
    @Override
    public Mono<FormSchemaEntity> findById(Long id) {
        return Mono.fromCallable(() -> formSchemaMapper.selectById(id))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(formSchemaPoConverter.toEntity(po)));
    }

    /**
     * 根据表单编码查询低代码表单。
     *
     * @param code 表单编码
     * @return 表单实体，未找到时返回 {@link Mono#empty()}
     */
    @Override
    public Mono<FormSchemaEntity> findByCode(String code) {
        return Mono.fromCallable(() -> formSchemaMapper.selectOne(
                        ConditionUtil.lambda(FormSchemaPO.class).eq(FormSchemaPO::getCode, code)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(formSchemaPoConverter.toEntity(po)));
    }

    /**
     * 根据编码查询已发布的低代码表单。
     *
     * @param code 表单编码
     * @return 已发布表单实体，不存在或未发布时返回 {@link Mono#empty()}
     */
    @Override
    public Mono<FormSchemaEntity> findPublishedByCode(String code) {
        return Mono.fromCallable(() -> formSchemaMapper.selectOne(ConditionUtil.lambda(FormSchemaPO.class)
                        .eq(FormSchemaPO::getCode, code)
                        .eq(FormSchemaPO::getStatus, SchemaStatus.PUBLISHED.getCode())))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .flatMap(po -> po == null ? Mono.empty() : Mono.just(formSchemaPoConverter.toEntity(po)));
    }

    /**
     * 查询全部已发布的低代码表单。
     *
     * <p>按创建时间倒序返回当前租户下状态为已发布的表单。</p>
     *
     * @return 已发布表单实体列表
     */
    @Override
    public Mono<List<FormSchemaEntity>> findPublished(String tenantId) {
        return Mono.fromCallable(() -> formSchemaMapper.selectList(ConditionUtil.lambda(FormSchemaPO.class)
                        .eq(FormSchemaPO::getTenantId, tenantId)
                        .eq(FormSchemaPO::getStatus, SchemaStatus.PUBLISHED.getCode())
                        .orderByDesc(FormSchemaPO::getCreateTime)))
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .map(formSchemaPoConverter::toEntityList);
    }

    /**
     * 分页查询低代码表单（显式按租户过滤，保证分页总数与列表同口径）。
     *
     * @param tenantId 当前租户 ID
     * @param keyword 关键字，模糊匹配编码或名称，可为 {@code null}
     * @param status 发布状态精确匹配条件，可为 {@code null}
     * @param pageNum 页码，从 1 开始
     * @param pageSize 每页大小
     * @return 分页结果
     */
    @Override
    public Mono<PageResponse<FormSchemaEntity>> search(
            String tenantId, String keyword, Integer status, int pageNum, int pageSize) {
        return Mono.fromCallable(() -> {
                    Page<FormSchemaPO> page = new Page<>(pageNum, pageSize);
                    var wrapper = ConditionUtil.lambda(FormSchemaPO.class)
                            .eq(FormSchemaPO::getTenantId, tenantId)
                            .eq(status != null, FormSchemaPO::getStatus, status)
                            .orderByDesc(FormSchemaPO::getCreateTime);
                    if (keyword != null && !keyword.isBlank()) {
                        wrapper.and(
                                w -> w.like(FormSchemaPO::getCode, keyword).or().like(FormSchemaPO::getName, keyword));
                    }
                    formSchemaMapper.selectPage(page, wrapper);
                    return PageResponse.of(
                            formSchemaPoConverter.toEntityList(page.getRecords()), page.getTotal(), pageNum, pageSize);
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 新增低代码表单。
     *
     * @param entity 表单实体
     * @return 影响行数
     */
    @Override
    public Mono<Integer> insert(FormSchemaEntity entity) {
        return Mono.fromCallable(() -> {
                    FormSchemaPO po = formSchemaPoConverter.toPo(entity);
                    int rows = formSchemaMapper.insert(po);
                    if (rows > 0) {
                        entity.setId(po.getId());
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 更新低代码表单。
     *
     * @param entity 表单实体
     * @return 影响行数
     */
    @Override
    public Mono<Integer> updateById(FormSchemaEntity entity) {
        return Mono.fromCallable(() -> {
                    FormSchemaPO po = formSchemaPoConverter.toPo(entity);
                    int rows = formSchemaMapper.updateById(po);
                    if (rows > 0 && po.getLockVersion() != null) {
                        entity.setLockVersion(po.getLockVersion());
                    }
                    return rows;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    /**
     * 删除低代码表单。
     *
     * @param id 表单主键
     * @return 影响行数
     */
    @Override
    public Mono<Integer> deleteById(Long id) {
        return Mono.fromCallable(() -> formSchemaMapper.softDeleteById(id)).subscribeOn(BlockingIoSchedulers.jdbc());
    }
}
