package com.apex.scaffold.application.service.lowcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.assembler.lowcode.FormSchemaAssembler;
import com.apex.scaffold.application.dto.lowcode.FormSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.FormSchemaRequest;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.apex.scaffold.domain.model.lowcode.FormSchemaEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.FormSchemaRepository;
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
 * 低代码表单 Schema 应用服务单元测试。
 *
 * <p>覆盖 create/update/delete/findById/getByCode/list/publish/unpublish/publishedForms
 * 的成功路径与租户、编码、状态、校验失败分支。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FormSchemaService 单元测试")
class FormSchemaServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private FormSchemaRepository formSchemaRepository;

    @Mock
    private FormSchemaAssembler formSchemaAssembler;

    @Mock
    private SchemaJsonValidator schemaJsonValidator;

    @Mock
    private TenantGuard tenantGuard;

    @Mock
    private LowCodeReleaseService lowCodeReleaseService;

    @Mock
    private LowCodeMaterialService lowCodeMaterialService;

    @Mock
    private LowCodeMetrics lowCodeMetrics;

    private FormSchemaService service;

    @BeforeEach
    void setUp() {
        service = new FormSchemaService(
                formSchemaRepository,
                formSchemaAssembler,
                schemaJsonValidator,
                tenantGuard,
                lowCodeReleaseService,
                lowCodeMaterialService,
                lowCodeMetrics);
        lenient().when(tenantGuard.assertActive()).thenReturn(Mono.empty());
        lenient()
                .when(lowCodeMaterialService.findMissingPublishedKeys(any(), any()))
                .thenReturn(Mono.just(java.util.Set.of()));
        lenient()
                .when(lowCodeReleaseService.findActive(any(), any(), any()))
                .thenReturn(Mono.just(java.util.Optional.empty()));
        lenient().when(lowCodeReleaseService.listActive(any(), any())).thenReturn(Mono.just(List.of()));
        lenient()
                .when(lowCodeReleaseService.parseMeta(anyString()))
                .thenReturn(new com.apex.scaffold.domain.model.lowcode.SchemaReleaseMeta());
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
        lenient().when(formSchemaAssembler.toDTO(any())).thenAnswer(inv -> {
            FormSchemaEntity entity = inv.getArgument(0);
            FormSchemaDTO dto = new FormSchemaDTO();
            dto.setId(entity.getId());
            dto.setTenantId(entity.getTenantId());
            dto.setCode(entity.getCode());
            dto.setStatus(entity.getStatus());
            dto.setVersion(entity.getVersion());
            return dto;
        });
    }

    private static FormSchemaRequest request() {
        FormSchemaRequest req = new FormSchemaRequest();
        req.setCode("customer");
        req.setName("客户表单");
        req.setSchemaJson("{\"form\":[]}");
        return req;
    }

    private static FormSchemaEntity entity(Long id, String tenant, Integer status, Integer version) {
        FormSchemaEntity en = new FormSchemaEntity();
        en.setId(id);
        en.setTenantId(tenant);
        en.setCode("customer");
        en.setName("客户表单");
        en.setSchemaJson("{\"form\":[]}");
        en.setStatus(status);
        en.setVersion(version);
        return en;
    }

    private static <T> StepVerifier.FirstStep<T> runInTenant(Mono<T> mono) {
        return StepVerifier.create(mono.contextWrite(TenantContext.withTenant(TENANT)));
    }

    @Test
    @DisplayName("create 成功应写入草稿状态与初始版本 0")
    void create_success() {
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.empty());
        when(formSchemaAssembler.toEntity(any())).thenReturn(entity(null, null, null, null));
        when(formSchemaRepository.insert(any())).thenReturn(Mono.just(1));

        runInTenant(service.create(request()))
                .assertNext(dto -> {
                    assertThat(dto.getTenantId()).isEqualTo(TENANT);
                    assertThat(dto.getStatus()).isEqualTo(SchemaStatus.DRAFT.getCode());
                    assertThat(dto.getVersion()).isZero();
                })
                .verifyComplete();
        verify(formSchemaRepository).insert(any(FormSchemaEntity.class));
    }

    @Test
    @DisplayName("create 编码已存在应报错")
    void create_duplicateCode() {
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.just(entity(1L, TENANT, 0, 0)));

        runInTenant(service.create(request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "表单编码已存在".equals(e.getMessage()))
                .verify();
        verify(formSchemaRepository, never()).insert(any());
    }

    @Test
    @DisplayName("create schema 非法应映射为参数错误")
    void create_invalidSchema() {
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.empty());
        doThrow(new SchemaValidationException("form[0].label", "必填字符串字段缺失或为空"))
                .when(schemaJsonValidator)
                .validateFormSchema(anyString());

        runInTenant(service.create(request()))
                .expectErrorMatches(
                        e -> e instanceof BusinessException && e.getMessage().contains("schema 校验失败[form[0].label]"))
                .verify();
        verify(formSchemaRepository, never()).insert(any());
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
        FormSchemaEntity existing = entity(10L, TENANT, 0, 0);
        existing.setLockVersion(0);
        FormSchemaRequest req = request();
        req.setVersion(0);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.just(existing));
        when(formSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.update(10L, req))
                .assertNext(dto -> assertThat(dto.getId()).isEqualTo(10L))
                .verifyComplete();
        verify(formSchemaAssembler).updateEntity(any(), eq(existing));
        verify(formSchemaRepository).updateById(existing);
    }

    @Test
    @DisplayName("update 已发布允许编辑工作副本")
    void update_publishedAllowedAsWorkingCopy() {
        FormSchemaEntity existing = entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode(), 1);
        existing.setLockVersion(0);
        FormSchemaRequest req = request();
        req.setVersion(0);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.just(existing));
        when(formSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.update(10L, req))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(SchemaStatus.PUBLISHED.getCode()))
                .verifyComplete();
        verify(formSchemaRepository).updateById(existing);
    }

    @Test
    @DisplayName("update 缺少乐观锁版本号应报错")
    void update_missingVersion() {
        FormSchemaEntity existing = entity(10L, TENANT, 0, 0);
        existing.setLockVersion(0);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));

        runInTenant(service.update(10L, request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "乐观锁版本号不能为空".equals(e.getMessage()))
                .verify();
        verify(formSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("update 乐观锁版本号不一致应报错")
    void update_versionMismatch() {
        FormSchemaEntity existing = entity(10L, TENANT, 0, 0);
        existing.setLockVersion(2);
        FormSchemaRequest req = request();
        req.setVersion(1);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));

        runInTenant(service.update(10L, req))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
        verify(formSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("update 影响行数为 0 应报冲突")
    void update_rowsZeroConflict() {
        FormSchemaEntity existing = entity(10L, TENANT, 0, 0);
        existing.setLockVersion(0);
        FormSchemaRequest req = request();
        req.setVersion(0);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.just(existing));
        when(formSchemaRepository.updateById(existing)).thenReturn(Mono.just(0));

        runInTenant(service.update(10L, req))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("update 表单不存在应返回 NOT_FOUND")
    void update_notFound() {
        when(formSchemaRepository.findById(99L)).thenReturn(Mono.empty());

        runInTenant(service.update(99L, request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "表单不存在".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("update 跨租户应返回 FORBIDDEN")
    void update_crossTenant() {
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, "tenant-b", 0, 0)));

        runInTenant(service.update(10L, request()))
                .expectErrorMatches(e -> e instanceof BusinessException && "无权访问其他租户的数据".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("update 编码被其他记录占用应报错")
    void update_duplicateCode() {
        FormSchemaEntity existing = entity(10L, TENANT, 0, 0);
        existing.setLockVersion(0);
        FormSchemaRequest req = request();
        req.setVersion(0);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.just(entity(20L, TENANT, 0, 0)));

        runInTenant(service.update(10L, req))
                .expectErrorMatches(e -> e instanceof BusinessException && "表单编码已存在".equals(e.getMessage()))
                .verify();
        verify(formSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("delete 草稿成功返回 true")
    void delete_success() {
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, TENANT, 0, 0)));
        when(formSchemaRepository.deleteById(10L)).thenReturn(Mono.just(1));

        runInTenant(service.delete(10L)).expectNext(true).verifyComplete();
        verify(formSchemaRepository).deleteById(10L);
    }

    @Test
    @DisplayName("delete 已发布应拒绝")
    void delete_publishedRejected() {
        when(formSchemaRepository.findById(10L))
                .thenReturn(Mono.just(entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode(), 1)));

        runInTenant(service.delete(10L))
                .expectErrorMatches(e -> e instanceof BusinessException && "表单已发布，请先下线".equals(e.getMessage()))
                .verify();
        verify(formSchemaRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("delete 不存在应返回 NOT_FOUND")
    void delete_notFound() {
        when(formSchemaRepository.findById(99L)).thenReturn(Mono.empty());

        runInTenant(service.delete(99L))
                .expectErrorMatches(e -> e instanceof BusinessException && "表单不存在".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("findById 成功与跨租户")
    void findById_cases() {
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, TENANT, 0, 0)));
        runInTenant(service.findById(10L)).expectNextCount(1).verifyComplete();

        when(formSchemaRepository.findById(11L)).thenReturn(Mono.just(entity(11L, "tenant-b", 0, 0)));
        runInTenant(service.findById(11L))
                .expectErrorMatches(e -> e instanceof BusinessException && "无权访问其他租户的数据".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("getByCode 空编码、无 ACTIVE 快照与成功")
    void getByCode_cases() {
        runInTenant(service.getByCode(" "))
                .expectErrorMatches(e -> e instanceof BusinessException && "表单编码不能为空".equals(e.getMessage()))
                .verify();

        when(lowCodeReleaseService.findActive(TENANT, com.apex.scaffold.domain.model.lowcode.SchemaType.FORM, "draft"))
                .thenReturn(Mono.just(java.util.Optional.empty()));
        runInTenant(service.getByCode("draft"))
                .expectErrorMatches(e -> e instanceof BusinessException && "表单不存在".equals(e.getMessage()))
                .verify();

        com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity release =
                com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity.builder()
                        .tenantId(TENANT)
                        .schemaType("FORM")
                        .schemaCode("customer")
                        .releaseVersion(1)
                        .schemaJson("{\"form\":[]}")
                        .metaJson("{}")
                        .status("ACTIVE")
                        .build();
        when(lowCodeReleaseService.findActive(
                        TENANT, com.apex.scaffold.domain.model.lowcode.SchemaType.FORM, "customer"))
                .thenReturn(Mono.just(java.util.Optional.of(release)));
        runInTenant(service.getByCode("customer"))
                .assertNext(dto -> assertThat(dto.getReleaseVersion()).isEqualTo(1))
                .verifyComplete();
    }

    @Test
    @DisplayName("list 分页参数非正数应同步抛出参数错误")
    void list_invalidPage() {
        assertThatThrownBy(() -> service.list(null, null, 0, 10))
                .isInstanceOf(BusinessException.class)
                .hasMessage("分页参数必须为正数");
        assertThatThrownBy(() -> service.list(null, null, 1, 0))
                .isInstanceOf(BusinessException.class)
                .hasMessage("分页参数必须为正数");
    }

    @Test
    @DisplayName("list 应将当前租户条件下推到仓储并直接返回分页总数")
    void list_pushesTenantToRepository() {
        FormSchemaEntity mine = entity(1L, TENANT, 0, 0);
        when(formSchemaRepository.search(eq(TENANT), eq("k"), eq(0), anyInt(), anyInt()))
                .thenReturn(Mono.just(PageResponse.of(List.of(mine), 1L, 1, 10)));

        runInTenant(service.list("k", 0, 1, 10))
                .assertNext(page -> {
                    assertThat(page.getTotal()).isEqualTo(1L);
                    assertThat(page.getRecords()).hasSize(1);
                    assertThat(page.getRecords().get(0).getId()).isEqualTo(1L);
                })
                .verifyComplete();
        verify(formSchemaRepository).search(TENANT, "k", 0, 1, 10);
    }

    @Test
    @DisplayName("list 全部属于当前租户时应保留分页总数")
    void list_keepsTotalWhenAllOwn() {
        FormSchemaEntity mine = entity(1L, TENANT, 0, 0);
        when(formSchemaRepository.search(eq(TENANT), eq(null), eq(null), anyInt(), anyInt()))
                .thenReturn(Mono.just(PageResponse.of(List.of(mine), 30L, 1, 10)));

        runInTenant(service.list(null, null, 1, 10))
                .assertNext(page -> {
                    assertThat(page.getTotal()).isEqualTo(30L);
                    assertThat(page.getRecords()).hasSize(1);
                })
                .verifyComplete();
        verify(formSchemaRepository).search(TENANT, null, null, 1, 10);
    }

    @Test
    @DisplayName("publish 成功应置为已发布并递增版本")
    void publish_success() {
        FormSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode(), 0);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.publish(10L))
                .assertNext(dto -> {
                    assertThat(dto.getStatus()).isEqualTo(SchemaStatus.PUBLISHED.getCode());
                    assertThat(dto.getVersion()).isEqualTo(1);
                })
                .verifyComplete();
        verify(schemaJsonValidator).validateFormSchema("{\"form\":[]}");
    }

    @Test
    @DisplayName("publish 影响行数为 0 应报冲突")
    void publish_rowsZeroConflict() {
        FormSchemaEntity existing = entity(10L, TENANT, SchemaStatus.DRAFT.getCode(), 0);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.updateById(existing)).thenReturn(Mono.just(0));

        runInTenant(service.publish(10L))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("publish schema 非法应拒绝")
    void publish_invalidSchema() {
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(entity(10L, TENANT, 0, 0)));
        doThrow(new SchemaValidationException("form", "必须为数组"))
                .when(schemaJsonValidator)
                .validateFormSchema(anyString());

        runInTenant(service.publish(10L))
                .expectErrorMatches(
                        e -> e instanceof BusinessException && e.getMessage().contains("schema 校验失败[form]"))
                .verify();
        verify(formSchemaRepository, never()).updateById(any());
    }

    @Test
    @DisplayName("unpublish 成功回退为草稿且版本不变")
    void unpublish_success() {
        FormSchemaEntity existing = entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode(), 3);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.updateById(existing)).thenReturn(Mono.just(1));

        runInTenant(service.unpublish(10L))
                .assertNext(dto -> {
                    assertThat(dto.getStatus()).isEqualTo(SchemaStatus.DRAFT.getCode());
                    assertThat(dto.getVersion()).isEqualTo(3);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("unpublish 影响行数为 0 应报冲突")
    void unpublish_rowsZeroConflict() {
        FormSchemaEntity existing = entity(10L, TENANT, SchemaStatus.PUBLISHED.getCode(), 3);
        when(formSchemaRepository.findById(10L)).thenReturn(Mono.just(existing));
        when(formSchemaRepository.updateById(existing)).thenReturn(Mono.just(0));

        runInTenant(service.unpublish(10L))
                .expectErrorMatches(e -> e instanceof BusinessException && "数据已被更新，请刷新后重试".equals(e.getMessage()))
                .verify();
    }

    @Test
    @DisplayName("publishedForms 应返回当前租户 ACTIVE 快照")
    void publishedForms_readsActiveSnapshots() {
        com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity release =
                com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity.builder()
                        .tenantId(TENANT)
                        .schemaType("FORM")
                        .schemaCode("customer")
                        .releaseVersion(1)
                        .schemaJson("{\"form\":[]}")
                        .metaJson("{}")
                        .status("ACTIVE")
                        .build();
        when(lowCodeReleaseService.listActive(TENANT, com.apex.scaffold.domain.model.lowcode.SchemaType.FORM))
                .thenReturn(Mono.just(List.of(release)));

        runInTenant(service.publishedForms())
                .assertNext(list -> {
                    assertThat(list).hasSize(1);
                    assertThat(list.get(0).getCode()).isEqualTo("customer");
                    assertThat(list.get(0).getReleaseVersion()).isEqualTo(1);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("validateSchema 校验通过不应调用异常分支")
    void create_validatorCalled() {
        doNothing().when(schemaJsonValidator).validateFormSchema(anyString());
        when(formSchemaRepository.findByCode("customer")).thenReturn(Mono.empty());
        when(formSchemaAssembler.toEntity(any())).thenReturn(entity(null, null, null, null));
        when(formSchemaRepository.insert(any())).thenReturn(Mono.just(1));

        runInTenant(service.create(request())).expectNextCount(1).verifyComplete();
        verify(schemaJsonValidator).validateFormSchema("{\"form\":[]}");
    }
}
