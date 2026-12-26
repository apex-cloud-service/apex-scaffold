package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.assembler.lowcode.FormSchemaAssembler;
import com.apex.scaffold.application.assembler.lowcode.PageSchemaAssembler;
import com.apex.scaffold.application.dto.lowcode.FormSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.FormSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeAppInstantiateResultDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeExportPackageDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeImportRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeImportResultDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeTemplateDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaRequest;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.lowcode.FormSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import com.apex.scaffold.domain.repository.FormSchemaRepository;
import com.apex.scaffold.domain.repository.PageSchemaRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 低代码 Schema 导出、导入与内置模板服务。
 *
 * <p>导出包包含工作副本的表单/页面定义；导入支持 {@code NEW}（仅新建，冲突跳过）
 * 与 {@code OVERWRITE_DRAFT}（覆盖工作副本）两种模式，逐项复用应用服务校验。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Service
@RequiredArgsConstructor
public class LowCodePackageService {

    /** 导入模式：仅新建，冲突跳过。 */
    private static final String MODE_NEW = "NEW";

    /** 导入模式：覆盖工作副本。 */
    private static final String MODE_OVERWRITE_DRAFT = "OVERWRITE_DRAFT";

    /** 表单仓储。 */
    private final FormSchemaRepository formSchemaRepository;

    /** 页面仓储。 */
    private final PageSchemaRepository pageSchemaRepository;

    /** 表单转换器。 */
    private final FormSchemaAssembler formSchemaAssembler;

    /** 页面转换器。 */
    private final PageSchemaAssembler pageSchemaAssembler;

    /** 表单应用服务。 */
    private final FormSchemaService formSchemaService;

    /** 页面应用服务。 */
    private final PageSchemaService pageSchemaService;

    /** 数据模型应用服务。 */
    private final LowCodeDataModelService lowCodeDataModelService;

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper;

    /**
     * 导出当前租户的表单与页面工作副本。
     *
     * @param codes 形如 {@code form:code,page:code} 的编码列表；为空时导出全部
     * @return 导出包
     */
    public Mono<LowCodeExportPackageDTO> exportPackage(List<String> codes) {
        return tenantId().flatMap(tenant -> {
            List<String> formCodes = new ArrayList<>();
            List<String> pageCodes = new ArrayList<>();
            if (codes != null && !codes.isEmpty()) {
                for (String item : codes) {
                    if (item == null || item.isBlank()) {
                        continue;
                    }
                    String trimmed = item.trim();
                    if (trimmed.startsWith("form:")) {
                        formCodes.add(trimmed.substring("form:".length()));
                    } else if (trimmed.startsWith("page:")) {
                        pageCodes.add(trimmed.substring("page:".length()));
                    } else {
                        throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的导出编码: " + trimmed);
                    }
                }
            }
            Mono<List<FormSchemaDTO>> formsMono;
            if (formCodes.isEmpty() && pageCodes.isEmpty()) {
                formsMono = formSchemaRepository
                        .search(tenant, null, null, 1, 1000)
                        .map(page -> page.getRecords().stream()
                                .map(formSchemaAssembler::toDTO)
                                .toList());
            } else {
                formsMono = Flux.fromIterable(formCodes)
                        .concatMap(code -> formSchemaRepository.findByCode(code))
                        .map(formSchemaAssembler::toDTO)
                        .collectList();
            }
            Mono<List<PageSchemaDTO>> pagesMono;
            if (formCodes.isEmpty() && pageCodes.isEmpty()) {
                pagesMono = pageSchemaRepository
                        .search(tenant, null, null, 1, 1000)
                        .map(page -> page.getRecords().stream()
                                .map(pageSchemaAssembler::toDTO)
                                .toList());
            } else {
                pagesMono = Flux.fromIterable(pageCodes)
                        .concatMap(code -> pageSchemaRepository.findByCode(code))
                        .map(pageSchemaAssembler::toDTO)
                        .collectList();
            }
            return formsMono.zipWith(
                    pagesMono,
                    (forms, pages) -> LowCodeExportPackageDTO.builder()
                            .exportVersion("1")
                            .exportedAt(LocalDateTime.now())
                            .forms(forms)
                            .pages(pages)
                            .build());
        });
    }

    /**
     * 导入表单与页面定义。
     *
     * @param request 导入请求
     * @return 导入结果
     */
    public Mono<LowCodeImportResultDTO> importPackage(LowCodeImportRequest request) {
        String mode = request.getMode() == null ? "" : request.getMode().trim();
        if (!MODE_NEW.equals(mode) && !MODE_OVERWRITE_DRAFT.equals(mode)) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "不支持的导入模式: " + mode));
        }
        LowCodeExportPackageDTO pkg = request.getPackageData();
        if (pkg == null) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "导入包不能为空"));
        }
        List<String> conflicts = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        AtomicInteger formsCreated = new AtomicInteger();
        AtomicInteger formsUpdated = new AtomicInteger();
        AtomicInteger pagesCreated = new AtomicInteger();
        AtomicInteger pagesUpdated = new AtomicInteger();
        Mono<Void> forms = Flux.fromIterable(pkg.getForms() == null ? List.<FormSchemaDTO>of() : pkg.getForms())
                .concatMap(dto -> importForm(dto, mode, conflicts, warnings, formsCreated, formsUpdated))
                .then();
        Mono<Void> pages = Flux.fromIterable(pkg.getPages() == null ? List.<PageSchemaDTO>of() : pkg.getPages())
                .concatMap(dto -> importPage(dto, mode, conflicts, warnings, pagesCreated, pagesUpdated))
                .then();
        return forms.then(pages)
                .then(Mono.fromSupplier(() -> LowCodeImportResultDTO.builder()
                        .formsCreated(formsCreated.get())
                        .formsUpdated(formsUpdated.get())
                        .pagesCreated(pagesCreated.get())
                        .pagesUpdated(pagesUpdated.get())
                        .conflicts(conflicts)
                        .warnings(warnings)
                        .build()));
    }

    /**
     * 查询内置模板。
     *
     * @return 内置模板列表
     */
    public List<LowCodeTemplateDTO> templates() {
        return List.of(
                LowCodeTemplateDTO.builder()
                        .key("customer-form")
                        .name("客户信息表单")
                        .type("FORM")
                        .description("基础客户信息录入表单模板")
                        .schemaJson("{\"key\":\"customer\",\"title\":\"客户信息\",\"form\":["
                                + "{\"prop\":\"name\",\"label\":\"姓名\",\"control\":\"input\"},"
                                + "{\"prop\":\"phone\",\"label\":\"手机号\",\"control\":\"input\"},"
                                + "{\"prop\":\"remark\",\"label\":\"备注\",\"control\":\"textarea\"}]}")
                        .build(),
                LowCodeTemplateDTO.builder()
                        .key("customer-page")
                        .name("客户管理页面")
                        .type("PAGE")
                        .description("基础客户列表页面模板（不含数据源，需按需配置）")
                        .schemaJson("{\"key\":\"customer\",\"title\":\"客户管理\",\"form\":[],"
                                + "\"columns\":[{\"prop\":\"name\",\"label\":\"姓名\"},"
                                + "{\"prop\":\"phone\",\"label\":\"手机号\"}]}")
                        .build());
    }

    /**
     * 查询内置应用模板（数据模型 + 表单 + 页面资产包）。
     *
     * <p>批次 D3 应用资产库最小实现：返回可直接导出/导入的资产包 JSON，
     * 供前端模板中心展示与二次编辑。</p>
     *
     * @return 应用模板列表
     */
    public List<LowCodeTemplateDTO> appTemplates() {
        String customerModel = "{\"code\":\"customer\",\"name\":\"客户\",\"physicalTable\":\"lc_customer\","
                + "\"description\":\"客户主数据模型\",\"fields\":["
                + "{\"fieldCode\":\"name\",\"label\":\"客户名称\",\"type\":\"string\",\"length\":100,"
                + "\"nullable\":false,\"indexed\":true,\"sort\":1},"
                + "{\"fieldCode\":\"phone\",\"label\":\"手机号\",\"type\":\"string\",\"length\":32,"
                + "\"nullable\":true,\"indexed\":false,\"sort\":2},"
                + "{\"fieldCode\":\"level\",\"label\":\"客户等级\",\"type\":\"enum\",\"length\":32,"
                + "\"enumOptions\":\"NORMAL,VIP,STRATEGIC\",\"nullable\":true,\"indexed\":false,\"sort\":3}],"
                + "\"relations\":[]}";
        String customerForm = "{\"key\":\"customer\",\"title\":\"客户信息\",\"form\":["
                + "{\"prop\":\"name\",\"label\":\"客户名称\",\"control\":\"input\",\"span\":12},"
                + "{\"prop\":\"phone\",\"label\":\"手机号\",\"control\":\"input\",\"span\":12},"
                + "{\"prop\":\"level\",\"label\":\"客户等级\",\"control\":\"select\",\"span\":12,"
                + "\"options\":[{\"value\":\"NORMAL\",\"label\":\"普通\"},{\"value\":\"VIP\",\"label\":\"VIP\"}]}]}";
        String customerPage = "{\"key\":\"customer\",\"title\":\"客户管理\",\"form\":[],"
                + "\"columns\":[{\"prop\":\"name\",\"label\":\"客户名称\"},{\"prop\":\"phone\",\"label\":\"手机号\"},"
                + "{\"prop\":\"level\",\"label\":\"客户等级\"}]}";
        String approvalModel = "{\"code\":\"leave_apply\",\"name\":\"请假申请\",\"physicalTable\":\"lc_leave_apply\","
                + "\"description\":\"审批示例模型\",\"fields\":["
                + "{\"fieldCode\":\"applicant\",\"label\":\"申请人\",\"type\":\"string\",\"length\":64,"
                + "\"nullable\":false,\"indexed\":false,\"sort\":1},"
                + "{\"fieldCode\":\"days\",\"label\":\"天数\",\"type\":\"number\",\"nullable\":false,"
                + "\"indexed\":false,\"sort\":2},"
                + "{\"fieldCode\":\"reason\",\"label\":\"事由\",\"type\":\"text\",\"nullable\":true,"
                + "\"indexed\":false,\"sort\":3}],\"relations\":[]}";
        String approvalForm = "{\"key\":\"leave_apply\",\"title\":\"请假申请\",\"form\":["
                + "{\"prop\":\"applicant\",\"label\":\"申请人\",\"control\":\"input\",\"span\":12},"
                + "{\"prop\":\"days\",\"label\":\"天数\",\"control\":\"number\",\"span\":12},"
                + "{\"prop\":\"reason\",\"label\":\"事由\",\"control\":\"textarea\",\"span\":24}]}";
        String approvalPage = "{\"key\":\"leave_apply\",\"title\":\"请假审批\",\"form\":[],"
                + "\"columns\":[{\"prop\":\"applicant\",\"label\":\"申请人\"},{\"prop\":\"days\",\"label\":\"天数\"},"
                + "{\"prop\":\"reason\",\"label\":\"事由\"}]}";
        return List.of(
                LowCodeTemplateDTO.builder()
                        .key("customer-app")
                        .name("客户管理应用")
                        .type("APP")
                        .description("客户主数据模型 + 录入表单 + 列表页面资产包")
                        .schemaJson("{\"models\":[" + customerModel + "],\"forms\":[{\"code\":\"customer_form\","
                                + "\"name\":\"客户信息\",\"schemaJson\":" + quote(customerForm) + "}],"
                                + "\"pages\":[{\"code\":\"customer_page\",\"name\":\"客户管理\","
                                + "\"routePath\":\"/lowcode/customer\",\"schemaJson\":" + quote(customerPage) + "}]}")
                        .build(),
                LowCodeTemplateDTO.builder()
                        .key("approval-app")
                        .name("请假审批应用")
                        .type("APP")
                        .description("请假申请模型 + 表单 + 审批列表页面资产包")
                        .schemaJson("{\"models\":[" + approvalModel + "],\"forms\":[{\"code\":\"leave_apply_form\","
                                + "\"name\":\"请假申请\",\"schemaJson\":" + quote(approvalForm) + "}],"
                                + "\"pages\":[{\"code\":\"leave_apply_page\",\"name\":\"请假审批\","
                                + "\"routePath\":\"/lowcode/leave-apply\",\"schemaJson\":" + quote(approvalPage)
                                + "}]}")
                        .build());
    }

    /**
     * 按应用模板键一键落库创建数据模型、表单与页面草稿。
     *
     * <p>模板内容来自内置应用资产包；创建过程复用各应用服务的校验与持久化，
     * 模型、表单、页面依次创建，未跨服务回滚（单库本地事务由各服务分别保证）。</p>
     *
     * @param key 应用模板键，例如 {@code customer-app}
     * @return 实例化结果（含已创建的模型、表单与页面）
     */
    public Mono<LowCodeAppInstantiateResultDTO> instantiateAppTemplate(String key) {
        if (key == null || key.isBlank()) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "应用模板键不能为空"));
        }
        String trimmedKey = key.trim();
        LowCodeTemplateDTO template = appTemplates().stream()
                .filter(item -> trimmedKey.equals(item.getKey()))
                .findFirst()
                .orElse(null);
        if (template == null) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "应用模板不存在: " + trimmedKey));
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(template.getSchemaJson());
        } catch (JsonProcessingException e) {
            return Mono.error(new BusinessException(ResultCode.PARAM_ERROR, "应用模板定义不是合法 JSON"));
        }
        return Flux.fromIterable(root.path("models"))
                .concatMap(node -> lowCodeDataModelService.create(parseNode(node, LowCodeDataModelRequest.class)))
                .collectList()
                .flatMap(models -> Flux.fromIterable(root.path("forms"))
                        .concatMap(node -> formSchemaService.create(parseNode(node, FormSchemaRequest.class)))
                        .collectList()
                        .flatMap(forms -> Flux.fromIterable(root.path("pages"))
                                .concatMap(node -> pageSchemaService.create(parseNode(node, PageSchemaRequest.class)))
                                .collectList()
                                .map(pages -> LowCodeAppInstantiateResultDTO.builder()
                                        .templateKey(trimmedKey)
                                        .models(models)
                                        .forms(forms)
                                        .pages(pages)
                                        .build())));
    }

    private <T> T parseNode(JsonNode node, Class<T> type) {
        try {
            return objectMapper.treeToValue(node, type);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "应用模板节点解析失败");
        }
    }

    private String quote(String json) {
        try {
            return "\"" + json.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        } catch (RuntimeException ex) {
            return "\"\"";
        }
    }

    /**
     * 导入单个表单。
     *
     * @param dto 表单 DTO
     * @param mode 导入模式
     * @param conflicts 冲突收集
     * @param warnings 告警收集
     * @param created 新建计数
     * @param updated 更新计数
     * @return 完成信号
     */
    private Mono<Void> importForm(
            FormSchemaDTO dto,
            String mode,
            List<String> conflicts,
            List<String> warnings,
            AtomicInteger created,
            AtomicInteger updated) {
        if (dto == null || dto.getCode() == null || dto.getCode().isBlank()) {
            warnings.add("跳过缺少编码的表单");
            return Mono.empty();
        }
        return formSchemaRepository
                .findByCode(dto.getCode())
                .map(java.util.Optional::of)
                .defaultIfEmpty(java.util.Optional.empty())
                .flatMap(optional -> {
                    if (optional.isPresent()) {
                        FormSchemaEntity existing = optional.get();
                        if (MODE_NEW.equals(mode)) {
                            conflicts.add("表单编码已存在，已跳过: " + dto.getCode());
                            return Mono.empty();
                        }
                        FormSchemaRequest request = FormSchemaRequest.builder()
                                .code(dto.getCode())
                                .name(dto.getName())
                                .schemaJson(dto.getSchemaJson())
                                .description(dto.getDescription())
                                .version(existing.getLockVersion())
                                .build();
                        return formSchemaService
                                .update(existing.getId(), request)
                                .doOnNext(result -> updated.incrementAndGet())
                                .then();
                    }
                    FormSchemaRequest request = FormSchemaRequest.builder()
                            .code(dto.getCode())
                            .name(dto.getName())
                            .schemaJson(dto.getSchemaJson())
                            .description(dto.getDescription())
                            .build();
                    return formSchemaService
                            .create(request)
                            .doOnNext(result -> created.incrementAndGet())
                            .then();
                })
                .onErrorResume(BusinessException.class, e -> {
                    conflicts.add("表单导入失败[" + dto.getCode() + "]: " + e.getMessage());
                    return Mono.empty();
                });
    }

    /**
     * 导入单个页面。
     *
     * @param dto 页面 DTO
     * @param mode 导入模式
     * @param conflicts 冲突收集
     * @param warnings 告警收集
     * @param created 新建计数
     * @param updated 更新计数
     * @return 完成信号
     */
    private Mono<Void> importPage(
            PageSchemaDTO dto,
            String mode,
            List<String> conflicts,
            List<String> warnings,
            AtomicInteger created,
            AtomicInteger updated) {
        if (dto == null || dto.getCode() == null || dto.getCode().isBlank()) {
            warnings.add("跳过缺少编码的页面");
            return Mono.empty();
        }
        return pageSchemaRepository
                .findByCode(dto.getCode())
                .map(java.util.Optional::of)
                .defaultIfEmpty(java.util.Optional.empty())
                .flatMap(optional -> {
                    if (optional.isPresent()) {
                        PageSchemaEntity existing = optional.get();
                        if (MODE_NEW.equals(mode)) {
                            conflicts.add("页面编码已存在，已跳过: " + dto.getCode());
                            return Mono.empty();
                        }
                        PageSchemaRequest request = PageSchemaRequest.builder()
                                .code(dto.getCode())
                                .name(dto.getName())
                                .routePath(dto.getRoutePath())
                                .icon(dto.getIcon())
                                .perms(dto.getPerms())
                                .schemaJson(dto.getSchemaJson())
                                .description(dto.getDescription())
                                .version(existing.getLockVersion())
                                .build();
                        return pageSchemaService
                                .update(existing.getId(), request)
                                .doOnNext(result -> updated.incrementAndGet())
                                .then();
                    }
                    PageSchemaRequest request = PageSchemaRequest.builder()
                            .code(dto.getCode())
                            .name(dto.getName())
                            .routePath(dto.getRoutePath())
                            .icon(dto.getIcon())
                            .perms(dto.getPerms())
                            .schemaJson(dto.getSchemaJson())
                            .description(dto.getDescription())
                            .build();
                    return pageSchemaService
                            .create(request)
                            .doOnNext(result -> created.incrementAndGet())
                            .then();
                })
                .onErrorResume(BusinessException.class, e -> {
                    conflicts.add("页面导入失败[" + dto.getCode() + "]: " + e.getMessage());
                    return Mono.empty();
                });
    }

    /**
     * 从 Reactor 上下文读取当前租户 ID。
     *
     * @return 租户 ID
     */
    private Mono<String> tenantId() {
        return Mono.deferContextual(context -> {
            String tenant = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
            return tenant == null || tenant.isBlank()
                    ? Mono.error(new BusinessException(ResultCode.FORBIDDEN, "租户上下文不能为空"))
                    : Mono.just(tenant);
        });
    }
}
