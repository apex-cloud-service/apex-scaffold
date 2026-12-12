package com.apex.scaffold.office.infrastructure.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.office.domain.approval.ApprovalProcess;
import com.apex.scaffold.office.domain.approval.ApprovalStatus;
import com.apex.scaffold.office.infrastructure.converter.ApprovalProcessConverter;
import com.apex.scaffold.office.infrastructure.mapper.ApprovalProcessMapper;
import com.apex.scaffold.office.infrastructure.po.ApprovalProcessPO;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

/**
 * 审批仓储可信租户编码作用域与 JDBC 线程清理回归。
 *
 * <p>审批流程表的历史数值租户列不再参与隔离：作用域只取 Reactor Context 中的租户编码，
 * 全部语句按 {@code tenant_code} 等值限定，新增与更新写入的租户编码必须与可信上下文一致。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class ApprovalProcessRepositoryImplTest {
    private static final String TENANT = "41";

    private final ApprovalProcessMapper mapper = mock(ApprovalProcessMapper.class);
    private final ApprovalProcessConverter converter = mock(ApprovalProcessConverter.class);
    private final ApprovalProcessRepositoryImpl repository =
            new ApprovalProcessRepositoryImpl(mapper, converter, mock(BlockingIoSchedulers.class));
    private final ApprovalProcess process =
            ApprovalProcess.builder().id(7L).tenantCode(TENANT).build();
    private ExecutorService executor;
    private Scheduler jdbc;
    private MockedStatic<BlockingIoSchedulers> schedulers;

    @BeforeEach
    void setUp() {
        TenantContext.clear();
        TenantContext.resetGlobalHooks();
        executor = Executors.newSingleThreadExecutor(runnable -> new Thread(runnable, "regression-jdbc"));
        jdbc = Schedulers.fromExecutorService(executor);
        schedulers = mockStatic(BlockingIoSchedulers.class);
        schedulers.when(BlockingIoSchedulers::jdbc).thenReturn(jdbc);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        schedulers.close();
        jdbc.dispose();
        executor.shutdownNow();
        TenantContext.initializeGlobalHooks();
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void rejectsMissingTenantBeforeMapperOrConverter(Operation operation) {
        StepVerifier.create(invoke(operation, process)).verifyErrorSatisfies(error -> assertForbidden(error));
        verifyNoInteractions(mapper, converter);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "bad code", "a.b", "tenant/code", "' OR 1=1--"})
    void rejectsMalformedTenantBeforeMapperOrConverter(String tenant) {
        StepVerifier.create(repository
                        .findByInitiator("user")
                        .contextWrite(context -> context.put(TenantContext.REACTOR_CONTEXT_KEY, tenant)))
                .verifyErrorSatisfies(error -> assertForbidden(error));
        verifyNoInteractions(mapper, converter);
    }

    @Test
    void rejectsOverlongAndNonTextTenantBeforeMapperOrConverter() {
        StepVerifier.create(repository
                        .findByInitiator("user")
                        .contextWrite(context -> context.put(TenantContext.REACTOR_CONTEXT_KEY, "a".repeat(65))))
                .verifyErrorSatisfies(error -> assertForbidden(error));
        StepVerifier.create(repository
                        .findByInitiator("user")
                        .contextWrite(context -> context.put(TenantContext.REACTOR_CONTEXT_KEY, 41L)))
                .verifyErrorSatisfies(error -> assertForbidden(error));
        verifyNoInteractions(mapper, converter);
    }

    @Test
    void ignoresCallerThreadLocalTenantWithoutReactorContext() {
        TenantContext.setTenantId(TENANT);
        try {
            StepVerifier.create(repository.findByInitiator("user"))
                    .verifyErrorSatisfies(error -> assertForbidden(error));
            verifyNoInteractions(mapper, converter);
        } finally {
            TenantContext.clear();
        }
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void installsTenantInsideEveryJdbcOperationAndClearsAfterSuccess(Operation operation) throws Exception {
        stubScopedMapper();
        StepVerifier.create(invoke(operation, process).contextWrite(TenantContext.withTenant(TENANT)))
                .expectNextCount(1)
                .verifyComplete();
        assertWorkerCleared();
    }

    @Test
    void clearsTenantAfterMapperFailureAndAllowsNextTenant() throws Exception {
        when(mapper.selectByProcessInstanceId("instance", "41")).thenAnswer(call -> {
            assertJdbcTenant("41");
            throw new IllegalStateException("mapper failed");
        });
        StepVerifier.create(repository.findByProcessInstanceId("instance").contextWrite(TenantContext.withTenant("41")))
                .expectErrorMessage("mapper failed")
                .verify();
        assertWorkerCleared();
        when(mapper.selectByInitiator("user", "42")).thenAnswer(call -> {
            assertJdbcTenant("42");
            return List.of();
        });
        StepVerifier.create(repository.findByInitiator("user").contextWrite(TenantContext.withTenant("42")))
                .assertNext(value -> assertThat(value).isEmpty())
                .verifyComplete();
        assertWorkerCleared();
    }

    @Test
    void restoresExistingWorkerTenantAfterSuccessAndFailureWithoutSchedulerHooks() throws Exception {
        TenantContext.resetGlobalHooks();
        try {
            executor.submit(() -> TenantContext.setTenantId("worker-before")).get(5, TimeUnit.SECONDS);
            when(mapper.selectByInitiator("user", "41")).thenAnswer(call -> {
                assertJdbcTenant("41");
                return List.of();
            });
            StepVerifier.create(repository.findByInitiator("user").contextWrite(TenantContext.withTenant("41")))
                    .expectNext(List.of())
                    .verifyComplete();
            assertThat(executor.submit(TenantContext::currentTenantId).get(5, TimeUnit.SECONDS))
                    .contains("worker-before");
            // 同一方法已有桩：用 doAnswer 覆盖，避免 when(mock.method()) 回放旧答案
            org.mockito.Mockito.doAnswer(call -> {
                        assertJdbcTenant("41");
                        throw new IllegalStateException("mapper failed");
                    })
                    .when(mapper)
                    .selectByInitiator("user", "41");
            StepVerifier.create(repository.findByInitiator("user").contextWrite(TenantContext.withTenant("41")))
                    .expectErrorMessage("mapper failed")
                    .verify();
            assertThat(executor.submit(TenantContext::currentTenantId).get(5, TimeUnit.SECONDS))
                    .contains("worker-before");
        } finally {
            executor.submit(TenantContext::clear).get(5, TimeUnit.SECONDS);
            TenantContext.initializeGlobalHooks();
        }
    }

    @Test
    void restoresTenantAfterConverterFailure() throws Exception {
        ApprovalProcessPO po = new ApprovalProcessPO();
        when(mapper.selectByProcessInstanceId("instance", "41")).thenAnswer(call -> {
            assertJdbcTenant("41");
            return po;
        });
        when(converter.toEntity(po)).thenAnswer(call -> {
            assertJdbcTenant("41");
            throw new IllegalArgumentException("conversion failed");
        });
        StepVerifier.create(repository.findByProcessInstanceId("instance").contextWrite(TenantContext.withTenant("41")))
                .expectErrorMessage("conversion failed")
                .verify();
        assertWorkerCleared();
    }

    @Test
    void reactorTenantTakesPrecedenceOverCallerThreadLocal() throws Exception {
        TenantContext.setTenantId("42");
        when(mapper.selectByInitiator("user", "41")).thenAnswer(call -> {
            assertJdbcTenant("41");
            return List.of();
        });
        StepVerifier.create(repository.findByInitiator("user").contextWrite(TenantContext.withTenant("41")))
                .expectNext(List.of())
                .verifyComplete();
        assertThat(TenantContext.currentTenantId()).contains("42");
        TenantContext.clear();
        assertWorkerCleared();
    }

    @ParameterizedTest
    @EnumSource(
            value = Operation.class,
            names = {"SAVE", "UPDATE"})
    void rejectsMismatchedExplicitTenantWithoutMapper(Operation operation) {
        ApprovalProcess other =
                ApprovalProcess.builder().id(7L).tenantCode("42").build();
        StepVerifier.create(invoke(operation, other).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> assertForbidden(error))
                .verify();
        verifyNoInteractions(mapper, converter);
    }

    @ParameterizedTest
    @EnumSource(
            value = Operation.class,
            names = {"SAVE", "UPDATE"})
    void rejectsNullExplicitTenantWithoutMapper(Operation operation) {
        ApprovalProcess other = ApprovalProcess.builder().id(7L).build();
        StepVerifier.create(invoke(operation, other).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> assertForbidden(error))
                .verify();
        verifyNoInteractions(mapper, converter);
    }

    @Test
    void saveBindsTrustedTenantCodeAndLeavesLegacyNumericColumnEmpty() {
        ApprovalProcessPO po = new ApprovalProcessPO();
        po.setId(7L);
        po.setTenantId(41L);
        when(converter.toPO(process)).thenReturn(po);
        when(converter.toEntity(po)).thenReturn(process);
        when(mapper.insert(po)).thenAnswer(call -> {
            assertJdbcTenant("41");
            return 1;
        });

        StepVerifier.create(repository.save(process).contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(process)
                .verifyComplete();

        assertThat(po.getTenantCode()).isEqualTo(TENANT);
        assertThat(po.getTenantId()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"default", "Acme_01", "tenant-x", "041"})
    void scopesEveryStatementByTheExactTenantCode(String tenant) {
        ApprovalProcessPO foreign = new ApprovalProcessPO();
        ApprovalProcessPO owned = new ApprovalProcessPO();
        when(mapper.selectByInitiator("user", tenant)).thenReturn(List.of(owned));
        org.mockito.Mockito.lenient()
                .when(mapper.selectByInitiator("user", "41"))
                .thenReturn(List.of(foreign));
        when(converter.toEntity(owned)).thenReturn(process);

        StepVerifier.create(repository.findByInitiator("user").contextWrite(TenantContext.withTenant(tenant)))
                .expectNext(List.of(process))
                .verifyComplete();

        verify(mapper, never()).selectByInitiator("user", "41");
    }

    @Test
    void updateIgnoresZeroRowsAsNotFoundInsteadOfReturningNullEntity() {
        ApprovalProcessPO po = new ApprovalProcessPO();
        po.setId(7L);
        po.setTenantCode(TENANT);
        when(converter.toPO(process)).thenReturn(po);
        // 记录已被并发删除：更新影响 0 行。
        when(mapper.update(any(ApprovalProcessPO.class), any(Wrapper.class))).thenReturn(0);

        StepVerifier.create(repository.update(process).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BusinessException.class)
                        .extracting(e -> ((BusinessException) e).getCode())
                        .isEqualTo(ResultCode.NOT_FOUND.getCode()))
                .verify();

        // 不再回读空对象。
        org.mockito.Mockito.verify(mapper, never()).selectOne(any(Wrapper.class));
    }

    @Test
    void pagedQueryPreservesTenantFiltersAndPagination() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new Configuration(), "approval-test"), ApprovalProcessPO.class);
        when(mapper.selectPage(any(Page.class), any(Wrapper.class))).thenAnswer(call -> {
            assertJdbcTenant("41");
            Page<ApprovalProcessPO> page = call.getArgument(0);
            assertThat(page.getCurrent()).isEqualTo(2);
            assertThat(page.getSize()).isEqualTo(10);
            LambdaQueryWrapper<ApprovalProcessPO> query = call.getArgument(1);
            assertThat(query.getSqlSegment()).contains("tenant_code", "platform", "status", "ORDER BY createdAt DESC");
            assertThat(query.getSqlSegment()).doesNotContain("tenant_id");
            assertThat(query.getParamNameValuePairs().values()).containsExactlyInAnyOrder("41", "FEISHU", "PENDING");
            return page.setRecords(List.of());
        });
        StepVerifier.create(repository
                        .findByConditions("FEISHU", ApprovalStatus.PENDING, 2, 10)
                        .contextWrite(TenantContext.withTenant(TENANT)))
                .expectNext(List.of())
                .verifyComplete();
    }

    private Mono<?> invoke(Operation operation, ApprovalProcess entity) {
        return switch (operation) {
            case SAVE -> repository.save(entity);
            case ID -> repository.findById(7L);
            case PLATFORM -> repository.findByPlatformAndInstanceId("FEISHU", "external");
            case INSTANCE -> repository.findByProcessInstanceId("instance");
            case PAGE -> repository.findByConditions(null, null, 1, 20);
            case COUNT -> repository.countByConditions(null, null);
            case INITIATOR -> repository.findByInitiator("user");
            case PENDING -> repository.findPendingByApprover("user");
            case COMPLETED -> repository.findCompletedByApprover("user");
            case UPDATE -> repository.update(entity);
            case DELETE -> repository.deleteById(7L);
        };
    }

    private void stubScopedMapper() {
        ApprovalProcessPO po = new ApprovalProcessPO();
        po.setId(7L);
        po.setTenantCode("41");
        org.mockito.Mockito.lenient().when(converter.toPO(process)).thenAnswer(call -> {
            assertJdbcTenant("41");
            return po;
        });
        org.mockito.Mockito.lenient().when(converter.toEntity(po)).thenAnswer(call -> {
            assertJdbcTenant("41");
            return process;
        });
        org.mockito.Mockito.lenient().when(mapper.insert(po)).thenAnswer(call -> {
            assertJdbcTenant("41");
            return 1;
        });
        org.mockito.Mockito.lenient().when(mapper.selectOne(any(Wrapper.class))).thenAnswer(call -> {
            assertJdbcTenant("41");
            assertIdScope(call.getArgument(0));
            return po;
        });
        org.mockito.Mockito.lenient()
                .when(mapper.selectByPlatformInstanceId("external", "41"))
                .thenAnswer(call -> {
                    assertJdbcTenant("41");
                    return po;
                });
        org.mockito.Mockito.lenient()
                .when(mapper.selectByProcessInstanceId("instance", "41"))
                .thenAnswer(call -> {
                    assertJdbcTenant("41");
                    return po;
                });
        org.mockito.Mockito.lenient()
                .when(mapper.selectPage(any(Page.class), any(Wrapper.class)))
                .thenAnswer(call -> {
                    assertJdbcTenant("41");
                    return new Page<ApprovalProcessPO>(1, 20).setRecords(List.of(po));
                });
        org.mockito.Mockito.lenient()
                .when(mapper.selectCount(any(Wrapper.class)))
                .thenAnswer(call -> {
                    assertJdbcTenant("41");
                    return 1L;
                });
        org.mockito.Mockito.lenient()
                .when(mapper.selectByInitiator("user", "41"))
                .thenAnswer(call -> {
                    assertJdbcTenant("41");
                    return List.of();
                });
        org.mockito.Mockito.lenient().when(mapper.selectPendingByTenant("41")).thenAnswer(call -> {
            assertJdbcTenant("41");
            return List.of();
        });
        org.mockito.Mockito.lenient().when(mapper.selectAllByTenant("41")).thenAnswer(call -> {
            assertJdbcTenant("41");
            return List.of();
        });
        org.mockito.Mockito.lenient()
                .when(mapper.update(any(ApprovalProcessPO.class), any(Wrapper.class)))
                .thenAnswer(call -> {
                    assertJdbcTenant("41");
                    assertIdScope(call.getArgument(1));
                    return 1;
                });
        org.mockito.Mockito.lenient().when(mapper.delete(any(Wrapper.class))).thenAnswer(call -> {
            assertJdbcTenant("41");
            assertIdScope(call.getArgument(0));
            return 1;
        });
    }

    private void assertIdScope(QueryWrapper<ApprovalProcessPO> wrapper) {
        assertThat(wrapper.getSqlSegment()).contains("tenant_code", "id").doesNotContain("tenant_id");
        assertThat(wrapper.getParamNameValuePairs().values()).contains("41", 7L);
    }

    private void assertForbidden(Throwable error) {
        assertThat(error).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) error).getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode());
    }

    private void assertJdbcTenant(String tenant) {
        assertThat(Thread.currentThread().getName()).isEqualTo("regression-jdbc");
        assertThat(TenantContext.currentTenantId()).contains(tenant);
    }

    private void assertWorkerCleared() throws Exception {
        assertThat(executor.submit(TenantContext::currentTenantId).get(5, TimeUnit.SECONDS))
                .isEmpty();
    }

    private enum Operation {
        SAVE,
        ID,
        PLATFORM,
        INSTANCE,
        PAGE,
        COUNT,
        INITIATOR,
        PENDING,
        COMPLETED,
        UPDATE,
        DELETE
    }
}
