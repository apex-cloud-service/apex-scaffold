package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.assembler.lowcode.PageSchemaAssembler;
import com.apex.scaffold.application.dto.lowcode.PageSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.PublishedPageDTO;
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
import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseMeta;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.model.lowcode.SchemaType;
import com.apex.scaffold.domain.repository.LowCodeGovernanceRepository;
import com.apex.scaffold.domain.repository.PageSchemaRepository;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 低代码页面 Schema 应用服务。
 *
 * <p>负责页面元数据的创建、更新、删除、分页查询、按编码查询、发布/下线与已发布清单，
 * 编排租户隔离校验、schema 白名单结构校验、路由唯一性、表单引用、权限码存在性与
 * 发布快照/历史/回滚。</p>
 *
 * @author Apex Team
 * @version 1.1.0
 * @since 1.0.0
 * @see PageSchemaRepository
 * @see SchemaJsonValidator
 * @see PageSchemaAssembler
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PageSchemaService {

    /** 路由路径格式：以 / 开头，仅允许字母、数字、下划线、连字符与 /。 */
    private static final Pattern ROUTE_PATTERN = Pattern.compile("^/[A-Za-z0-9_\\-/]*$");

    /** 页面专属占位权限码模板。 */
    private static final String PLACEHOLDER_PERMISSION_PREFIX = "lowcode:page:";

    /** Schema JSON 最大字节数。 */
    private static final int MAX_SCHEMA_BYTES = 262144;

    /** 路由路径最大长度。 */
    private static final int MAX_ROUTE_PATH_LENGTH = 200;

    /** 路由路径禁止的双斜杠片段。 */
    private static final String ROUTE_DOUBLE_SLASH = "//";

    /** 路由路径禁止的父目录片段。 */
    private static final String ROUTE_DOT_DOT = "..";

    /** 权限码分隔符。 */
    private static final String PERM_SEPARATOR = ",";

    /** sys_menu 菜单名称最大长度。 */
    private static final int MAX_MENU_NAME_LENGTH = 50;

    /** 菜单登记开关：启用。 */
    private static final int MENU_ENABLED = 1;

    /** 菜单可见性：隐藏。 */
    private static final int MENU_VISIBLE_HIDDEN = 0;

    /** 菜单可见性：显示。 */
    private static final int MENU_VISIBLE_SHOWN = 1;

    /** 页面 Schema 领域仓储。 */
    private final PageSchemaRepository pageSchemaRepository;

    /** 页面实体与 DTO 转换器。 */
    private final PageSchemaAssembler pageSchemaAssembler;

    /** 页面 Schema 结构校验器。 */
    private final SchemaJsonValidator schemaJsonValidator;

    /** 租户可用性守卫。 */
    private final TenantGuard tenantGuard;

    /** 发布快照服务。 */
    private final LowCodeReleaseService lowCodeReleaseService;

    /** 数据源注册仓储。 */
    private final com.apex.scaffold.domain.repository.LowCodeDataSourceRepository lowCodeDataSourceRepository;

    /** 物料注册服务。 */
    private final LowCodeMaterialService lowCodeMaterialService;

    /** 低代码运行指标。 */
    private final LowCodeMetrics lowCodeMetrics;

    /** 权限治理仓储。 */
    private final LowCodeGovernanceRepository governanceRepository;

    /**
     * 创建低代码页面草稿。
     *
     * @param request 页面创建请求
     * @return 创建后的页面 DTO
     */
    public Mono<PageSchemaDTO> create(PageSchemaRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId().flatMap(tenant -> {
                    PageSchemaEntity entity = pageSchemaAssembler.toEntity(request);
                    entity.setTenantId(tenant);
                    entity.setStatus(SchemaStatus.DRAFT.getCode());
                    entity.setVersion(0);
                    applyMenuConfig(entity, request);
                    return collectValidationErrors(entity, tenant).flatMap(errors -> {
                        if (!errors.isEmpty()) {
                            return Mono.error(new BusinessException(
                                    ResultCode.PARAM_ERROR, errors.get(0).getMessage()));
                        }
                        return ensureCodeAvailable(request.getCode(), null)
                                .then(Mono.defer(() -> pageSchemaRepository
                                        .insert(entity)
                                        .then(Mono.fromSupplier(() -> pageSchemaAssembler.toDTO(entity)))));
                    });
                })));
    }

    /**
     * 更新低代码页面工作副本。
     *
     * <p>已发布页面仍允许编辑工作副本，线上运行期继续读取上一 ACTIVE 快照；
     * 请求必须携带与当前记录一致的乐观锁版本号。</p>
     *
     * @param id 页面主键
     * @param request 页面更新请求
     * @return 更新后的页面 DTO
     */
    public Mono<PageSchemaDTO> update(Long id, PageSchemaRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> pageSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> requireVersion(entity, request.getVersion())
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    PageSchemaEntity candidate = new PageSchemaEntity();
                                    candidate.setId(entity.getId());
                                    candidate.setTenantId(entity.getTenantId());
                                    candidate.setCode(request.getCode());
                                    candidate.setName(request.getName());
                                    candidate.setRoutePath(request.getRoutePath());
                                    candidate.setIcon(request.getIcon());
                                    candidate.setPerms(request.getPerms());
                                    candidate.setSchemaJson(request.getSchemaJson());
                                    candidate.setDescription(request.getDescription());
                                    candidate.setMenuId(entity.getMenuId());
                                    candidate.setMenuEnabled(entity.getMenuEnabled());
                                    candidate.setMenuParentId(entity.getMenuParentId());
                                    candidate.setMenuSort(entity.getMenuSort());
                                    candidate.setMenuVisible(entity.getMenuVisible());
                                    applyMenuConfig(candidate, request);
                                    return collectValidationErrors(candidate, tenant)
                                            .flatMap(errors -> {
                                                if (!errors.isEmpty()) {
                                                    return Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR,
                                                            errors.get(0).getMessage()));
                                                }
                                                return ensureCodeAvailable(request.getCode(), id)
                                                        .then(Mono.defer(() -> {
                                                            pageSchemaAssembler.updateEntity(request, entity);
                                                            applyMenuConfig(entity, request);
                                                            return pageSchemaRepository
                                                                    .updateById(entity)
                                                                    .flatMap(rows -> rows > 0
                                                                            ? Mono.just(
                                                                                    pageSchemaAssembler.toDTO(entity))
                                                                            : Mono.error(new BusinessException(
                                                                                    ResultCode.PARAM_ERROR,
                                                                                    "数据已被更新，请刷新后重试")));
                                                        }));
                                            });
                                })
                                .flatMap(dto -> enrichReleaseVersion(tenant, dto)))));
    }

    /**
     * 删除低代码页面。
     *
     * <p>已发布的页面不允许删除，需先下线；校验租户归属后执行逻辑删除（{@code deleted = id}）。</p>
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
                                .flatMap(entity -> entity.getMenuId() == null
                                        ? pageSchemaRepository.deleteById(id)
                                        : governanceRepository
                                                .deleteMenu(entity.getMenuId())
                                                .then(pageSchemaRepository.deleteById(id)))
                                .map(rows -> rows > 0))));
    }

    /**
     * 按主键查询低代码页面（工作副本）。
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
                        .map(pageSchemaAssembler::toDTO)
                        .flatMap(dto -> enrichReleaseVersion(tenant, dto)));
    }

    /**
     * 按编码查询已发布的低代码页面（运行期只读端点，读取 ACTIVE 快照）。
     *
     * @param code 页面编码
     * @return 已发布页面 DTO
     */
    public Mono<PageSchemaDTO> getByCode(String code) {
        return tenantId()
                .flatMap(tenant -> requireCode(code)
                        .then(Mono.defer(() -> lowCodeReleaseService.findActive(tenant, SchemaType.PAGE, code)))
                        .flatMap(optional -> optional.map(release -> Mono.just(fromSnapshot(release)))
                                .orElseGet(() -> Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))));
    }

    /**
     * 分页查询当前租户的低代码页面工作副本。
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
                .flatMap(tenant -> lowCodeReleaseService
                        .listActive(tenant, SchemaType.PAGE)
                        .map(list -> {
                            Map<String, Integer> versions = new HashMap<>(16);
                            for (SchemaReleaseEntity release : list) {
                                versions.put(release.getSchemaCode(), release.getReleaseVersion());
                            }
                            return versions;
                        })
                        .flatMap(versions -> pageSchemaRepository
                                .search(tenant, keyword, status, pageNum, pageSize)
                                .map(page -> {
                                    List<PageSchemaDTO> records = page.getRecords().stream()
                                            .map(entity -> {
                                                PageSchemaDTO dto = pageSchemaAssembler.toDTO(entity);
                                                dto.setReleaseVersion(versions.get(entity.getCode()));
                                                return dto;
                                            })
                                            .toList();
                                    return PageResponse.of(records, page.getTotal(), pageNum, pageSize);
                                })));
    }

    /**
     * 发布低代码页面：校验工作副本、自动登记页面专属权限并写入新的 ACTIVE 快照。
     *
     * @param id 页面主键
     * @return 发布后的页面 DTO（含 releaseVersion）
     */
    public Mono<PageSchemaDTO> publish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> currentUsername()
                                .flatMap(username -> pageSchemaRepository
                                        .findById(id)
                                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                        .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                                .thenReturn(entity))
                                        .flatMap(entity -> collectValidationErrors(entity, tenant)
                                                .flatMap(errors -> {
                                                    if (!errors.isEmpty()) {
                                                        return Mono.error(new BusinessException(
                                                                ResultCode.PARAM_ERROR,
                                                                errors.get(0).getMessage()));
                                                    }
                                                    return provisionPermissions(entity, tenant);
                                                })
                                                .thenReturn(entity))
                                        .flatMap(entity -> lowCodeReleaseService
                                                .publishSnapshot(
                                                        tenant,
                                                        SchemaType.PAGE,
                                                        entity.getCode(),
                                                        entity.getSchemaJson(),
                                                        pageMeta(entity),
                                                        username)
                                                .flatMap(release -> syncMenuOnPublish(entity)
                                                        .flatMap(synced -> {
                                                            synced.setStatus(SchemaStatus.PUBLISHED.getCode());
                                                            synced.setVersion(release.getReleaseVersion());
                                                            synced.setUpdateTime(java.time.LocalDateTime.now());
                                                            return pageSchemaRepository
                                                                    .updateById(synced)
                                                                    .flatMap(rows -> rows > 0
                                                                            ? Mono.just(withRelease(
                                                                                    pageSchemaAssembler.toDTO(synced),
                                                                                    release.getReleaseVersion()))
                                                                            : Mono.error(new BusinessException(
                                                                                    ResultCode.PARAM_ERROR,
                                                                                    "数据已被更新，请刷新后重试")))
                                                                    .doOnSuccess(dto ->
                                                                            lowCodeMetrics.recordPublish("page"));
                                                        })))))));
    }

    /**
     * 下线低代码页面：ACTIVE 快照置为 INACTIVE，工作副本回退草稿。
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
                                .flatMap(entity -> lowCodeReleaseService
                                        .deactivate(tenant, SchemaType.PAGE, entity.getCode())
                                        .then(Mono.defer(() -> {
                                            entity.unpublish();
                                            Mono<Void> disableMenu = entity.getMenuId() == null
                                                    ? Mono.empty()
                                                    : governanceRepository.disableMenu(entity.getMenuId());
                                            return disableMenu.then(pageSchemaRepository
                                                    .updateById(entity)
                                                    .flatMap(rows -> rows > 0
                                                            ? Mono.just(pageSchemaAssembler.toDTO(entity))
                                                            : Mono.error(new BusinessException(
                                                                    ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试"))));
                                        }))))));
    }

    /**
     * 查询当前租户已发布页面清单（读取 ACTIVE 快照，供动态路由注册）。
     *
     * @return 已发布页面摘要列表
     */
    public Mono<List<PublishedPageDTO>> publishedList() {
        return tenantId()
                .flatMap(tenant -> lowCodeReleaseService
                        .listActive(tenant, SchemaType.PAGE)
                        .map(list -> list.stream()
                                .map(release -> {
                                    SchemaReleaseMeta meta = lowCodeReleaseService.parseMeta(release.getMetaJson());
                                    return PublishedPageDTO.builder()
                                            .code(release.getSchemaCode())
                                            .name(meta.getName() == null ? release.getSchemaCode() : meta.getName())
                                            .routePath(meta.getRoutePath())
                                            .icon(meta.getIcon())
                                            .perms(meta.getPerms())
                                            .releaseVersion(release.getReleaseVersion())
                                            .formCode(meta.getFormCode())
                                            .build();
                                })
                                .toList()));
    }

    /**
     * 校验页面工作副本是否可发布。
     *
     * @param id 页面主键
     * @return 校验结果（含错误路径与信息）
     */
    public Mono<ValidationResultDTO> validate(Long id) {
        return tenantId()
                .flatMap(tenant -> pageSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity -> collectValidationErrors(entity, tenant)
                                .map(errors -> ValidationResultDTO.builder()
                                        .valid(errors.isEmpty())
                                        .errors(errors)
                                        .build())));
    }

    /**
     * 查询页面发布版本历史。
     *
     * @param id 页面主键
     * @return 版本历史摘要列表
     */
    public Mono<List<SchemaReleaseSummaryDTO>> releases(Long id) {
        return tenantId()
                .flatMap(tenant -> pageSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity ->
                                lowCodeReleaseService.listReleases(tenant, SchemaType.PAGE, entity.getCode())));
    }

    /**
     * 查询页面指定发布版本快照。
     *
     * @param id 页面主键
     * @param version 发布版本号
     * @return 快照详情
     */
    public Mono<SchemaReleaseDTO> release(Long id, Integer version) {
        return tenantId()
                .flatMap(tenant -> pageSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity ->
                                lowCodeReleaseService.getRelease(tenant, SchemaType.PAGE, entity.getCode(), version)));
    }

    /**
     * 对比页面两个发布版本的结构差异。
     *
     * @param id 页面主键
     * @param from 起始版本号
     * @param to 目标版本号
     * @return 差异结果
     */
    public Mono<SchemaDiffDTO> diff(Long id, Integer from, Integer to) {
        return tenantId()
                .flatMap(tenant -> pageSchemaRepository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .flatMap(entity ->
                                lowCodeReleaseService.diff(tenant, SchemaType.PAGE, entity.getCode(), from, to)));
    }

    /**
     * 回滚页面到指定历史版本：以历史快照生成新的发布版本，不覆盖历史。
     *
     * @param id 页面主键
     * @param version 历史版本号
     * @return 回滚后的页面 DTO
     */
    public Mono<PageSchemaDTO> rollback(Long id, Integer version) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> currentUsername()
                                .flatMap(username -> pageSchemaRepository
                                        .findById(id)
                                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                        .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                                .thenReturn(entity))
                                        .flatMap(entity -> lowCodeReleaseService
                                                .getRelease(tenant, SchemaType.PAGE, entity.getCode(), version)
                                                .flatMap(release -> validateSchema(release.getSchemaJson())
                                                        .thenReturn(release))
                                                .flatMap(release -> {
                                                    SchemaReleaseMeta meta =
                                                            lowCodeReleaseService.parseMeta(release.getMetaJson());
                                                    return lowCodeReleaseService
                                                            .publishSnapshot(
                                                                    tenant,
                                                                    SchemaType.PAGE,
                                                                    entity.getCode(),
                                                                    release.getSchemaJson(),
                                                                    meta,
                                                                    username)
                                                            .flatMap(newRelease -> {
                                                                entity.setName(
                                                                        meta.getName() == null
                                                                                ? entity.getName()
                                                                                : meta.getName());
                                                                if (meta.getRoutePath() != null) {
                                                                    entity.setRoutePath(meta.getRoutePath());
                                                                }
                                                                entity.setIcon(meta.getIcon());
                                                                entity.setPerms(meta.getPerms());
                                                                entity.setDescription(meta.getDescription());
                                                                entity.setSchemaJson(release.getSchemaJson());
                                                                entity.setStatus(SchemaStatus.PUBLISHED.getCode());
                                                                entity.setVersion(newRelease.getReleaseVersion());
                                                                entity.setUpdateTime(java.time.LocalDateTime.now());
                                                                return syncMenuOnPublish(entity)
                                                                        .flatMap(
                                                                                synced -> pageSchemaRepository
                                                                                        .updateById(synced)
                                                                                        .flatMap(
                                                                                                rows -> rows > 0
                                                                                                        ? Mono.just(
                                                                                                                withRelease(
                                                                                                                        pageSchemaAssembler
                                                                                                                                .toDTO(
                                                                                                                                        synced),
                                                                                                                        newRelease
                                                                                                                                .getReleaseVersion()))
                                                                                                        : Mono.error(
                                                                                                                new BusinessException(
                                                                                                                        ResultCode
                                                                                                                                .PARAM_ERROR,
                                                                                                                        "数据已被更新，请刷新后重试"))));
                                                            });
                                                }))))));
    }

    /**
     * 克隆页面为新的草稿。
     *
     * @param id 源页面主键
     * @return 新页面 DTO
     */
    public Mono<PageSchemaDTO> cloneSchema(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> pageSchemaRepository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "页面不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(source -> {
                                    String newCode = generateCopyCode(source.getCode());
                                    PageSchemaEntity copy = new PageSchemaEntity();
                                    copy.setTenantId(tenant);
                                    copy.setCode(newCode);
                                    copy.setName(source.getName() + " 副本");
                                    copy.setRoutePath(source.getRoutePath() + "_copy_" + System.currentTimeMillis());
                                    copy.setIcon(source.getIcon());
                                    copy.setPerms(source.getPerms());
                                    copy.setSchemaJson(source.getSchemaJson());
                                    copy.setDescription(source.getDescription());
                                    copy.setStatus(SchemaStatus.DRAFT.getCode());
                                    copy.setVersion(0);
                                    return pageSchemaRepository
                                            .insert(copy)
                                            .thenReturn(pageSchemaAssembler.toDTO(copy));
                                }))));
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
     * 收集页面发布前校验错误（schema、路由、引用、权限码与唯一性）。
     *
     * @param entity 页面实体
     * @param tenant 当前租户
     * @return 错误列表（可能为空）
     */
    @SuppressWarnings("PMD.MethodTooLongRule")
    private Mono<List<ValidationErrorDTO>> collectValidationErrors(PageSchemaEntity entity, String tenant) {
        List<ValidationErrorDTO> errors = new ArrayList<>();
        String schemaJson = entity.getSchemaJson();
        String formCode = null;
        String dataSourceCode = null;
        java.util.Set<String> customRenderKeys = java.util.Set.of();
        try {
            schemaJsonValidator.validatePageSchema(schemaJson);
            formCode = schemaJsonValidator.extractFormCode(schemaJson);
            dataSourceCode = schemaJsonValidator.extractDataSourceCode(schemaJson);
            customRenderKeys = schemaJsonValidator.extractCustomRenderKeys(schemaJson);
        } catch (SchemaValidationException e) {
            errors.add(ValidationErrorDTO.builder()
                    .path(e.getPath())
                    .message(e.getMessage())
                    .build());
        }
        if (schemaJson != null && schemaJson.getBytes(StandardCharsets.UTF_8).length > MAX_SCHEMA_BYTES) {
            errors.add(ValidationErrorDTO.builder()
                    .path("")
                    .message("schema JSON 超过大小上限(262144 字节)")
                    .build());
        }
        validateRoutePath(entity.getRoutePath(), errors);
        String finalFormCode = formCode;
        Mono<Void> formCheck = finalFormCode == null || finalFormCode.isBlank()
                ? Mono.empty()
                : lowCodeReleaseService
                        .findActive(tenant, SchemaType.FORM, finalFormCode)
                        .flatMap(optional -> {
                            if (optional.isEmpty()) {
                                errors.add(ValidationErrorDTO.builder()
                                        .path("formCode")
                                        .message("关联表单不存在或未发布: " + finalFormCode)
                                        .build());
                            }
                            return Mono.empty();
                        });
        String finalDataSourceCode = dataSourceCode;
        Mono<Void> dataSourceCheck = finalDataSourceCode == null || finalDataSourceCode.isBlank()
                ? Mono.empty()
                : lowCodeDataSourceRepository
                        .findPublishedByCode(tenant, finalDataSourceCode)
                        .switchIfEmpty(Mono.defer(() -> {
                            errors.add(ValidationErrorDTO.builder()
                                    .path("dataSource.code")
                                    .message("引用的数据源不存在或未发布: " + finalDataSourceCode)
                                    .build());
                            return Mono.empty();
                        }))
                        .then();
        Mono<Void> materialCheck = lowCodeMaterialService
                .findMissingPublishedKeys(tenant, customRenderKeys)
                .flatMap(missing -> {
                    for (String key : missing) {
                        errors.add(ValidationErrorDTO.builder()
                                .path("form.customRender")
                                .message("未注册物料: " + key)
                                .build());
                    }
                    return Mono.empty();
                });
        Mono<Void> permissionCheck = checkPermissions(entity.getCode(), entity.getPerms(), errors);
        Mono<Void> menuCheck = checkMenuConfig(entity, errors);
        Mono<Void> routeCheck = Mono.defer(() -> {
            if (entity.getRoutePath() == null
                    || entity.getRoutePath().isBlank()
                    || !ROUTE_PATTERN.matcher(entity.getRoutePath()).matches()
                    || entity.getRoutePath().contains(ROUTE_DOUBLE_SLASH)
                    || entity.getRoutePath().contains(ROUTE_DOT_DOT)) {
                return Mono.empty();
            }
            return pageSchemaRepository
                    .existsByRoutePath(tenant, entity.getRoutePath(), entity.getId())
                    .flatMap(exists -> {
                        if (Boolean.TRUE.equals(exists)) {
                            errors.add(ValidationErrorDTO.builder()
                                    .path("routePath")
                                    .message("路由路径已被其他页面占用: " + entity.getRoutePath())
                                    .build());
                        }
                        return Mono.empty();
                    });
        });
        return formCheck
                .then(dataSourceCheck)
                .then(materialCheck)
                .then(permissionCheck)
                .then(menuCheck)
                .then(routeCheck)
                .thenReturn(errors);
    }

    /**
     * 将请求中的菜单登记配置应用到页面实体；请求未携带时保留实体原值或默认值。
     *
     * @param entity 页面实体
     * @param request 页面请求
     */
    private void applyMenuConfig(PageSchemaEntity entity, PageSchemaRequest request) {
        if (request.getRegisterMenu() != null) {
            entity.setMenuEnabled(Boolean.TRUE.equals(request.getRegisterMenu()) ? MENU_ENABLED : 0);
        } else if (entity.getMenuEnabled() == null) {
            entity.setMenuEnabled(0);
        }
        if (request.getMenuParentId() != null) {
            entity.setMenuParentId(request.getMenuParentId());
        } else if (entity.getMenuParentId() == null) {
            entity.setMenuParentId(0L);
        }
        if (request.getMenuSort() != null) {
            entity.setMenuSort(request.getMenuSort());
        } else if (entity.getMenuSort() == null) {
            entity.setMenuSort(0);
        }
        if (request.getMenuVisible() != null) {
            entity.setMenuVisible(request.getMenuVisible());
        } else if (entity.getMenuVisible() == null) {
            entity.setMenuVisible(MENU_VISIBLE_SHOWN);
        }
    }

    /**
     * 校验菜单登记配置（名称长度、可见性取值与父菜单可用性）。
     *
     * @param entity 页面实体
     * @param errors 错误列表
     * @return 完成信号
     */
    private Mono<Void> checkMenuConfig(PageSchemaEntity entity, List<ValidationErrorDTO> errors) {
        if (!Integer.valueOf(MENU_ENABLED).equals(entity.getMenuEnabled())) {
            return Mono.empty();
        }
        if (entity.getName() != null && entity.getName().length() > MAX_MENU_NAME_LENGTH) {
            errors.add(ValidationErrorDTO.builder()
                    .path("name")
                    .message("登记菜单时页面名称长度不能超过50")
                    .build());
        }
        Integer visible = entity.getMenuVisible();
        if (visible != null && visible != MENU_VISIBLE_HIDDEN && visible != MENU_VISIBLE_SHOWN) {
            errors.add(ValidationErrorDTO.builder()
                    .path("menuVisible")
                    .message("菜单显示标记只能为 0（隐藏）或 1（显示）")
                    .build());
        }
        Long parentId = entity.getMenuParentId();
        if (parentId == null || parentId <= 0) {
            return Mono.empty();
        }
        return governanceRepository.menuParentValid(parentId).flatMap(valid -> {
            if (!Boolean.TRUE.equals(valid)) {
                errors.add(ValidationErrorDTO.builder()
                        .path("menuParentId")
                        .message("父菜单不存在或为按钮类型: " + parentId)
                        .build());
            }
            return Mono.empty();
        });
    }

    /**
     * 发布/回滚时按配置同步 sys_menu：启用登记则幂等新增或更新菜单，否则停用已关联菜单。
     *
     * @param entity 页面实体
     * @return 同步菜单后的页面实体
     */
    private Mono<PageSchemaEntity> syncMenuOnPublish(PageSchemaEntity entity) {
        if (!Integer.valueOf(MENU_ENABLED).equals(entity.getMenuEnabled())) {
            if (entity.getMenuId() == null) {
                return Mono.just(entity);
            }
            return governanceRepository.disableMenu(entity.getMenuId()).thenReturn(entity);
        }
        return governanceRepository
                .ensureMenu(
                        entity.getMenuId(),
                        entity.getMenuParentId(),
                        entity.getName(),
                        entity.getRoutePath(),
                        firstPermission(entity.getPerms()),
                        entity.getIcon(),
                        entity.getMenuSort(),
                        entity.getMenuVisible())
                .map(menuId -> {
                    entity.setMenuId(menuId);
                    return entity;
                });
    }

    /**
     * 取逗号分隔权限码串中的首个权限码，用于 sys_menu.perms 单权限列。
     *
     * @param perms 权限码串
     * @return 首个权限码，空时返回 {@code null}
     */
    private String firstPermission(String perms) {
        List<String> tokens = splitPerms(perms);
        return tokens.isEmpty() ? null : tokens.get(0);
    }

    /**
     * 校验路由路径格式。
     *
     * @param routePath 路由路径
     * @param errors 错误列表
     */
    private void validateRoutePath(String routePath, List<ValidationErrorDTO> errors) {
        if (routePath == null || routePath.isBlank()) {
            errors.add(ValidationErrorDTO.builder()
                    .path("routePath")
                    .message("路由路径不能为空")
                    .build());
            return;
        }
        if (routePath.length() > MAX_ROUTE_PATH_LENGTH) {
            errors.add(ValidationErrorDTO.builder()
                    .path("routePath")
                    .message("路由路径长度不能超过200")
                    .build());
            return;
        }
        if (!ROUTE_PATTERN.matcher(routePath).matches()
                || routePath.contains(ROUTE_DOUBLE_SLASH)
                || routePath.contains(ROUTE_DOT_DOT)) {
            errors.add(ValidationErrorDTO.builder()
                    .path("routePath")
                    .message("路由路径格式不合法：必须以 / 开头，仅允许字母、数字、下划线、连字符与 /，且禁止 // 与 ..")
                    .build());
        }
    }

    /**
     * 校验权限码存在性（占位页面专属权限码跳过，发布时自动登记）。
     *
     * @param pageCode 页面编码
     * @param perms 权限码串（逗号分隔）
     * @param errors 错误列表
     * @return 完成信号
     */
    private Mono<Void> checkPermissions(String pageCode, String perms, List<ValidationErrorDTO> errors) {
        List<String> tokens = splitPerms(perms);
        if (tokens.isEmpty()) {
            return Mono.empty();
        }
        return Flux.fromIterable(tokens)
                .concatMap(token -> {
                    if (isPlaceholderPermission(token, pageCode)) {
                        return Mono.empty();
                    }
                    return governanceRepository.permissionExists(token).flatMap(exists -> {
                        if (!Boolean.TRUE.equals(exists)) {
                            errors.add(ValidationErrorDTO.builder()
                                    .path("perms")
                                    .message("权限码不存在: " + token)
                                    .build());
                        }
                        return Mono.empty();
                    });
                })
                .then();
    }

    /**
     * 发布时自动登记页面专属权限码（占位符或空 perms）。
     *
     * @param entity 页面实体
     * @param tenant 租户 ID
     * @return 完成信号
     */
    private Mono<Void> provisionPermissions(PageSchemaEntity entity, String tenant) {
        List<String> tokens = splitPerms(entity.getPerms());
        if (tokens.isEmpty()) {
            String autoCode = PLACEHOLDER_PERMISSION_PREFIX + entity.getCode() + ":view";
            return governanceRepository
                    .ensurePermission(autoCode, "低代码页面访问-" + entity.getName(), "低代码页面访问权限")
                    .then(Mono.defer(() -> {
                        entity.setPerms(autoCode);
                        return Mono.empty();
                    }));
        }
        return Flux.fromIterable(tokens)
                .concatMap(token -> {
                    if (!isPlaceholderPermission(token, entity.getCode())) {
                        return Mono.empty();
                    }
                    String actual = resolvePlaceholderPermission(token, entity.getCode());
                    return governanceRepository
                            .ensurePermission(actual, "低代码页面访问-" + entity.getName(), "低代码页面访问权限")
                            .then(Mono.defer(() -> {
                                entity.setPerms(entity.getPerms().replace(token, actual));
                                return Mono.empty();
                            }));
                })
                .then();
    }

    /**
     * 拆分逗号分隔权限码并去重去空。
     *
     * @param perms 权限码串
     * @return 权限码列表
     */
    private List<String> splitPerms(String perms) {
        if (perms == null || perms.isBlank()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        for (String part : perms.split(PERM_SEPARATOR)) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty() && !tokens.contains(trimmed)) {
                tokens.add(trimmed);
            }
        }
        return tokens;
    }

    /**
     * 判断是否为页面专属权限占位符。
     *
     * @param token 权限码
     * @param pageCode 页面编码
     * @return true 表示占位符
     */
    private boolean isPlaceholderPermission(String token, String pageCode) {
        return token.contains("{code}") || token.contains("{pageCode}");
    }

    /**
     * 将占位符解析为实际页面专属权限码。
     *
     * @param token 占位符
     * @param pageCode 页面编码
     * @return 实际权限码
     */
    private String resolvePlaceholderPermission(String token, String pageCode) {
        return token.replace("{code}", pageCode).replace("{pageCode}", pageCode);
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
     * 校验请求携带的乐观锁版本与当前记录一致。
     *
     * @param entity 当前页面实体
     * @param version 请求携带的乐观锁版本号
     * @return 校验通过时返回空 Mono，否则返回参数错误异常
     */
    private Mono<Void> requireVersion(PageSchemaEntity entity, Integer version) {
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
     * @param dto 页面 DTO
     * @return 补充后的 DTO
     */
    private Mono<PageSchemaDTO> enrichReleaseVersion(String tenant, PageSchemaDTO dto) {
        return lowCodeReleaseService
                .findActive(tenant, SchemaType.PAGE, dto.getCode())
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
     * @return 页面 DTO
     */
    private PageSchemaDTO fromSnapshot(SchemaReleaseEntity release) {
        SchemaReleaseMeta meta = lowCodeReleaseService.parseMeta(release.getMetaJson());
        PageSchemaEntity entity = new PageSchemaEntity();
        entity.setTenantId(release.getTenantId());
        entity.setCode(release.getSchemaCode());
        entity.setName(meta.getName() == null ? release.getSchemaCode() : meta.getName());
        entity.setRoutePath(meta.getRoutePath());
        entity.setIcon(meta.getIcon());
        entity.setPerms(meta.getPerms());
        entity.setDescription(meta.getDescription());
        entity.setSchemaJson(release.getSchemaJson());
        entity.setStatus(SchemaStatus.PUBLISHED.getCode());
        entity.setVersion(release.getReleaseVersion());
        entity.setLockVersion(0);
        return withRelease(pageSchemaAssembler.toDTO(entity), release.getReleaseVersion());
    }

    /**
     * 构造页面快照元数据。
     *
     * @param entity 页面实体
     * @return 元数据快照
     */
    private SchemaReleaseMeta pageMeta(PageSchemaEntity entity) {
        String formCode = null;
        try {
            formCode = schemaJsonValidator.extractFormCode(entity.getSchemaJson());
        } catch (SchemaValidationException ignored) {
            // schema 已在发布前校验，此处仅兜底
        }
        return SchemaReleaseMeta.builder()
                .name(entity.getName())
                .routePath(entity.getRoutePath())
                .icon(entity.getIcon())
                .perms(entity.getPerms())
                .description(entity.getDescription())
                .formCode(formCode)
                .build();
    }

    /**
     * 为 DTO 设置发布版本号。
     *
     * @param dto 页面 DTO
     * @param releaseVersion 发布版本号
     * @return DTO
     */
    private PageSchemaDTO withRelease(PageSchemaDTO dto, Integer releaseVersion) {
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
