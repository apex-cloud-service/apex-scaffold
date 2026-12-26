package com.apex.scaffold.application.service.lowcode;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.assembler.lowcode.LowCodeDataSourceAssembler;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataSourceProxyRequest;
import com.apex.scaffold.application.service.PermissionService;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataSourceProperties;
import com.apex.scaffold.domain.model.lowcode.SchemaJsonValidator;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.LowCodeDataSourceRepository;
import com.apex.scaffold.interfaces.security.AuthenticatedUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 低代码数据源服务端代理测试。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("LowCodeDataSourceService 代理测试")
class LowCodeDataSourceServiceProxyTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private LowCodeDataSourceRepository repository;

    @Mock
    private LowCodeDataSourceAssembler assembler;

    @Mock
    private TenantGuard tenantGuard;

    @Mock
    private PermissionService permissionService;

    @Mock
    private LowCodeDataSourceProxyClient proxyClient;

    @Mock
    private LowCodeMetrics metrics;

    private LowCodeDataSourceService service;

    @BeforeEach
    void setUp() {
        LowCodeDataSourceProperties properties = new LowCodeDataSourceProperties();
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
                metrics);
        lenient().when(tenantGuard.assertActive()).thenReturn(Mono.empty());
    }

    @Test
    @DisplayName("已发布数据源按操作配置代理并解包 Result.data")
    void proxiesAndUnwrapsResult() {
        when(repository.findPublishedByCode(TENANT, "customer_api")).thenReturn(Mono.just(published()));
        when(proxyClient.execute(eq("GET"), eq("/admin-api/v1/customers/9"), any(), any(), eq("Bearer t")))
                .thenReturn(Mono.just(new ObjectMapper()
                        .createObjectNode()
                        .put("code", 0)
                        .set("data", new ObjectMapper().createObjectNode().put("id", 9))));
        LowCodeDataSourceProxyRequest request = new LowCodeDataSourceProxyRequest();
        request.setPathParams(Map.of("id", "9"));
        request.setQueryParams(Map.of("page", 1));

        StepVerifier.create(service.proxy("customer_api", "get", request, "Bearer t", 1L)
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(node -> org.assertj.core.api.Assertions.assertThat(
                                node.path("id").asInt())
                        .isEqualTo(9))
                .verifyComplete();
        verify(metrics).recordProxy("success");
    }

    @Test
    @DisplayName("操作声明 permission 且用户无权限时拒绝")
    void rejectsWhenPermissionDenied() {
        when(repository.findPublishedByCode(TENANT, "customer_api")).thenReturn(Mono.just(published()));
        when(permissionService.hasPermission(1L, "lowcode:data:create")).thenReturn(Mono.just(false));
        LowCodeDataSourceProxyRequest request = new LowCodeDataSourceProxyRequest();

        StepVerifier.create(service.proxy("customer_api", "create", request, "Bearer t", 1L)
                        .contextWrite(TenantContext.withTenant(TENANT))
                        .contextWrite(ReactiveSecurityContextHolder.withSecurityContext(
                                Mono.just(new SecurityContextImpl(new UsernamePasswordAuthenticationToken(
                                        new AuthenticatedUser(1L, "u1", TENANT), "t", List.of()))))))
                .expectErrorSatisfies(error -> org.assertj.core.api.Assertions.assertThat(error)
                        .isInstanceOf(BusinessException.class)
                        .hasMessageContaining("缺少数据源操作权限"))
                .verify();
    }

    @Test
    @DisplayName("未配置操作被拒绝")
    void rejectsUnknownOperation() {
        when(repository.findPublishedByCode(TENANT, "customer_api")).thenReturn(Mono.just(published()));
        StepVerifier.create(
                        service.proxy("customer_api", "missing", new LowCodeDataSourceProxyRequest(), "Bearer t", 1L)
                                .contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> org.assertj.core.api.Assertions.assertThat(error)
                        .isInstanceOf(BusinessException.class)
                        .hasMessageContaining("未配置操作"))
                .verify();
    }

    @Test
    @DisplayName("缺少路径占位参数被拒绝")
    void rejectsMissingPathParam() {
        when(repository.findPublishedByCode(TENANT, "customer_api")).thenReturn(Mono.just(published()));
        StepVerifier.create(service.proxy("customer_api", "get", new LowCodeDataSourceProxyRequest(), "Bearer t", 1L)
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> org.assertj.core.api.Assertions.assertThat(error)
                        .isInstanceOf(BusinessException.class)
                        .hasMessageContaining("缺少路径参数"))
                .verify();
    }

    @Test
    @DisplayName("未发布数据源按编码查询返回空")
    void rejectsUnpublishedDataSource() {
        when(repository.findPublishedByCode(TENANT, "customer_api")).thenReturn(Mono.empty());
        StepVerifier.create(service.proxy("customer_api", "get", new LowCodeDataSourceProxyRequest(), "Bearer t", 1L)
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> org.assertj.core.api.Assertions.assertThat(error)
                        .isInstanceOf(BusinessException.class)
                        .hasMessageContaining("不存在或未发布"))
                .verify();
    }

    private LowCodeDataSourceEntity published() {
        LowCodeDataSourceEntity entity = new LowCodeDataSourceEntity();
        entity.setId(1L);
        entity.setTenantId(TENANT);
        entity.setCode("customer_api");
        entity.setName("客户接口");
        entity.setBaseUrl("/admin-api/v1/customers");
        entity.setOperationsJson(
                "{\"get\":{\"method\":\"GET\",\"url\":\"/admin-api/v1/customers/{id}\"},"
                        + "\"create\":{\"method\":\"POST\",\"url\":\"/admin-api/v1/customers\",\"permission\":\"lowcode:data:create\"}}");
        entity.setStatus(SchemaStatus.PUBLISHED.getCode());
        return entity;
    }
}
