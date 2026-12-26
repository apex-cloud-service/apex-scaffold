package com.apex.scaffold.application.service.lowcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.assembler.lowcode.PageSchemaAssembler;
import com.apex.scaffold.application.dto.lowcode.PageSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.PublishedPageDTO;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.apex.scaffold.domain.model.lowcode.PageSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.PageSchemaRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 低代码页面 Schema 应用服务单元测试。
 *
 * <p>覆盖 create/update/delete/findById/getByCode/list/publish/unpublish/publishedList
 * 的成功路径与租户、编码、状态、校验失败分支。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PageSchemaService 单元测试")
class PageSchemaServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private PageSchemaRepository pageSchemaRepository;

    @Mock
    private PageSchemaAssembler pageSchemaAssembler;

    @Mock
    private SchemaJsonValidator schemaJsonValidator;

    @Mock
    private TenantGuard tenantGuard;

    @Mock
    private LowCodeReleaseService lowCodeReleaseService;

    @Mock
    private com.apex.scaffold.domain.repository.LowCodeGovernanceRepository governanceRepository;

    @Mock
    private com.apex.scaffold.domain.repository.LowCodeDataSourceRepository lowCodeDataSourceRepository;

    @Mock
    private LowCodeMaterialService lowCodeMaterialService;

    @Mock
    private LowCodeMetrics lowCodeMetrics;

    private PageSchemaService service;

    @BeforeEach
    void setUp() {
        service = new PageSchemaService(
                pageSchemaRepository,
                pageSchemaAssembler,
                schemaJsonValidator,
                tenantGuard,
                lowCodeReleaseService,
                lowCodeDataSourceRepository,
                lowCodeMaterialService,
                lowCodeMetrics,
                governanceRepository);
        lenient().when(tenantGuard.assertActive()).thenReturn(Mono.empty());
        lenient()
                .when(lowCodeMaterialService.findMissingPublishedKeys(any(), any()))
                .thenReturn(Mono.just(java.util.Set.of()));
        lenient()
                .when(lowCodeDataSourceRepository.findPublishedByCode(anyString(), anyString()))
                .thenReturn(Mono.just(new com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity()));
        lenient()
                .when(lowCodeReleaseService.findActive(any(), any(), any()))
                .thenReturn(Mono.just(java.util.Optional.empty()));
        lenient().when(lowCodeReleaseService.listActive(any(), any())).thenReturn(Mono.just(List.of()));
        lenient().when(governanceRepository.permissionExists(anyString())).thenReturn(Mono.just(true));
        lenient()
                .when(pageSchemaRepository.existsByRoutePath(anyString(), anyString(), any()))
                .thenReturn(Mono.just(false));
        lenient()
                .when(lowCodeReleaseService.parseMeta(anyString()))
                .thenReturn(new com.apex.scaffold.domain.model.lowcode.SchemaReleaseMeta());
        lenient().when(pageSchemaAssembler.toEntity(any())).thenReturn(entity(null, null, null));
        lenient()
                .when(governanceRepository.ensurePermission(anyString(), anyString(), anyString()))
                .thenReturn(Mono.just(1L));
        lenient().when(lowCodeReleaseService.deactivate(any(), any(), any())).thenReturn(Mono.empty());
        lenient()
                .when(lowCodeReleaseService.publishSnapshot(any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> Mono.just(com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity.builder()
                        .tenantId(inv.getArgument(0))
                        .schemaType(((com.apex.scaffold.domain.model.lowcode.SchemaType) inv.getArgument(1)).name())
                        .schemaCode(inv.getArgument(2))
                        .releaseVersion(1)
                        .schemaJson(inv.getArgument(3))
                        .status("ACTIVE")
                        .build()));
        lenient().when(pageSchemaAssembler.toDTO(any())).thenAnswer(inv -> {
            PageSchemaEntity entity = inv.getArgument(0);
            PageSchemaDTO dto = new PageSchemaDTO();
            dto.setId(entity.getId());
            dto.setTenantId(entity.getTenantId());
            dto.setCode(entity.getCode());
            dto.setStatus(entity.getStatus());
            return dto;
        });
        lenient().when(pageSchemaAssembler.toPublishedDTO(any())).thenAnswer(inv -> {
            PageSchemaEntity entity = inv.getArgument(0);
            PublishedPageDTO dto = new PublishedPageDTO();
            dto.setCode(entity.getCode());
            dto.setName(entity.getName());
            dto.setRoutePath(entity.getRoutePath());
            return dto;
        });
    }

    private static PageSchemaRequest request() {
        PageSchemaRequest req = new PageSchemaRequest();
        req.setCode("customer-page");
        req.setName("客户管理");
        req.setRoutePath("/lowcode/customer");
        req.setSchemaJson("{\"form\":[],\"columns\":[]}");
        return req;
    }

    private static PageSchemaEntity entity(Long id, String tenant, Integer status) {
        PageSchemaEntity en = new PageSchemaEntity();
        en.setId(id);
        en.setTenantId(tenant);
        en.setCode("customer-page");
        en.setName("客户管理");
        en.setRoutePath("/lowcode/customer");
        en.setSchemaJson("{\"form\":[],\"columns\":[]}");
        en.setStatus(status);
        return en;
    }

    private static <T> StepVerifier.FirstStep<T> runInTenant(Mono<T> mono) {
        return StepVerifier.create(mono.contextWrite(TenantContext.withTenant(TENANT)));
    }

    @Test
    @DisplayName("create 成功应写入草稿状态")
    void create_success() {
        when(pageSchemaRepository.findByCode("customer-page")).thenReturn(Mono.empty());
        when(pageSchemaAssembler.toEntity(any())).thenReturn(entity(null, null, null));
        when(pageSchemaRepository.insert(any())).thenReturn(Mono.just(1));

        runInTenant(service.create(request()))
                .assertNext(dto -> {
                    assertThat(dto.getTenantId()).isEqualTo(TENANT);
                    assertThat(dto.getStatus()).isEqualTo(SchemaStatus.DRAFT.getCode());
                })
                .verifyComplete();
        verify(pageSchemaRepository).insert(any(PageSchemaEntity.class));
    }

    @Test
    @DisplayName("create 编码已存在应报错")
    void create_duplicateCode() {
        when(pageSchemaRepository.findByCode("customer-page")).thenReturn(Mono.just(entity(1L, TENANT, 0)));

        runInTenant(service.create(request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "页面编码已存在".equals(e.getMessage()))
                .verify();
        verify(pageSchemaRepository, never()).insert(any());
    }

    @Test
    @DisplayName("create schema 非法应映射为参数错误")
    void create_invalidSchema() {
        when(pageSchemaRepository.findByCode("customer-page")).thenReturn(Mono.empty());
        doThrow(new SchemaValidationException("columns[0].label", "必填字符串字段缺失或为空"))
                .when(schemaJsonValidator)
                .validatePageSchema(anyString());

        runInTenant(service.create(request()))
                .expectErrorMatches(
                        e -> e instanceof BusinessException && e.getMessage().contains("schema 校验失败[columns[0].label]"))
                .verify();
        verify(pageSchemaRepository, never()).insert(any());
    }

    @Test
    @DisplayName("create 租户上下文缺失应返回 FORBIDDEN")
    void create_missingTenant() {
        StepVerifier.create(service.create(request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "租户上下文不能为空".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("update 成功应更新并返回 DTO")
    void update_success() {
        PageSchemaEntity existing = entity(10L, TENANT, 0);
        existing.setLockVersion(0);
        PageSchemaRequest req = request();
        req.setVersion(0);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.findByCode("customer-page")).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.update(10L, req))
                .assertNext(dto -> assertThat(dto.getId()).isEqualTo(10L))
                .verifyComplete();
        verify(pageSchemaAssembler).updateEntity(any(), eq(existing));
        verify(pageSchemaRepository).updateById(existing);
    }

    @Test
    @DisplayName("update 已发布允许编辑工作副本")
    void update_publishedAllowedAsWorkingCopy() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode());
        existing.setLockVersion(0);
        PageSchemaRequest req = request();
        req.setVersion(0);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.findByCode("customer-page")).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.update(10L, req))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(SchemaStatus.PUBLISHED.getCode()))
                .verifyComplete();
        verify(pageSchemaRepository).updateById(existing);
    }

    @Test
    @DisplayName("update 缺少乐观锁版本号应报错")
    void update_missingVersion() {
        PageSchemaEntity existing = entity(10L, TENANT, 0);
        existing.setLockVersion(0);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));

        runInTenant(service.update(10L, request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "乐观锁版本号不能为空".equals(e.getMessage()))
                .verify();
        verify(pageSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("update 乐观锁版本号不一致应报错")
    void update_versionMismatch() {
        PageSchemaEntity existing = entity(10L, TENANT, 0);
        existing.setLockVersion(2);
        PageSchemaRequest req = request();
        req.setVersion(1);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));

        runInTenant(service.update(10L, req))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
        verify(pageSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("update 影响行数为 0 应报冲突")
    void update_rowsZeroConflict() {
        PageSchemaEntity existing = entity(10L, TENANT, 0);
        existing.setLockVersion(0);
        PageSchemaRequest req = request();
        req.setVersion(0);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.findByCode("customer-page")).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(0));

        runInTenant(service.update(10L, req))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("update 页面不存在应返回 NOT_FOUND")
    void update_notFound() {
        when(pageSchemaRepository.findById(99L)).thenReturn(Mono.empty());

        runInTenant(service.update(99L, request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "页面不存在".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("update 跨租户应返回 FORBIDDEN")
    void update_crossTenant() {
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, "tenant-b", 0)));

        runInTenant(service.update(10L, request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "无权访问其他租户的数据".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("update 编码被其他记录占用应报错")
    void update_duplicateCode() {
        PageSchemaEntity existing = entity(10L, TENANT, 0);
        existing.setLockVersion(0);
        PageSchemaRequest req = request();
        req.setVersion(0);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.findByCode("customer-page")).thenReturn(Mono.just(entity(20L, TENANT, 0)));

        runInTenant(service.update(10L, req))
                .expectErrorMatches(e -> e instanceof BusinessException && "页面编码已存在".equals(e.getMessage()))
                .verify();
        verify(pageSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("delete 草稿成功返回 true")
    void delete_success() {
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, TENANT, 0)));
        when(pageSchemaRepository.deleteById(10L)).thenReturn(Mono.just(1));

        runInTenant(service.delete(10L)).expectNext(true).verifyComplete();
        verify(pageSchemaRepository).deleteById(10L);
    }

    @Test
    @DisplayName("delete 已发布应拒绝")
    void delete_publishedRejected() {
        when(pageSchemaRepository.findById(10L))
                .thenReturn(Mono.just(entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode())));

        runInTenant(service.delete(10L))
                .expectErrorMatches(e -> e instanceof BusinessException && "页面已发布，请先下线".equals(e.getMessage()))
                .verify();
        verify(pageSchemaRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("delete 不存在应返回 NOT_FOUND")
    void delete_notFound() {
        when(pageSchemaRepository.findById(99L)).thenReturn(Mono.empty());

        runInTenant(service.delete(99L))
                .expectErrorMatches(e -> e instanceof BusinessException && "页面不存在".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("findById 成功与跨租户")
    void findById_cases() {
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, TENANT, 0)));
        runInTenant(service.findById(10L)).expectNextCount(1).verifyComplete();

        when(pageSchemaRepository.findById(11L)).thenReturn(Mono.just(entity(11L, "tenant-b", 0)));
        runInTenant(service.findById(11L))
                .expectErrorMatches(e -> e instanceof BusinessException && "无权访问其他租户的数据".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("getByCode 空编码、无 ACTIVE 快照与成功")
    void getByCode_cases() {
        runInTenant(service.getByCode(null))
                .expectErrorMatches(e -> e instanceof BusinessException && "页面编码不能为空".equals(e.getMessage()))
                .verify();

        when(lowCodeReleaseService.findActive(TENANT, com.apex.scaffold.domain.model.lowcode.SchemaType.PAGE, "draft"))
                .thenReturn(Mono.just(java.util.Optional.empty()));
        runInTenant(service.getByCode("draft"))
                .expectErrorMatches(e -> e instanceof BusinessException && "页面不存在".equals(e.getMessage()))
                .verify();

        com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity release =
                com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity.builder()
                        .tenantId(TENANT)
                        .schemaType("PAGE")
                        .schemaCode("customer-page")
                        .releaseVersion(1)
                        .schemaJson("{\"form\":[],\"columns\":[]}")
                        .metaJson("{}")
                        .status("ACTIVE")
                        .build();
        when(lowCodeReleaseService.findActive(
                        TENANT, com.apex.scaffold.domain.model.lowcode.SchemaType.PAGE, "customer-page"))
                .thenReturn(Mono.just(java.util.Optional.of(release)));
        runInTenant(service.getByCode("customer-page"))
                .assertNext(dto -> assertThat(dto.getReleaseVersion()).isEqualTo(1))
                .verifyComplete();
    }

    @Test
    @DisplayName("list 分页参数非正数应同步抛出参数错误")
    void list_invalidPage() {
        assertThatThrownBy(() -> service.list(null, null, 0, 10))
                .isInstanceOf(BusinessException.class)
                .hasMessage("分页参数必须为正数");
    }

    @Test
    @DisplayName("list 应将当前租户条件下推到仓储并直接返回分页总数")
    void list_pushesTenantToRepository() {
        PageSchemaEntity mine = entity(1L, TENANT, 0);
        when(pageSchemaRepository.search(eq(TENANT), eq("k"), eq(0), anyInt(), anyInt()))
                .thenReturn(Mono.just(PageResponse.of(List.of(mine), 1L, 1, 10)));

        runInTenant(service.list("k", 0, 1, 10))
                .assertNext(page -> {
                    assertThat(page.getTotal()).isEqualTo(1L);
                    assertThat(page.getRecords()).hasSize(1);
                    assertThat(page.getRecords().get(0).getId()).isEqualTo(1L);
                })
                .verifyComplete();
        verify(pageSchemaRepository).search(TENANT, "k", 0, 1, 10);
    }

    @Test
    @DisplayName("list 全部属于当前租户时应保留分页总数")
    void list_keepsTotalWhenAllOwn() {
        PageSchemaEntity mine = entity(1L, TENANT, 0);
        when(pageSchemaRepository.search(eq(TENANT), eq(null), eq(null), anyInt(), anyInt()))
                .thenReturn(Mono.just(PageResponse.of(List.of(mine), 30L, 1, 10)));

        runInTenant(service.list(null, null, 1, 10))
                .assertNext(page -> {
                    assertThat(page.getTotal()).isEqualTo(30L);
                    assertThat(page.getRecords()).hasSize(1);
                })
                .verifyComplete();
        verify(pageSchemaRepository).search(TENANT, null, null, 1, 10);
    }

    @Test
    @DisplayName("publish 成功应置为已发布")
    void publish_success() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode());
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.publish(10L))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(SchemaStatus.PUBLISHED.getCode()))
                .verifyComplete();
        verify(schemaJsonValidator).validatePageSchema("{\"form\":[],\"columns\":[]}");
    }

    @Test
    @DisplayName("publish 影响行数为 0 应报冲突")
    void publish_rowsZeroConflict() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode());
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(0));

        runInTenant(service.publish(10L))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("publish schema 非法应拒绝")
    void publish_invalidSchema() {
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, TENANT, 0)));
        doThrow(new SchemaValidationException("columns", "必填数组字段缺失"))
                .when(schemaJsonValidator)
                .validatePageSchema(anyString());

        runInTenant(service.publish(10L))
                .expectErrorMatches(
                        e -> e instanceof BusinessException && e.getMessage().contains("schema 校验失败[columns]"))
                .verify();
        verify(pageSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("unpublish 成功回退为草稿")
    void unpublish_success() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode());
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.unpublish(10L))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(SchemaStatus.DRAFT.getCode()))
                .verifyComplete();
    }

    @Test
    @DisplayName("unpublish 影响行数为 0 应报冲突")
    void unpublish_rowsZeroConflict() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode());
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(0));

        runInTenant(service.unpublish(10L))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("publishedList 应返回当前租户 ACTIVE 快照摘要")
    void publishedList_readsActiveSnapshots() {
        com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity release =
                com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity.builder()
                        .tenantId(TENANT)
                        .schemaType("PAGE")
                        .schemaCode("customer-page")
                        .releaseVersion(1)
                        .schemaJson("{\"form\":[],\"columns\":[]}")
                        .metaJson("{}")
                        .status("ACTIVE")
                        .build();
        when(lowCodeReleaseService.listActive(TENANT, com.apex.scaffold.domain.model.lowcode.SchemaType.PAGE))
                .thenReturn(Mono.just(List.of(release)));

        runInTenant(service.publishedList())
                .assertNext(list -> {
                    assertThat(list).hasSize(1);
                    assertThat(list.get(0).getCode()).isEqualTo("customer-page");
                    assertThat(list.get(0).getReleaseVersion()).isEqualTo(1);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("validate 应返回表单引用与权限码不存在错误")
    void validate_reportsReferenceAndPermissionErrors() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode());
        existing.setRoutePath("/lowcode/customer-page");
        existing.setPerms("bad:perm");
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(schemaJsonValidator.extractFormCode(anyString())).thenReturn("missing-form");
        when(lowCodeReleaseService.findActive(
                        TENANT, com.apex.scaffold.domain.model.lowcode.SchemaType.FORM, "missing-form"))
                .thenReturn(Mono.just(java.util.Optional.empty()));
        when(governanceRepository.permissionExists("bad:perm")).thenReturn(Mono.just(false));

        runInTenant(service.validate(10L))
                .assertNext(result -> {
                    assertThat(result.getValid()).isFalse();
                    assertThat(result.getErrors()).extracting(e -> e.getPath()).contains("formCode", "perms");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("publish 空 perms 应自动登记页面专属权限并写回工作副本")
    void publish_autoProvisionsPagePermission() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode());
        existing.setPerms(null);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.publish(10L))
                .assertNext(dto -> assertThat(dto.getReleaseVersion()).isEqualTo(1))
                .verifyComplete();
        assertThat(existing.getPerms()).isEqualTo("lowcode:page:customer-page:view");
        verify(governanceRepository).ensurePermission(eq("lowcode:page:customer-page:view"), anyString(), anyString());
    }

    @Test
    @DisplayName("publish 登记菜单应幂等写入 sys_menu 并回写 menuId")
    void publish_registersMenuWhenEnabled() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode());
        existing.setPerms("lowcode:page:read,lowcode:page:update");
        existing.setIcon("User");
        existing.setMenuEnabled(1);
        existing.setMenuParentId(0L);
        existing.setMenuSort(6);
        existing.setMenuVisible(1);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));
        when(governanceRepository.ensureMenu(null, 0L, "客户管理", "/lowcode/customer", "lowcode:page:read", "User", 6, 1))
                .thenReturn(Mono.just(888L));

        runInTenant(service.publish(10L))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(SchemaStatus.PUBLISHED.getCode()))
                .verifyComplete();
        assertThat(existing.getMenuId()).isEqualTo(888L);
        verify(governanceRepository)
                .ensureMenu(null, 0L, "客户管理", "/lowcode/customer", "lowcode:page:read", "User", 6, 1);
    }

    @Test
    @DisplayName("unpublish 应停用已关联菜单")
    void unpublish_disablesMenu() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode());
        existing.setMenuId(888L);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(pageSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));
        when(governanceRepository.disableMenu(888L)).thenReturn(Mono.empty());

        runInTenant(service.unpublish(10L))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(SchemaStatus.DRAFT.getCode()))
                .verifyComplete();
        verify(governanceRepository).disableMenu(888L);
    }

    @Test
    @DisplayName("validate 登记菜单父级无效应返回 menuParentId 错误")
    void validate_reportsInvalidMenuParent() {
        PageSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode());
        existing.setMenuEnabled(1);
        existing.setMenuParentId(999L);
        when(pageSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(governanceRepository.menuParentValid(999L)).thenReturn(Mono.just(false));

        runInTenant(service.validate(10L))
                .assertNext(result -> {
                    assertThat(result.getValid()).isFalse();
                    assertThat(result.getErrors()).extracting(e -> e.getPath()).contains("menuParentId");
                })
                .verifyComplete();
    }
}
