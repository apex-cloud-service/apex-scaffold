package com.apex.scaffold.interfaces.handler;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.service.PermissionService;
import com.apex.scaffold.application.service.TenantApplicationService;
import com.apex.scaffold.application.service.TenantPackageService;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.contract.dto.internal.TenantStatusSnapshotDTO;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.reactive.function.server.ServerRequest;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 内部契约 Handler fail-closed 回归测试（BE-124 W2）。
 *
 * <p>锁定身份/租户/权限内部入口的拒绝语义：非法参数 400 且不触达服务、缺少可信租户
 * 上下文 500 且不做权限判断、租户缺失或未订阅套餐以保守快照表达（exists=false、
 * unbounded=false、features 为空），不得因入口收敛放宽任何判断。
 *
 * @author Apex Team
 * @since 1.3.1
 */
@DisplayName("内部契约 Handler fail-closed 回归")
@ExtendWith(MockitoExtension.class)
class InternalFailClosedHandlerTest {

    @Mock
    private TenantApplicationService tenantApplicationService;

    @Mock
    private TenantPackageService tenantPackageService;

    @Mock
    private PermissionService permissionService;

    private InternalTenantHandler tenantHandler;
    private InternalPermissionHandler permissionHandler;

    @BeforeEach
    void setUp() {
        tenantHandler = new InternalTenantHandler(tenantApplicationService, tenantPackageService);
        permissionHandler = new InternalPermissionHandler(permissionService);
    }

    private ServerRequest tenantRequest(String code) {
        ServerRequest request = mock(ServerRequest.class);
        when(request.pathVariable("code")).thenReturn(code);
        return request;
    }

    private ServerRequest permissionRequest(String userId, String permissionCode) {
        ServerRequest request = mock(ServerRequest.class);
        when(request.queryParam("userId")).thenReturn(Optional.ofNullable(userId));
        when(request.queryParam("permissionCode")).thenReturn(Optional.ofNullable(permissionCode));
        return request;
    }

    @Test
    @DisplayName("租户编码缺失/超长直接 400 且不调用下游服务")
    void tenantCodeInvalidRejected() {
        for (String code : new String[] {"", "a".repeat(65)}) {
            StepVerifier.create(tenantHandler.getStatus(tenantRequest(code)))
                    .expectNextMatches(response -> response.statusCode().value() == 400)
                    .verifyComplete();
            StepVerifier.create(tenantHandler.getCapabilities(tenantRequest(code)))
                    .expectNextMatches(response -> response.statusCode().value() == 400)
                    .verifyComplete();
        }
        verifyNoInteractions(tenantApplicationService, tenantPackageService);
    }

    @Test
    @DisplayName("未知租户保守返回 exists=false；未订阅套餐返回 unbounded=false 与空 features")
    void unknownTenantReturnsConservativeSnapshots() {
        when(tenantApplicationService.getTenantStatusByCode("ghost"))
                .thenReturn(Mono.just(
                        TenantStatusSnapshotDTO.builder().exists(false).build()));
        when(tenantPackageService.getTenantCapabilities("ghost"))
                .thenReturn(Mono.just(new TenantPackageService.CapabilitySnapshot("ghost", false, false, Set.of())));

        StepVerifier.create(tenantHandler.getStatus(tenantRequest("ghost")))
                .expectNextMatches(response -> response.statusCode().value() == 200)
                .verifyComplete();
        StepVerifier.create(tenantHandler.getCapabilities(tenantRequest("ghost")))
                .expectNextMatches(response -> response.statusCode().value() == 200)
                .verifyComplete();
        verify(tenantApplicationService).getTenantStatusByCode("ghost");
        verify(tenantPackageService).getTenantCapabilities("ghost");
    }

    @Test
    @DisplayName("权限内部校验缺少可信租户上下文时 500 且不执行权限查询")
    void permissionCheckWithoutTenantFailsClosed() {
        ServerRequest request = permissionRequest("1", "system:user:list");

        StepVerifier.create(permissionHandler.check(request))
                .expectNextMatches(response -> response.statusCode().value() == 500)
                .verifyComplete();
        verifyNoInteractions(permissionService);
    }

    @Test
    @DisplayName("权限内部校验参数非法 400；有可信租户时委托权限服务")
    void permissionCheckValidatesAndDelegates() {
        StepVerifier.create(permissionHandler.check(permissionRequest("0", "system:user:list")))
                .expectNextMatches(response -> response.statusCode().value() == 400)
                .verifyComplete();

        when(permissionService.hasPermission(1L, "system:user:list")).thenReturn(Mono.just(true));
        StepVerifier.create(permissionHandler
                        .check(permissionRequest("1", "system:user:list"))
                        .contextWrite(TenantContext.withTenant("100")))
                .expectNextMatches(response -> response.statusCode().value() == 200)
                .verifyComplete();
        verify(permissionService).hasPermission(1L, "system:user:list");
    }

    @Test
    @DisplayName("租户查询内部异常收敛为 500，不返回空成功数据")
    void tenantStatusErrorReturns500() {
        when(tenantApplicationService.getTenantStatusByCode(anyString()))
                .thenReturn(Mono.error(new IllegalStateException("db down")));

        StepVerifier.create(tenantHandler.getStatus(tenantRequest("acme")))
                .expectNextMatches(response -> response.statusCode().value() == 500)
                .verifyComplete();
    }
}
