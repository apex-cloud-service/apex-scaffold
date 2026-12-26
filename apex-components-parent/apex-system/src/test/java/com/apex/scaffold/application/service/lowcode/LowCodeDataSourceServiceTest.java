package com.apex.scaffold.application.service.lowcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.assembler.lowcode.LowCodeDataSourceAssembler;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceRequest;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.LowCodeDataSourceRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * 低代码数据源注册应用服务单元测试。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("LowCodeDataSourceService 单元测试")
class LowCodeDataSourceServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private LowCodeDataSourceRepository repository;

    @Mock
    private LowCodeDataSourceAssembler assembler;

    @Mock
    private TenantGuard tenantGuard;

    @Mock
    private com.apex.scaffold.application.service.PermissionService permissionService;

    @Mock
    private LowCodeDataSourceProxyClient proxyClient;

    @Mock
    private LowCodeMetrics lowCodeMetrics;

    private LowCodeDataSourceService service;

    /**
     * 初始化待测服务与真实校验器。
     */
    @BeforeEach
    void setUp() {
        var properties = new com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceProperties();
        properties.setAllowedPrefixes(List.of("/admin-api/v1/customers"));
        SchemaJsonValidator validator = new SchemaJsonValidator(new ObjectMapper(), properties);
        service = new LowCodeDataSourceService(
                repository,
                assembler,
                validator,
                tenantGuard,
                new ObjectMapper(),
                permissionService,
                proxyClient,
                lowCodeMetrics);
        lenient().when(tenantGuard.assertActive()).thenReturn(Mono.empty());
    }

    /**
     * 构造合法创建请求。
     *
     * @return 创建请求
     */
    private LowCodeDataSourceRequest validRequest() {
        LowCodeDataSourceRequest request = new LowCodeDataSourceRequest();
        request.setCode("customer_api");
        request.setName("客户接口");
        request.setBaseUrl("/admin-api/v1/customers");
        request.setOperationsJson(
                "{\"remove\":{\"url\":\"/admin-api/v1/customers/{id}\",\"method\":\"DELETE\",\"permission\":\"customer:delete\"}}");
        return request;
    }

    @Test
    @DisplayName("创建合法数据源草稿成功")
    void createValid_shouldReturnDraft() {
        LowCodeDataSourceRequest request = validRequest();
        LowCodeDataSourceEntity entity = new LowCodeDataSourceEntity();
        LowCodeDataSourceDTO dto = LowCodeDataSourceDTO.builder()
                .id(1L)
                .code("customer_api")
                .status(0)
                .build();
        when(assembler.toEntity(request)).thenReturn(entity);
        when(repository.findByCode("customer_api")).thenReturn(Mono.empty());
        when(repository.insert(any())).thenReturn(Mono.just(1));
        when(assembler.toDTO(entity)).thenReturn(dto);

        StepVerifier.create(service.create(request).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(result -> {
                    assertThat(result.getCode()).isEqualTo("customer_api");
                    assertThat(entity.getTenantId()).isEqualTo(TENANT);
                    assertThat(entity.getStatus()).isEqualTo(SchemaStatus.DRAFT.getCode());
                })
                .verifyComplete();
        verify(repository).insert(entity);
    }

    @Test
    @DisplayName("写操作未声明 permission 时拒绝保存")
    void createWriteOperationWithoutPermission_shouldReject() {
        LowCodeDataSourceRequest request = validRequest();
        request.setOperationsJson("{\"remove\":{\"url\":\"/admin-api/v1/customers/{id}\",\"method\":\"DELETE\"}}");
        StepVerifier.create(service.create(request).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> {
                    assertThat(error).isInstanceOf(BusinessException.class);
                    assertThat(error.getMessage()).contains("permission");
                })
                .verify();
    }

    @Test
    @DisplayName("命中禁止前缀的数据源地址应被拒绝")
    void createForbiddenPrefix_shouldReject() {
        LowCodeDataSourceRequest request = validRequest();
        request.setBaseUrl("/internal/secret");
        StepVerifier.create(service.create(request).contextWrite(TenantContext.withTenant(TENANT)))
                .expectError(BusinessException.class)
                .verify();
    }

    @Test
    @DisplayName("编码重复时拒绝创建")
    void createDuplicateCode_shouldReject() {
        LowCodeDataSourceRequest request = validRequest();
        LowCodeDataSourceEntity existing = new LowCodeDataSourceEntity();
        existing.setId(9L);
        existing.setCode("customer_api");
        when(repository.findByCode("customer_api")).thenReturn(Mono.just(existing));

        StepVerifier.create(service.create(request).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> assertThat(error.getMessage()).contains("数据源编码已存在"))
                .verify();
    }

    @Test
    @DisplayName("发布数据源后状态置为已发布")
    void publish_shouldSetPublished() {
        LowCodeDataSourceEntity entity = new LowCodeDataSourceEntity();
        entity.setId(1L);
        entity.setTenantId(TENANT);
        entity.setBaseUrl("/admin-api/v1/customers");
        entity.setOperationsJson("{}");
        entity.setStatus(SchemaStatus.DRAFT.getCode());
        when(repository.findById(1L)).thenReturn(Mono.just(entity));
        when(repository.updateById(entity)).thenReturn(Mono.just(1));
        when(assembler.toDTO(entity))
                .thenReturn(LowCodeDataSourceDTO.builder().id(1L).status(1).build());

        StepVerifier.create(service.publish(1L).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(1))
                .verifyComplete();
        assertThat(entity.getStatus()).isEqualTo(SchemaStatus.PUBLISHED.getCode());
    }

    @Test
    @DisplayName("按编码读取已发布数据源")
    void getPublishedByCode_shouldReturnPublished() {
        LowCodeDataSourceEntity entity = new LowCodeDataSourceEntity();
        entity.setId(1L);
        entity.setTenantId(TENANT);
        entity.setCode("customer_api");
        entity.setStatus(SchemaStatus.PUBLISHED.getCode());
        when(repository.findPublishedByCode(TENANT, "customer_api")).thenReturn(Mono.just(entity));
        when(assembler.toDTO(entity))
                .thenReturn(LowCodeDataSourceDTO.builder()
                        .code("customer_api")
                        .status(1)
                        .build());

        StepVerifier.create(service.getPublishedByCode("customer_api").contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(dto -> assertThat(dto.getCode()).isEqualTo("customer_api"))
                .verifyComplete();
    }
}
