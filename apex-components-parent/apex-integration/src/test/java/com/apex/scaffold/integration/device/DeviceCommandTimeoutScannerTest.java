package com.apex.scaffold.integration.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.integration.device.application.DeviceCommandService;
import com.apex.scaffold.integration.device.application.DeviceCommandTimeoutScanner;
import com.apex.scaffold.integration.device.domain.DeviceCommand;
import com.apex.scaffold.integration.device.domain.repository.DeviceCommandRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 命令超时扫描的租户隔离测试（BE-093）。
 *
 * <p>验证：扫描不再在无租户上下文时直查 {@code iot_command}，而是先枚举存在待处理命令的租户，
 * 再逐个在**各自租户上下文**内执行查询与迁移；租户集合为空时本轮为空操作。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@DisplayName("命令超时扫描租户隔离")
class DeviceCommandTimeoutScannerTest {

    private DeviceCommand buildCommand(String tenantId, String commandId, LocalDateTime timeoutAt) {
        DeviceCommand command = new DeviceCommand();
        command.setTenantId(tenantId);
        command.setCommandId(commandId);
        command.setTimeoutAt(timeoutAt);
        return command;
    }

    @Test
    @DisplayName("逐租户扫描：每个租户在自己的上下文中执行 query 与 timeout")
    void shouldScanPerTenantWithTenantContext() {
        DeviceCommandRepository repository = mock(DeviceCommandRepository.class);
        DeviceCommandService service = mock(DeviceCommandService.class);

        LocalDateTime past = LocalDateTime.now().minusMinutes(5);
        when(repository.listTenantsWithPendingCommands()).thenReturn(Mono.just(List.of("tenant-a", "tenant-b")));

        List<String> observedTenants = new ArrayList<>();
        when(repository.findDueTimeout(any(Integer.class)))
                .thenAnswer(invocation -> Mono.deferContextual(ctx -> {
                            String tenant = ctx.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
                            observedTenants.add(tenant);
                            return Mono.just(buildCommand(tenant, "cmd-" + tenant, past));
                        })
                        .flux());
        when(service.timeout(any(DeviceCommand.class))).thenReturn(Mono.empty());

        DeviceCommandTimeoutScanner scanner = new DeviceCommandTimeoutScanner(repository, service, 200);

        StepVerifier.create(scanner.scanDueCommands()).expectNext(2L).verifyComplete();

        // 关键断言：每次查询都发生在**已装配的租户上下文**中，且按枚举出的租户逐个执行。
        assertThat(observedTenants).containsExactlyInAnyOrder("tenant-a", "tenant-b");
        verify(service, org.mockito.Mockito.times(2)).timeout(any(DeviceCommand.class));
    }

    @Test
    @DisplayName("逐租户扫描时 ThreadLocal 已装配（MyBatis 租户拦截器读的是它，非仅 Reactor Context）")
    void shouldInstallThreadLocalDuringTenantScan() {
        DeviceCommandRepository repository = mock(DeviceCommandRepository.class);
        DeviceCommandService service = mock(DeviceCommandService.class);

        LocalDateTime past = LocalDateTime.now().minusMinutes(5);
        when(repository.listTenantsWithPendingCommands()).thenReturn(Mono.just(List.of("tenant-a")));

        List<String> observedThreadLocal = new ArrayList<>();
        when(repository.findDueTimeout(any(Integer.class)))
                .thenAnswer(invocation -> Flux.defer(() -> {
                            // 关键：读 ThreadLocal 而非 Reactor Context，等价于租户行级拦截器的读法。
                            observedThreadLocal.add(
                                    TenantContext.currentTenantId().orElse(null));
                            return Flux.just(buildCommand("tenant-a", "cmd-1", past));
                        })
                        // 切到 jdbc 调度器执行，真实覆盖「跨线程仍能读到租户」这一路径，
                        // 即 onScheduleHook + withTenant 的协同（R5 指出的隐式依赖）。
                        .subscribeOn(com.apex.scaffold.common.scheduler.BlockingIoSchedulers.jdbc()));
        when(service.timeout(any(DeviceCommand.class))).thenReturn(Mono.empty());

        DeviceCommandTimeoutScanner scanner = new DeviceCommandTimeoutScanner(repository, service, 200);

        StepVerifier.create(scanner.scanDueCommands()).expectNext(1L).verifyComplete();

        assertThat(observedThreadLocal)
                .as("查询时 ThreadLocal 必须是该租户，否则拦截器会抛『租户上下文未装配』")
                .containsExactly("tenant-a");
        assertThat(TenantContext.currentTenantId()).as("扫描结束后必须清理，避免线程复用跨租户泄漏").isEmpty();
    }

    @Test
    @DisplayName("无待处理命令的租户时本轮为 0，且不触发查询")
    void shouldBeNoOpWhenNoTenantHasPendingCommands() {
        DeviceCommandRepository repository = mock(DeviceCommandRepository.class);
        DeviceCommandService service = mock(DeviceCommandService.class);
        when(repository.listTenantsWithPendingCommands()).thenReturn(Mono.just(List.of()));

        DeviceCommandTimeoutScanner scanner = new DeviceCommandTimeoutScanner(repository, service, 200);

        StepVerifier.create(scanner.scanDueCommands()).expectNext(0L).verifyComplete();

        verify(repository, never()).findDueTimeout(any(Integer.class));
        verify(service, never()).timeout(any(DeviceCommand.class));
    }

    @Test
    @DisplayName("超时时间未到的命令不计入本轮")
    void shouldIgnoreCommandsNotYetDue() {
        DeviceCommandRepository repository = mock(DeviceCommandRepository.class);
        DeviceCommandService service = mock(DeviceCommandService.class);

        when(repository.listTenantsWithPendingCommands()).thenReturn(Mono.just(List.of("tenant-a")));
        when(repository.findDueTimeout(any(Integer.class)))
                .thenReturn(Flux.just(buildCommand(
                        "tenant-a", "cmd-future", LocalDateTime.now().plusHours(1))));

        DeviceCommandTimeoutScanner scanner = new DeviceCommandTimeoutScanner(repository, service, 200);

        StepVerifier.create(scanner.scanDueCommands()).expectNext(0L).verifyComplete();

        verify(service, never()).timeout(any(DeviceCommand.class));
    }
}
