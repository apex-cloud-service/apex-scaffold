package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.assembler.lowcode.LowCodeDataModelAssembler;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataDdlDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataFieldRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelExportDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataRelationRequest;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.LowCodeDataModelRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 低代码数据模型元数据应用服务。
 *
 * <p>负责模型元数据 CRUD、发布、DDL 预览与导出；批次 D 采用「代码生成优先」路线，
 * 元数据用于生成 DDL 与独立 DDD 模块代码，不提供运行期动态表操作。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LowCodeDataModelService {

    /** 字段类型白名单。 */
    private static final Set<String> FIELD_TYPES =
            Set.of("string", "text", "number", "decimal", "boolean", "date", "datetime", "json", "enum");

    /** 关系类型白名单。 */
    /** 关系类型：多对一。 */
    private static final String RELATION_TYPE_MANY_TO_ONE = "many-to-one";

    private static final Set<String> RELATION_TYPES = Set.of(RELATION_TYPE_MANY_TO_ONE, "one-to-many");

    /** 系统保留字段。 */
    private static final Set<String> RESERVED_FIELDS =
            Set.of("id", "tenant_id", "version", "deleted", "create_time", "update_time");

    /** 小写标识符正则。 */
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("^[a-z][a-z0-9_]*$");

    /** 标识符最大长度。 */
    private static final int MAX_IDENTIFIER_LENGTH = 100;

    /** 字段长度下限。 */
    private static final int MIN_FIELD_LENGTH = 1;

    /** 字段长度上限。 */
    private static final int MAX_FIELD_LENGTH = 4000;

    /** 小数位下限。 */
    private static final int MIN_PRECISION = 0;

    /** 小数位上限。 */
    private static final int MAX_PRECISION = 10;

    /** 模型仓储。 */
    private final LowCodeDataModelRepository repository;

    /** 转换器。 */
    private final LowCodeDataModelAssembler assembler;

    /** DDL 生成器。 */
    private final LowCodeDdlGenerator ddlGenerator;

    /** 租户守卫。 */
    private final TenantGuard tenantGuard;

    /** 低代码运行指标。 */
    private final LowCodeMetrics lowCodeMetrics;

    /**
     * 分页查询数据模型。
     *
     * @param keyword 关键字
     * @param status 状态
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    public Mono<PageResponse<LowCodeDataModelDTO>> list(String keyword, Integer status, int pageNum, int pageSize) {
        if (pageNum < 1 || pageSize < 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "分页参数必须为正数");
        }
        return tenantId()
                .flatMap(tenant -> repository
                        .search(tenant, keyword, status, pageNum, pageSize)
                        .map(page -> PageResponse.of(
                                page.getRecords().stream().map(assembler::toDTO).toList(),
                                page.getTotal(),
                                pageNum,
                                pageSize)));
    }

    /**
     * 按主键查询数据模型详情。
     *
     * @param id 主键
     * @return 模型 DTO
     */
    public Mono<LowCodeDataModelDTO> findById(Long id) {
        return tenantId()
                .flatMap(tenant -> repository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据模型不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .map(assembler::toDTO));
    }

    /**
     * 创建数据模型草稿。
     *
     * @param request 请求
     * @return 创建后的模型
     */
    public Mono<LowCodeDataModelDTO> create(LowCodeDataModelRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId().flatMap(tenant -> {
                    validateRequest(request, false);
                    return ensureCodeAvailable(tenant, request.getCode(), null).then(Mono.defer(() -> {
                        LowCodeDataModelEntity entity = assembler.toEntity(request);
                        entity.setTenantId(tenant);
                        entity.setStatus(SchemaStatus.DRAFT.getCode());
                        entity.setLockVersion(0);
                        return repository.insert(entity).then(Mono.fromSupplier(() -> assembler.toDTO(entity)));
                    }));
                })));
    }

    /**
     * 更新数据模型草稿。
     *
     * @param id 主键
     * @param request 请求
     * @return 更新后的模型
     */
    public Mono<LowCodeDataModelDTO> update(Long id, LowCodeDataModelRequest request) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId().flatMap(tenant -> {
                    validateRequest(request, false);
                    return repository
                            .findById(id)
                            .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据模型不存在")))
                            .flatMap(entity ->
                                    requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                            .flatMap(entity ->
                                    requireVersion(entity, request.getVersion()).thenReturn(entity))
                            .flatMap(entity -> ensureCodeAvailable(tenant, request.getCode(), id)
                                    .thenReturn(entity))
                            .flatMap(entity -> {
                                assembler.updateEntity(request, entity);
                                return repository
                                        .updateById(entity)
                                        .flatMap(rows -> rows > 0
                                                ? Mono.just(assembler.toDTO(entity))
                                                : Mono.error(new BusinessException(
                                                        ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                            });
                })));
    }

    /**
     * 删除数据模型（仅草稿允许删除）。
     *
     * @param id 主键
     * @return 是否删除成功
     */
    public Mono<Boolean> delete(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> repository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据模型不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    if (entity.isPublished()) {
                                        return Mono.error(
                                                new BusinessException(ResultCode.PARAM_ERROR, "数据模型已发布，不能删除"));
                                    }
                                    return repository.deleteById(id).map(rows -> rows > 0);
                                }))));
    }

    /**
     * 发布数据模型（发布前要求至少一个字段）。
     *
     * @param id 主键
     * @return 发布后的模型
     */
    public Mono<LowCodeDataModelDTO> publish(Long id) {
        return tenantGuard
                .assertActive()
                .then(Mono.defer(() -> tenantId()
                        .flatMap(tenant -> repository
                                .findById(id)
                                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据模型不存在")))
                                .flatMap(entity -> requireTenant(entity.getTenantId(), tenant)
                                        .thenReturn(entity))
                                .flatMap(entity -> {
                                    if (entity.getFields() == null
                                            || entity.getFields().isEmpty()) {
                                        return Mono.error(
                                                new BusinessException(ResultCode.PARAM_ERROR, "数据模型至少需要一个字段后才能发布"));
                                    }
                                    entity.setStatus(SchemaStatus.PUBLISHED.getCode());
                                    return repository
                                            .updateById(entity)
                                            .doOnNext(rows -> {
                                                if (rows > 0) {
                                                    lowCodeMetrics.recordPublish("data-model");
                                                }
                                            })
                                            .flatMap(rows -> rows > 0
                                                    ? Mono.just(assembler.toDTO(entity))
                                                    : Mono.error(new BusinessException(
                                                            ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试")));
                                }))));
    }

    /**
     * 预览数据模型 DDL（MySQL / PostgreSQL）。
     *
     * @param id 主键
     * @return DDL 预览
     */
    public Mono<LowCodeDataDdlDTO> ddlPreview(Long id) {
        return tenantId()
                .flatMap(tenant -> repository
                        .findById(id)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "数据模型不存在")))
                        .flatMap(entity ->
                                requireTenant(entity.getTenantId(), tenant).thenReturn(entity))
                        .map(entity -> LowCodeDataDdlDTO.builder()
                                .mysql(ddlGenerator.generateMysql(entity))
                                .postgresql(ddlGenerator.generatePostgresql(entity))
                                .build()));
    }

    /**
     * 导出当前租户全部数据模型（含字段与关系，供 apex-generator 使用）。
     *
     * @return 导出包
     */
    public Mono<LowCodeDataModelExportDTO> export() {
        return tenantId()
                .flatMap(tenant -> repository
                        .findAllWithDetails(tenant)
                        .map(list -> LowCodeDataModelExportDTO.builder()
                                .models(list.stream().map(assembler::toDTO).toList())
                                .build()));
    }

    /**
     * 校验请求参数与字段/关系元数据。
     *
     * @param request 请求
     * @param requireFields 是否要求至少一个字段
     */
    private void validateRequest(LowCodeDataModelRequest request, boolean requireFields) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求不能为空");
        }
        requireIdentifier(request.getCode(), "模型编码");
        requireIdentifier(request.getPhysicalTable(), "物理表名");
        List<LowCodeDataFieldRequest> fields = request.getFields() == null ? List.of() : request.getFields();
        if (requireFields && fields.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "至少需要一个字段");
        }
        Set<String> fieldCodes = new HashSet<>();
        for (LowCodeDataFieldRequest field : fields) {
            requireIdentifier(field.getFieldCode(), "字段编码");
            if (RESERVED_FIELDS.contains(field.getFieldCode())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "字段编码为系统保留字段: " + field.getFieldCode());
            }
            if (!fieldCodes.add(field.getFieldCode())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "字段编码重复: " + field.getFieldCode());
            }
            if (!FIELD_TYPES.contains(field.getType())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的字段类型: " + field.getType());
            }
            boolean enumOptionsMissing =
                    field.getEnumOptions() == null || field.getEnumOptions().isBlank();
            if ("enum".equals(field.getType()) && enumOptionsMissing) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "枚举字段必须配置 enumOptions");
            }
            if (isOutOfRange(field.getLength(), MIN_FIELD_LENGTH, MAX_FIELD_LENGTH)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "字段长度需在 1-4000 之间");
            }
            if (isOutOfRange(field.getPrecision(), MIN_PRECISION, MAX_PRECISION)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "字段小数位数需在 0-10 之间");
            }
        }
        List<LowCodeDataRelationRequest> relations =
                request.getRelations() == null ? List.of() : request.getRelations();
        Set<String> relationKeys = new HashSet<>();
        for (LowCodeDataRelationRequest relation : relations) {
            requireIdentifier(relation.getTargetModelCode(), "目标模型编码");
            if (!RELATION_TYPES.contains(relation.getRelationType())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的关系类型: " + relation.getRelationType());
            }
            if (RELATION_TYPE_MANY_TO_ONE.equals(relation.getRelationType())
                    && !fieldCodes.isEmpty()
                    && !fieldCodes.contains(relation.getFieldCode())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "关系关联字段不存在: " + relation.getFieldCode());
            }
            if (relation.getTargetTable() != null && !relation.getTargetTable().isBlank()) {
                requireIdentifier(relation.getTargetTable(), "目标表名");
            }
            if (relation.getTargetDisplayField() != null
                    && !relation.getTargetDisplayField().isBlank()) {
                requireIdentifier(relation.getTargetDisplayField(), "目标展示字段");
            }
            String key =
                    relation.getFieldCode() + "->" + relation.getTargetModelCode() + ":" + relation.getRelationType();
            if (!relationKeys.add(key)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "关系定义重复: " + key);
            }
        }
    }

    private void requireIdentifier(String value, String label) {
        if (!isValidIdentifier(value)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, label + "格式不合法");
        }
    }

    private boolean isValidIdentifier(String value) {
        return value != null
                && value.length() <= MAX_IDENTIFIER_LENGTH
                && IDENTIFIER_PATTERN.matcher(value).matches();
    }

    private boolean isOutOfRange(Integer value, int min, int max) {
        return value != null && (value < min || value > max);
    }

    private Mono<Void> ensureCodeAvailable(String tenant, String code, Long excludeId) {
        return repository.findByCode(tenant, code).flatMap(existing -> {
            if (excludeId == null || !excludeId.equals(existing.getId())) {
                return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "模型编码已存在"));
            }
            return Mono.empty();
        });
    }

    private Mono<Void> requireTenant(String entityTenant, String currentTenant) {
        if (!currentTenant.equals(entityTenant)) {
            return Mono.error(new BusinessException(ResultCode.FORBIDDEN, "无权访问其他租户数据"));
        }
        return Mono.empty();
    }

    private Mono<Void> requireVersion(LowCodeDataModelEntity entity, Integer version) {
        if (version == null || !version.equals(entity.getLockVersion())) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "数据已被更新，请刷新后重试"));
        }
        return Mono.empty();
    }

    private Mono<String> tenantId() {
        return Mono.deferContextual(context -> {
            String tenant = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
            return tenant == null || tenant.isBlank()
                    ? Mono.error(new BusinessException(ResultCode.FORBIDDEN, "租户上下文不能为空"))
                    : Mono.just(tenant);
        });
    }
}
