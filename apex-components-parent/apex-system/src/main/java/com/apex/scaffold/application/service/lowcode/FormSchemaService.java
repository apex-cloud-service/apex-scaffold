package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.assembler.lowcode.FormSchemaAssembler;
import com.apex.scaffold.application.dto.lowcode.FormSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.FormSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.PublishedFormDTO;
import com.apex.scaffold.application.dto.lowcode.SchemaDiffDTO;
import com.apex.scaffold.application.dto.lowcode.SchemaReleaseDTO;
import com.apex.scaffold.application.dto.lowcode.SchemaReleaseSummaryDTO;
import com.apex.scaffold.application.dto.lowcode.ValidationErrorDTO;
import com.apex.scaffold.application.dto.lowcode.ValidationResultDTO;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.apex.scaffold.domain.model.lowcode.FormSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseMeta;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.model.lowcode.SchemaType;
import com.apex.scaffold.domain.repository.FormSchemaRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 低代码表单 Schema 应用服务。
 *
 * <p>负责表单元数据的创建、更新、删除、分页查询、按编码查询、发布/下线与已发布清单，
 * 编排租户隔离校验、schema 白名单结构校验与领域实体状态流转。</p>
 *
 * <p>发布采用「工作副本 + 不可变发布快照」模型：编辑只修改工作副本，运行期
 * {@code by-code} 只读取 ACTIVE 快照；历史版本可查询、对比与回滚。</p>
 *
 * @author Apex Team
 * @version 1.1.0
 * @since 1.0.0
 * @see FormSchemaRepository
 * @see SchemaJsonValidator
 * @see FormSchemaAssembler
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormSchemaService {

    /** 表单 Schema 领域仓储。 */
    private final FormSchemaRepository formSchemaRepository;

    /** 表单实体与 DTO 转换器。 */
    private final FormSchemaAssembler formSchemaAssembler;

    /** 表单 Schema 结构校验器。 */
    private final SchemaJsonValidator schemaJsonValidator;

    /** 租户可用性守卫。 */
    private final TenantGuard tenantGuard;

    /** 发布快照服务。 */
    private final LowCodeReleaseService lowCodeReleaseService;

    /** 物料注册服务。 */
    private final LowCodeMaterialService lowCodeMaterialService;

    /** 低代码运行指标。 */
    private final LowCodeMetrics lowCodeMetrics;

    /**
     * 创建低代码表单草稿。
     *
     * @param request 表单创建请求
     * @return 创建后的表单 DTO
     */
    public Mono<FormSchemaDTO> create(FormSchemaRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> validateSchema(request.getSchemaJson())
                                .then(ensureCodeAvailable(request.getCode(), null))
                                .then(Mono.defer(() -> {
                                    FormSchemaEntity entity = formSchemaAssembler.toEntity(request);
                                    entity.setTenantId(tenant);
                                    entity.setStatus(SchemaStatus.DRAFT.getCode());
                                    entity.setVersion(0);
                                    return formSchemaRepository
                                            .insert(entity)
                                            .then(Mono.fromSupplier(() -> formSchemaAssembler.toDTO(entity)));
                                })))));
    }

    /**
     * 更新低代码表单工作副本。
     *
     * <p>已发布表单仍允许编辑工作副本，线上运行期继续读取上一 ACTIVE 快照；
     * 请求必须携带与当前记录一致的乐观锁版本号。</p>
     *
     * @param id 表单主键
     * @param request 表单更新请求
     * @return 更新后的表单 DTO
     */
    public Mono<FormSchemaDTO> update(Long id, FormSchemaRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> validateSchema(request.getSchemaJson())
                                .then(Mono.defer(() -> formSchemaRepository.findById(id)))
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> requireVersion(entity, request.getVersion())
                                        .thenReturn(entity))
                                .flatMap(entity -> ensureCodeAvailable(request.getCode(), id)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    formSchemaAssembler.updateEntity(request, entity);
                                    return formSchemaRepository
                                            .updateById(entity)
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(formSchemaAssembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                })
                                .flatMap(dto -> enrichReleaseVersion(tenant, dto)))));
    }

    /**
     * 删除低代码表单。
     *
     * <p>已发布的表单不允许删除，需先下线；校验租户归属后执行逻辑删除（{@code deleted = id}）。</p>
     *
     * @param id 表单主键
     * @return 是否删除成功
     */
    public Mono<Boolean> delete(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> formSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    if (entity.isPublished()) {
                                        return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "表单已发布，请先下线"));
                                    }
                                    return Mono.just(entity);
                                })
                                .flatMap(entity -> formSchemaRepository.deleteById(id))
                                .map(rows -> rows > 0))));
    }

    /**
     * 按主键查询低代码表单（工作副本）。
     *
     * @param id 表单主键
     * @return 表单 DTO
     */
    public Mono<FormSchemaDTO> findById(Long id) {
        return tenantId()
                .flatMap(tenant -> formSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .map(formSchemaAssembler::toDTO)
                        .flatMap(dto -> enrichReleaseVersion(tenant, dto)));
    }

    /**
     * 按编码查询已发布的低代码表单（运行期只读端点，读取 ACTIVE 快照）。
     *
     * @param code 表单编码
     * @return 已发布表单 DTO
     */
    public Mono<FormSchemaDTO> getByCode(String code) {
        return tenantId()
                .flatMap(tenant -> requireCode(code)
                        .then(Mono.defer(() -> lowCodeReleaseService.findActive(tenant, SchemaType.FORM, code)))
                        .flatMap(optional -> optional.map(release -> Mono.just(fromSnapshot(release)))
                                .orElseGet(() -> Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))));
    }

    /**
     * 分页查询当前租户的低代码表单工作副本。
     *
     * @param keyword 关键字（匹配编码或名称），可为空
     * @param status 发布状态：0 草稿 / 1 已发布，为空时查询全部
     * @param pageNum 页码（从 1 开始）
     * @param pageSize 每页大小
     * @return 表单分页结果
     */
    public Mono<PageResponse<FormSchemaDTO>> list(String keyword, Integer status, int pageNum, int pageSize) {
        validatePage(pageNum, pageSize);
        return tenantId()
                .flatMap(tenant -> lowCodeReleaseService
                        .listActive(tenant, SchemaType.FORM)
                        .map(list -> {
                            Map<String, Integer> versions = new HashMap<>(16);
                            for (SchemaReleaseEntity release : list) {
                                versions.put(release.getSchemaCode(), release.getReleaseVersion());
                            }
                            return versions;
                        })
                        .flatMap(versions -> formSchemaRepository
                                .search(tenant, keyword, status, pageNum, pageSize)
                                .map(page -> {
                                    List<FormSchemaDTO> records = page.getRecords().stream()
                                            .map(entity -> {
                                                FormSchemaDTO dto = formSchemaAssembler.toDTO(entity);
                                                dto.setReleaseVersion(versions.get(entity.getCode()));
                                                return dto;
                                            })
                                            .toList();
                                    return PageResponse.of(records, page.getTotal(), pageNum, pageSize);
                                })));
    }

    /**
     * 发布低代码表单：校验工作副本并写入新的 ACTIVE 快照。
     *
     * @param id 表单主键
     * @return 发布后的表单 DTO（含 releaseVersion）
     */
    public Mono<FormSchemaDTO> publish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> currentUsername()
                                .flatMap(username -> formSchemaRepository
                                        .findById(id)
                                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                                        .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                                .thenReturn(entity))
                                        .flatMap(entity -> validateSchema(entity.getSchemaJson())
                                                .then(validateMaterials(tenant, entity.getSchemaJson()))
                                                .thenReturn(entity))
                                        .flatMap(entity -> lowCodeReleaseService
                                                .publishSnapshot(
                                                        tenant,
                                                        SchemaType.FORM,
                                                        entity.getCode(),
                                                        entity.getSchemaJson(),
                                                        formMeta(entity),
                                                        username)
                                                .flatMap(release -> {
                                                    entity.setStatus(SchemaStatus.PUBLISHED.getCode());
                                                    entity.setVersion(release.getReleaseVersion());
                                                    entity.setUpdateTime(java.time.LocalDateTime.now());
                                                    return formSchemaRepository
                                                            .updateById(entity)
                                                            .flatMap(rows -> rows > 0
                                                                    ? Mono.just(withRelease(
                                                                            formSchemaAssembler.toDTO(entity),
                                                                            release.getReleaseVersion()))
                                                                    : Mono.error(new BusinessException(
                                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")))
                                                            .doOnSuccess(dto -> lowCodeMetrics.recordPublish("form"));
                                                }))))));
    }

    /**
     * 下线低代码表单：ACTIVE 快照置为 INACTIVE，工作副本回退草稿。
     *
     * @param id 表单主键
     * @return 下线后的表单 DTO
     */
    public Mono<FormSchemaDTO> unpublish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> formSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> lowCodeReleaseService
                                        .deactivate(tenant, SchemaType.FORM, entity.getCode())
                                        .then(Mono.defer(() -> {
                                            entity.unpublish();
                                            return formSchemaRepository
                                                    .updateById(entity)
                                                    .flatMap(rows -> rows > 0
                                                            ? Mono.just(formSchemaAssembler.toDTO(entity))
                                                            : Mono.error(new BusinessException(
                                                                    ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                        }))))));
    }

    /**
     * 查询当前租户全部已发布表单（读取 ACTIVE 快照）。
     *
     * @return 已发布表单 DTO 列表
     */
    public Mono<List<FormSchemaDTO>> publishedForms() {
        return tenantId()
                .flatMap(tenant -> lowCodeReleaseService
                        .listActive(tenant, SchemaType.FORM)
                        .map(list -> list.stream().map(this::fromSnapshot).toList()));
    }

    /**
     * 查询当前租户已发布表单摘要（供设计器与工作流选择）。
     *
     * @return 已发布表单摘要列表
     */
    public Mono<List<PublishedFormDTO>> publishedSummaries() {
        return tenantId()
                .flatMap(tenant -> lowCodeReleaseService
                        .listActive(tenant, SchemaType.FORM)
                        .map(list -> list.stream()
                                .map(release -> {
                                    SchemaReleaseMeta meta = lowCodeReleaseService.parseMeta(release.getMetaJson());
                                    return PublishedFormDTO.builder()
                                            .code(release.getSchemaCode())
                                            .name(meta.getName() == null ? release.getSchemaCode() : meta.getName())
                                            .version(release.getReleaseVersion())
                                            .releaseVersion(release.getReleaseVersion())
                                            .build();
                                })
                                .toList()));
    }

    /**
     * 校验表单工作副本是否可发布。
     *
     * @param id 表单主键
     * @return 校验结果（含错误路径与信息）
     */
    public Mono<ValidationResultDTO> validate(Long id) {
        return tenantId()
                .flatMap(tenant -> formSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity -> collectValidationErrors(entity, tenant)));
    }

    /**
     * 查询表单发布版本历史。
     *
     * @param id 表单主键
     * @return 版本历史摘要列表
     */
    public Mono<List<SchemaReleaseSummaryDTO>> releases(Long id) {
        return tenantId()
                .flatMap(tenant -> formSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity ->
                                lowCodeReleaseService.listReleases(tenant, SchemaType.FORM, entity.getCode())));
    }

    /**
     * 查询表单指定发布版本快照。
     *
     * @param id 表单主键
     * @param version 发布版本号
     * @return 快照详情
     */
    public Mono<SchemaReleaseDTO> release(Long id, Integer version) {
        return tenantId()
                .flatMap(tenant -> formSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity ->
                                lowCodeReleaseService.getRelease(tenant, SchemaType.FORM, entity.getCode(), version)));
    }

    /**
     * 对比表单两个发布版本的结构差异。
     *
     * @param id 表单主键
     * @param from 起始版本号
     * @param to 目标版本号
     * @return 差异结果
     */
    public Mono<SchemaDiffDTO> diff(Long id, Integer from, Integer to) {
        return tenantId()
                .flatMap(tenant -> formSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity ->
                                lowCodeReleaseService.diff(tenant, SchemaType.FORM, entity.getCode(), from, to)));
    }

    /**
     * 回滚表单到指定历史版本：以历史快照生成新的发布版本，不覆盖历史。
     *
     * @param id 表单主键
     * @param version 历史版本号
     * @return 回滚后的表单 DTO
     */
    public Mono<FormSchemaDTO> rollback(Long id, Integer version) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> currentUsername()
                                .flatMap(username -> formSchemaRepository
                                        .findById(id)
                                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                                        .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                                .thenReturn(entity))
                                        .flatMap(entity -> lowCodeReleaseService
                                                .getRelease(tenant, SchemaType.FORM, entity.getCode(), version)
                                                .flatMap(release -> validateSchema(release.getSchemaJson())
                                                        .thenReturn(release))
                                                .flatMap(release -> {
                                                    SchemaReleaseMeta meta =
                                                            lowCodeReleaseService.parseMeta(release.getMetaJson());
                                                    return lowCodeReleaseService
                                                            .publishSnapshot(
                                                                    tenant,
                                                                    SchemaType.FORM,
                                                                    entity.getCode(),
                                                                    release.getSchemaJson(),
                                                                    meta,
                                                                    username)
                                                            .flatMap(newRelease -> {
                                                                entity.setName(
                                                                        meta.getName() == null
                                                                                ? entity.getName()
                                                                                : meta.getName());
                                                                entity.setDescription(meta.getDescription());
                                                                entity.setSchemaJson(release.getSchemaJson());
                                                                entity.setStatus(SchemaStatus.PUBLISHED.getCode());
                                                                entity.setVersion(newRelease.getReleaseVersion());
                                                                entity.setUpdateTime(java.time.LocalDateTime.now());
                                                                return formSchemaRepository
                                                                        .updateById(entity)
                                                                        .flatMap(rows -> rows > 0
                                                                                ? Mono.just(withRelease(
                                                                                        formSchemaAssembler.toDTO(
                                                                                                entity),
                                                                                        newRelease.getReleaseVersion()))
                                                                                : Mono.error(new BusinessException(
                                                                                        ResultCode.PARAM_ERROR,
                                                                                        "数据已被更新，请刷新后重试")))
                                                                        .doOnSuccess(dto ->
                                                                                lowCodeMetrics.recordRollback("form"));
                                                            });
                                                }))))));
    }

    /**
     * 克隆表单为新的草稿。
     *
     * @param id 源表单主键
     * @return 新表单 DTO
     */
    public Mono<FormSchemaDTO> cloneSchema(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> formSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "表单不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(source -> {
                                    String newCode = generateCopyCode(source.getCode());
                                    FormSchemaEntity copy = new FormSchemaEntity();
                                    copy.setTenantId(tenant);
                                    copy.setCode(newCode);
                                    copy.setName(source.getName() + " 副本");
                                    copy.setSchemaJson(source.getSchemaJson());
                                    copy.setDescription(source.getDescription());
                                    copy.setStatus(SchemaStatus.DRAFT.getCode());
                                    copy.setVersion(0);
                                    return formSchemaRepository
                                            .insert(copy)
                                            .thenReturn(formSchemaAssembler.toDTO(copy));
                                }))));
    }

    /**
     * 校验 schema 合法性并映射领域异常为业务参数错误。
     *
     * @param schemaJson 表单 Schema JSON
     * @return 校验通过时返回空 Mono，否则返回参数错误异常
     */
    private Mono<Void> validateSchema(String schemaJson) {
        return Mono.defer(() -> {
            try {
                schemaJsonValidator.validateFormSchema(schemaJson);
                return Mono.empty();
            } catch (SchemaValidationException e) {
                return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, e.getMessage()));
            }
        });
    }

    /**
     * 收集表单发布前校验错误。
     *
     * @param entity 表单实体
     * @return 校验结果
     */
    private Mono<ValidationResultDTO> collectValidationErrors(FormSchemaEntity entity, String tenant) {
        List<ValidationErrorDTO> errors = new java.util.ArrayList<>();
        Set<String> customRenderKeys = Set.of();
        try {
            schemaJsonValidator.validateFormSchema(entity.getSchemaJson());
            customRenderKeys = schemaJsonValidator.extractCustomRenderKeys(entity.getSchemaJson());
        } catch (SchemaValidationException e) {
            errors.add(ValidationErrorDTO.builder()
                    .path(e.getPath())
                    .message(e.getMessage())
                    .build());
        }
        return lowCodeMaterialService
                .findMissingPublishedKeys(tenant, customRenderKeys)
                .map(missing -> {
                    for (String key : missing) {
                        errors.add(ValidationErrorDTO.builder()
                                .path("form.customRender")
                                .message("未注册物料: " + key)
                                .build());
                    }
                    return ValidationResultDTO.builder()
                            .valid(errors.isEmpty())
                            .errors(errors)
                            .build();
                });
    }

    /**
     * 发布前校验 Schema 引用的 customRender 物料均已注册并发布。
     *
     * @param tenant 当前租户
     * @param schemaJson 表单 Schema JSON
     * @return 校验通过返回空 Mono，否则返回参数错误异常
     */
    private Mono<Void> validateMaterials(String tenant, String schemaJson) {
        return Mono.defer(() -> {
            Set<String> keys;
            try {
                keys = schemaJsonValidator.extractCustomRenderKeys(schemaJson);
            } catch (SchemaValidationException e) {
                return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, e.getMessage()));
            }
            return lowCodeMaterialService.findMissingPublishedKeys(tenant, keys).flatMap(missing -> {
                if (!missing.isEmpty()) {
                    return Mono.error(
                            new BusinessException(ResultCode.PARAM_ERROR, "存在未注册物料: " + String.join(", ", missing)));
                }
                return Mono.empty();
            });
        });
    }

    /**
     * 校验编码在当前租户内未被其他记录占用。
     *
     * @param code 表单编码
     * @param currentId 当前记录主键（创建时为 {@code null}）
     * @return 可用时返回空 Mono，已占用时返回参数错误异常
     */
    private Mono<Void> ensureCodeAvailable(String code, Long currentId) {
        return formSchemaRepository
                .findByCode(code)
                .flatMap(existing -> {
                    if (currentId == null || !currentId.equals(existing.getId())) {
                        return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "表单编码已存在"));
                    }
                    return Mono.empty();
                })
                .then();
    }

    /**
     * 校验请求携带的乐观锁版本与当前记录一致。
     *
     * @param entity 当前表单实体
     * @param version 请求携带的乐观锁版本号
     * @return 校验通过时返回空 Mono，否则返回参数错误异常
     */
    private Mono<Void> requireVersion(FormSchemaEntity entity, Integer version) {
        if (version == null) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "乐观锁版本号不能为空"));
        }
        if (!version.equals(entity.getLockVersion())) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试"));
        }
        return Mono.empty();
    }

    /**
     * 为 DTO 补充当前线上发布版本号。
     *
     * @param tenant 租户 ID
     * @param dto 表单 DTO
     * @return 补充后的 DTO
     */
    private Mono<FormSchemaDTO> enrichReleaseVersion(String tenant, FormSchemaDTO dto) {
        return lowCodeReleaseService
                .findActive(tenant, SchemaType.FORM, dto.getCode())
                .map(optional -> {
                    optional.ifPresent(release -> dto.setReleaseVersion(release.getReleaseVersion()));
                    return dto;
                })
                .defaultIfEmpty(dto);
    }

    /**
     * 将 ACTIVE 快照还原为运行期 DTO。
     *
     * @param release 快照实体
     * @return 表单 DTO
     */
    private FormSchemaDTO fromSnapshot(SchemaReleaseEntity release) {
        SchemaReleaseMeta meta = lowCodeReleaseService.parseMeta(release.getMetaJson());
        FormSchemaEntity entity = new FormSchemaEntity();
        entity.setTenantId(release.getTenantId());
        entity.setCode(release.getSchemaCode());
        entity.setName(meta.getName() == null ? release.getSchemaCode() : meta.getName());
        entity.setSchemaJson(release.getSchemaJson());
        entity.setDescription(meta.getDescription());
        entity.setStatus(SchemaStatus.PUBLISHED.getCode());
        entity.setVersion(release.getReleaseVersion());
        entity.setLockVersion(0);
        return withRelease(formSchemaAssembler.toDTO(entity), release.getReleaseVersion());
    }

    /**
     * 构造表单快照元数据。
     *
     * @param entity 表单实体
     * @return 元数据快照
     */
    private SchemaReleaseMeta formMeta(FormSchemaEntity entity) {
        return SchemaReleaseMeta.builder()
                .name(entity.getName())
                .description(entity.getDescription())
                .build();
    }

    /**
     * 为 DTO 设置发布版本号。
     *
     * @param dto 表单 DTO
     * @param releaseVersion 发布版本号
     * @return DTO
     */
    private FormSchemaDTO withRelease(FormSchemaDTO dto, Integer releaseVersion) {
        dto.setReleaseVersion(releaseVersion);
        return dto;
    }

    /**
     * 生成克隆编码。
     *
     * @param sourceCode 源编码
     * @return 新编码（不超过 100 字符）
     */
    private String generateCopyCode(String sourceCode) {
        String suffix = "_copy_" + System.currentTimeMillis();
        String base = sourceCode;
        int maxBase = 100 - suffix.length();
        if (base.length() > maxBase) {
            base = base.substring(0, maxBase);
        }
        return base + suffix;
    }

    /**
     * 解析当前登录用户名，缺失时回退为 system。
     *
     * @return 用户名
     */
    private Mono<String> currentUsername() {
        return ReactiveSecurityContextHolder.getContext()
                .map(context -> context.getAuthentication())
                .filter(auth -> auth != null && auth.isAuthenticated())
                .map(auth -> auth.getName())
                .defaultIfEmpty("system");
    }

    /**
     * 校验表单编码参数非空白。
     *
     * @param code 表单编码
     * @return 编码合法时返回空 Mono
     */
    private Mono<Void> requireCode(String code) {
        if (code == null || code.isBlank()) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "表单编码不能为空"));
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
