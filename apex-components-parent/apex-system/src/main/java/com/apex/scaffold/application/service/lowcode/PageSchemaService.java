package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.assembler.lowcode.PageSchemaAssembler;
import com.apex.scaffold.application.dto.lowcode.PageSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.PublishedPageDTO;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.PageSchemaRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 低代码页面 Schema 应用服务。
 *
 * <p>负责页面元数据的创建、更新、删除、分页查询、按编码查询、发布/下线与已发布清单，
 * 编排租户隔离校验、schema 白名单结构校验与领域实体状态流转。</p>
 *
 * <p>写操作前通过 {@link TenantGuard#assertActive()} 校验租户可用性；
 * 所有查询与写入均校验租户归属，不越权访问其他租户数据。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see PageSchemaRepository
 * @see SchemaJsonValidator
 * @see PageSchemaAssembler
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PageSchemaService {

    /**
     * 页面 Schema 领域仓储。
     */
    private final PageSchemaRepository pageSchemaRepository;

    /**
     * 页面实体与 DTO 转换器。
     */
    private final PageSchemaAssembler pageSchemaAssembler;

    /**
     * 页面 Schema 结构校验器。
     */
    private final SchemaJsonValidator schemaJsonValidator;

    /**
     * 租户可用性守卫。
     */
    private final TenantGuard tenantGuard;

    /**
     * 创建低代码页面草稿。
     *
     * <p>校验租户可用性与 schema 合法性，并保证页面编码在当前租户内唯一，
     * 新记录初始状态为草稿。</p>
     *
     * @param request 页面创建请求
     * @return 创建后的页面 DTO
     */
    public Mono<PageSchemaDTO> create(PageSchemaRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> validateSchema(request.getSchemaJson())
                                .then(ensureCodeAvailable(request.getCode(), null))
                                .then(Mono.defer(() -> {
                                    PageSchemaEntity entity = pageSchemaAssembler.toEntity(request);
                                    entity.setTenantId(tenant);
                                    entity.setStatus(SchemaStatus.DRAFT.getCode());
                                    return pageSchemaRepository
                                            .insert(entity)
                                            .thenReturn(pageSchemaAssembler.toDTO(entity));
                                })))));
    }

    /**
     * 更新低代码页面草稿。
     *
     * <p>校验租户归属、schema 合法性、编码唯一性与乐观锁版本后覆盖可编辑业务字段，
     * 保留主键、租户与状态。已发布的页面不允许直接更新，需先下线；
     * 请求必须携带与当前记录一致的乐观锁版本号，否则返回参数错误。</p>
     *
     * @param id 页面主键
     * @param request 页面更新请求
     * @return 更新后的页面 DTO
     */
    public Mono<PageSchemaDTO> update(Long id, PageSchemaRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> validateSchema(request.getSchemaJson())
                                .then(Mono.defer(() -> pageSchemaRepository.findById(id)))
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> requireDraftAndVersion(entity, request.getVersion())
                                        .thenReturn(entity))
                                .flatMap(entity -> ensureCodeAvailable(request.getCode(), id)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    pageSchemaAssembler.updateEntity(request, entity);
                                    return pageSchemaRepository
                                            .updateById(entity)
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(pageSchemaAssembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                }))));
    }

    /**
     * 删除低代码页面。
     *
     * <p>已发布的页面不允许删除，需先下线；校验租户归属后执行逻辑删除。</p>
     *
     * @param id 页面主键
     * @return 是否删除成功
     */
    public Mono<Boolean> delete(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> pageSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    if (entity.isPublished()) {
                                        return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "页面已发布，请先下线"));
                                    }
                                    return Mono.just(entity);
                                })
                                .flatMap(entity -> pageSchemaRepository.deleteById(id))
                                .map(rows -> rows > 0))));
    }

    /**
     * 按主键查询低代码页面。
     *
     * <p>校验租户归属，页面不存在时返回 {@link ResultCode#NOT_FOUND} 业务异常。</p>
     *
     * @param id 页面主键
     * @return 页面 DTO
     */
    public Mono<PageSchemaDTO> findById(Long id) {
        return tenantId()
                .flatMap(tenant -> pageSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .map(pageSchemaAssembler::toDTO));
    }

    /**
     * 按编码查询已发布的低代码页面（运行期只读端点）。
     *
     * <p>仅已发布的页面可见；页面不存在或仍为草稿时返回 {@link ResultCode#NOT_FOUND} 业务异常，
     * 草稿不对外暴露。</p>
     *
     * @param code 页面编码
     * @return 已发布页面 DTO
     */
    public Mono<PageSchemaDTO> getByCode(String code) {
        return tenantId()
                .flatMap(tenant -> requireCode(code)
                        .then(Mono.defer(() -> pageSchemaRepository.findPublishedByCode(code)))
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .map(pageSchemaAssembler::toDTO));
    }

    /**
     * 分页查询当前租户的低代码页面。
     *
     * <p>过滤与分页在数据库侧完成，返回真实总数，前端按 {@link PageResponse} 渲染分页器。</p>
     *
     * @param keyword 关键字（匹配编码或名称），可为空
     * @param status 发布状态：0 草稿 / 1 已发布，为空时查询全部
     * @param pageNum 页码（从 1 开始）
     * @param pageSize 每页大小
     * @return 页面分页结果
     */
    public Mono<PageResponse<PageSchemaDTO>> list(String keyword, Integer status, int pageNum, int pageSize) {
        validatePage(pageNum, pageSize);
        return tenantId()
                .flatMap(tenant -> pageSchemaRepository
                        .search(keyword, status, pageNum, pageSize)
                        .map(page -> {
                            List<PageSchemaDTO> records = page.getRecords().stream()
                                    .filter(item -> tenant.equals(item.getTenantId()))
                                    .map(pageSchemaAssembler::toDTO)
                                    .toList();
                            long total = records.size() == page.getRecords().size() ? page.getTotal() : records.size();
                            return PageResponse.of(records, total, pageNum, pageSize);
                        }));
    }

    /**
     * 发布低代码页面。
     *
     * <p>校验租户归属与 schema 合法性后将状态置为已发布。</p>
     *
     * @param id 页面主键
     * @return 发布后的页面 DTO
     */
    public Mono<PageSchemaDTO> publish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> pageSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity ->
                                        validateSchema(entity.getSchemaJson()).thenReturn(entity))
                                .flatMap(entity -> {
                                    entity.publish();
                                    return pageSchemaRepository
                                            .updateById(entity)
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(pageSchemaAssembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                }))));
    }

    /**
     * 下线低代码页面。
     *
     * <p>校验租户归属后将状态回退为草稿。</p>
     *
     * @param id 页面主键
     * @return 下线后的页面 DTO
     */
    public Mono<PageSchemaDTO> unpublish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> pageSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    entity.unpublish();
                                    return pageSchemaRepository
                                            .updateById(entity)
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(pageSchemaAssembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                }))));
    }

    /**
     * 查询当前租户已发布页面清单（路由注册用）。
     *
     * <p>仅返回编码、名称、路由路径、图标与权限码等轻量摘要，供前端动态路由并行拉取。</p>
     *
     * @return 已发布页面摘要列表
     */
    public Mono<List<PublishedPageDTO>> publishedList() {
        return tenantId()
                .flatMap(tenant -> pageSchemaRepository
                        .findPublishedList()
                        .map(entities -> entities.stream()
                                .filter(item -> tenant.equals(item.getTenantId()))
                                .map(pageSchemaAssembler::toPublishedDTO)
                                .toList()));
    }

    /**
     * 校验 schema 合法性并映射领域异常为业务参数错误。
     *
     * @param schemaJson 页面 Schema JSON
     * @return 校验通过时返回空 Mono，否则返回参数错误异常
     */
    private Mono<Void> validateSchema(String schemaJson) {
        return Mono.defer(() -> {
            try {
                schemaJsonValidator.validatePageSchema(schemaJson);
                return Mono.empty();
            } catch (SchemaValidationException e) {
                return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, e.getMessage()));
            }
        });
    }

    /**
     * 校验编码在当前租户内未被其他记录占用。
     *
     * @param code 页面编码
     * @param currentId 当前记录主键（创建时为 {@code null}）
     * @return 可用时返回空 Mono，已占用时返回参数错误异常
     */
    private Mono<Void> ensureCodeAvailable(String code, Long currentId) {
        return pageSchemaRepository
                .findByCode(code)
                .flatMap(existing -> {
                    if (currentId == null || !currentId.equals(existing.getId())) {
                        return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "页面编码已存在"));
                    }
                    return Mono.empty();
                })
                .then();
    }

    /**
     * 校验页面处于草稿状态且请求携带的乐观锁版本与当前记录一致。
     *
     * @param entity 当前页面实体
     * @param version 请求携带的乐观锁版本号
     * @return 校验通过时返回空 Mono，否则返回参数错误异常
     */
    private Mono<Void> requireDraftAndVersion(PageSchemaEntity entity, Integer version) {
        if (entity.isPublished()) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "页面已发布，请先下线"));
        }
        if (version == null) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "乐观锁版本号不能为空"));
        }
        if (!version.equals(entity.getLockVersion())) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试"));
        }
        return Mono.empty();
    }

    /**
     * 校验页面编码参数非空白。
     *
     * @param code 页面编码
     * @return 编码合法时返回空 Mono
     */
    private Mono<Void> requireCode(String code) {
        if (code == null || code.isBlank()) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "页面编码不能为空"));
        }
        return Mono.empty();
    }

    /**
     * 从 Reactor 上下文读取当前租户 ID。
     *
     * @return 租户 ID，上下文缺失时返回禁止访问异常
     */
    private Mono<String> tenantId() {
        return Mono.deferContextual(context -> {
            String tenant = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
            return tenant == null || tenant.isBlank()
                    ? Mono.error(new BusinessException(ResultCode.FORBIDDEN, "租户上下文不能为空"))
                    : Mono.just(tenant);
        });
    }

    /**
     * 校验实体租户归属与当前租户一致。
     *
     * @param entityTenant 实体所属租户
     * @param tenant 当前租户
     * @return 归属一致时返回空 Mono，否则返回禁止访问异常
     */
    private Mono<Void> requireTenant(String entityTenant, String tenant) {
        if (!tenant.equals(entityTenant)) {
            return Mono.error(new BusinessException(ResultCode.FORBIDDEN, "无权访问其他租户的数据"));
        }
        return Mono.empty();
    }

    /**
     * 校验分页参数为正数。
     *
     * @param pageNum 页码
     * @param pageSize 每页大小
     */
    private void validatePage(int pageNum, int pageSize) {
        if (pageNum < 1 || pageSize < 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "分页参数必须为正数");
        }
    }
}
