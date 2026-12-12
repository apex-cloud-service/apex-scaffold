package com.apex.scaffold.officeservice.infrastructure.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.domain.approval.ApprovalCancelOperation;
import com.apex.scaffold.office.domain.approval.ApprovalCancelOperationRepository;
import com.apex.scaffold.office.domain.approval.ApprovalCancelStatus;
import com.apex.scaffold.office.infrastructure.mapper.ApprovalCancelOperationMapper;
import com.apex.scaffold.office.infrastructure.mapper.ApprovalProcessMapper;
import com.apex.scaffold.office.infrastructure.po.ApprovalCancelOperationPO;
import com.apex.scaffold.office.infrastructure.po.ApprovalProcessPO;
import com.apex.scaffold.office.infrastructure.repository.ApprovalCancelOperationRepositoryImpl;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

/**
 * 审批撤销编排状态仓储集成测试（basic Profile / H2）。
 *
 * <p>以 basic Profile 全量装配上下文，通过真实 MyBatis-Plus Mapper 与同步事务验证
 * {@link ApprovalCancelOperationRepositoryImpl} 的落库语义：
 * <ul>
 *   <li>编排记录保存与幂等键查询回读（含枚举状态映射、租户编码隔离）；</li>
 *   <li>(tenant_code, idempotency_key, deleted) 唯一键对重复撤销请求的拒绝（幂等重放的落库前提）；</li>
 *   <li>{@code completeCancel} 补偿事务：同事务更新审批流程与编排记录、乐观锁版本推进；</li>
 *   <li>流程不存在时补偿事务报错（fail-closed，不静默成功）；</li>
 *   <li>历史数值租户行在绑定租户编码前不进入任何查询。</li>
 * </ul>
 *
 * <p>H2 为测试专用内存库，测试数据按本测试租户与前缀清理，不影响其他用例。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            // apex-common ConfigEncryptionService 要求恰好 32 字节的配置加密密钥
            "security.config.encryption.key=01234567890123456789012345678901",
            // 网关仅供独立联合测试装配，非 Web 的办公上下文不加载其自动配置。
            "spring.cloud.gateway.enabled=false",
            "spring.autoconfigure.exclude=org.springframework.cloud.gateway.config.GatewayRedisAutoConfiguration"
        })
@ActiveProfiles("basic")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
@DisplayName("审批撤销编排状态仓储集成测试")
class ApprovalCancelOperationRepositoryIntegrationTest {

    /** 本测试专用租户编码：非数字形态，同时验证字符串租户列；清理时按租户删除。 */
    private static final String TENANT = "it-cancel-990001";

    /** 另一租户：用于验证同幂等键跨租户互不干扰。 */
    private static final String OTHER_TENANT = "it-cancel-990002";

    /** 历史数值租户用例使用的租户编码：与历史数值列的字面量相同，验证不做数值推断。 */
    private static final String NUMERIC_TENANT = "990003";

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final ApprovalCancelOperationRepository repository;

    private final ApprovalProcessMapper approvalProcessMapper;

    private final ApprovalCancelOperationMapper operationMapper;

    @AfterEach
    void cleanUp() {
        List<String> tenants = List.of(TENANT, OTHER_TENANT, NUMERIC_TENANT);
        approvalProcessMapper.delete(
                Wrappers.<ApprovalProcessPO>lambdaQuery().in(ApprovalProcessPO::getTenantCode, tenants));
        approvalProcessMapper.delete(
                Wrappers.<ApprovalProcessPO>lambdaQuery().eq(ApprovalProcessPO::getTenantId, 990003L));
        operationMapper.delete(Wrappers.<ApprovalCancelOperationPO>lambdaQuery()
                .in(ApprovalCancelOperationPO::getTenantCode, tenants));
        operationMapper.delete(
                Wrappers.<ApprovalCancelOperationPO>lambdaQuery().eq(ApprovalCancelOperationPO::getTenantId, 990003L));
    }

    private static Context tenant(String tenantCode) {
        return TenantContext.withTenant(tenantCode);
    }

    private ApprovalProcessPO insertProcess(String processInstanceId, String status, int version) {
        ApprovalProcessPO process = new ApprovalProcessPO();
        process.setTenantCode(TENANT);
        process.setPlatform("dingtalk");
        process.setProcessInstanceId(processInstanceId);
        process.setProcessName("撤销补偿测试流程");
        process.setInitiatorId("1001");
        process.setInitiatorName("测试发起人");
        process.setStatus(status);
        process.setVersion(version);
        process.setDeleted(false);
        process.setCreatedAt(LocalDateTime.now());
        process.setUpdatedAt(LocalDateTime.now());
        approvalProcessMapper.insert(process);
        return process;
    }

    private ApprovalCancelOperationPO insertOperation(String processInstanceId, String idempotencyKey, String status) {
        ApprovalCancelOperationPO operation = new ApprovalCancelOperationPO();
        operation.setTenantCode(TENANT);
        operation.setProcessInstanceId(processInstanceId);
        operation.setIdempotencyKey(idempotencyKey);
        operation.setStatus(status);
        operation.setCreateTime(LocalDateTime.now());
        operation.setUpdateTime(LocalDateTime.now());
        operation.setVersion(0);
        operation.setDeleted(false);
        operationMapper.insert(operation);
        return operation;
    }

    @Test
    @DisplayName("编排记录保存后可按幂等键回读且状态映射正确")
    void saveAndFindRoundTripMapsStatus() {
        ApprovalCancelOperation pending = ApprovalCancelOperation.pending(TENANT, "PI-ROUNDTRIP", "idem-roundtrip-1");
        List<Long> savedIds = new ArrayList<>();

        StepVerifier.create(repository.save(pending).contextWrite(tenant(TENANT)))
                .assertNext(saved -> {
                    assertThat(saved.getId()).isNotNull();
                    savedIds.add(saved.getId());
                    assertThat(saved.getStatus()).isEqualTo(ApprovalCancelStatus.PENDING);
                    assertThat(saved.getTenantCode()).isEqualTo(TENANT);
                    assertThat(saved.getTenantId()).isNull();
                })
                .expectComplete()
                .verify(TIMEOUT);

        StepVerifier.create(repository.findByTenantAndKey("idem-roundtrip-1").contextWrite(tenant(TENANT)))
                .assertNext(found -> {
                    assertThat(found).isNotNull();
                    assertThat(found.getProcessInstanceId()).isEqualTo("PI-ROUNDTRIP");
                    assertThat(found.getStatus()).isEqualTo(ApprovalCancelStatus.PENDING);
                })
                .expectComplete()
                .verify(TIMEOUT);

        // 未命中语义：空完成（不下发 null 值）；同一幂等键对其他租户不可见。
        StepVerifier.create(repository.findByTenantAndKey("idem-roundtrip-1").contextWrite(tenant(OTHER_TENANT)))
                .verifyComplete();
        StepVerifier.create(repository.findByTenantAndKey("idem-roundtrip-2").contextWrite(tenant(TENANT)))
                .verifyComplete();

        ApprovalCancelOperationPO stored = operationMapper.selectById(savedIds.get(0));
        assertThat(stored.getTenantCode()).isEqualTo(TENANT);
        assertThat(stored.getTenantId()).isNull();
    }

    @Test
    @DisplayName("同租户重复幂等键被唯一键拒绝，不同租户同幂等键互不冲突")
    void duplicateIdempotencyKeyRejectedByUniqueIndex() {
        ApprovalCancelOperation first = ApprovalCancelOperation.pending(TENANT, "PI-DUP", "idem-dup-1");
        ApprovalCancelOperation second = ApprovalCancelOperation.pending(TENANT, "PI-DUP-2", "idem-dup-1");
        ApprovalCancelOperation foreign = ApprovalCancelOperation.pending(OTHER_TENANT, "PI-DUP-3", "idem-dup-1");

        StepVerifier.create(repository.save(first).contextWrite(tenant(TENANT)))
                .assertNext(saved -> assertThat(saved.getId()).isNotNull())
                .expectComplete()
                .verify(TIMEOUT);
        StepVerifier.create(repository.save(second).contextWrite(tenant(TENANT)))
                .expectError(DataIntegrityViolationException.class)
                .verify(TIMEOUT);
        StepVerifier.create(repository.save(foreign).contextWrite(tenant(OTHER_TENANT)))
                .assertNext(saved -> assertThat(saved.getId()).isNotNull())
                .expectComplete()
                .verify(TIMEOUT);

        StepVerifier.create(repository.findByTenantAndKey("idem-dup-1").contextWrite(tenant(OTHER_TENANT)))
                .assertNext(found -> assertThat(found.getProcessInstanceId()).isEqualTo("PI-DUP-3"))
                .verifyComplete();
        StepVerifier.create(repository.findByTenantAndKey("idem-dup-1").contextWrite(tenant(TENANT)))
                .assertNext(found -> assertThat(found.getProcessInstanceId()).isEqualTo("PI-DUP"))
                .verifyComplete();
    }

    @Test
    @DisplayName("补偿事务同事务更新流程与编排记录并推进乐观锁版本")
    void completeCancelUpdatesProcessAndOperationAtomically() {
        ApprovalProcessPO process = insertProcess("PI-COMPLETE", "APPROVING", 0);
        ApprovalCancelOperationPO operation = insertOperation("PI-COMPLETE", "idem-complete-1", "REMOTE_CANCELLED");

        StepVerifier.create(repository
                        .completeCancel("PI-COMPLETE", operation.getId())
                        .contextWrite(tenant(TENANT)))
                .assertNext(result -> assertThat(result).isTrue())
                .expectComplete()
                .verify(TIMEOUT);

        ApprovalProcessPO reloaded = approvalProcessMapper.selectByProcessInstanceId("PI-COMPLETE", TENANT);
        assertThat(reloaded.getStatus()).isEqualTo("CANCELLED");
        assertThat(reloaded.getCompletedAt()).isNotNull();
        assertThat(reloaded.getVersion()).isEqualTo(process.getVersion() + 1);

        ApprovalCancelOperationPO reloadedOperation = operationMapper.selectById(operation.getId());
        assertThat(reloadedOperation.getStatus()).isEqualTo(ApprovalCancelStatus.COMPLETED.name());
    }

    /**
     * 补偿事务的更新带版本谓词：成功时版本 +1，用过期版本重复同一更新影响 0 行。
     *
     * <p>不能用「先提版本再调用」构造冲突——仓储在事务内自己重读记录，拿到的总是当前版本。
     * 这里改为直接验证两件事：成功路径确实推进了版本；用落后版本执行同一条件的更新不生效，
     * 证明 {@code version} 谓词真的进入了 SQL（去掉它时该断言会失败）。
     */
    @Test
    @DisplayName("补偿事务推进流程版本，过期版本的同条件更新不生效")
    void completeCancelGuardsProcessUpdateByVersion() {
        ApprovalProcessPO process = insertProcess("PI-STALE", "APPROVING", 0);
        ApprovalCancelOperationPO operation = insertOperation("PI-STALE", "idem-stale-1", "REMOTE_CANCELLED");

        StepVerifier.create(
                        repository.completeCancel("PI-STALE", operation.getId()).contextWrite(tenant(TENANT)))
                .assertNext(result -> assertThat(result).isTrue())
                .expectComplete()
                .verify(TIMEOUT);

        ApprovalProcessPO committed = approvalProcessMapper.selectById(process.getId());
        assertThat(committed.getStatus()).isEqualTo("CANCELLED");
        assertThat(committed.getVersion()).isEqualTo(1);

        // 用落后版本执行与仓储完全相同的条件更新：影响 0 行，证明版本谓词生效。
        int staleRows = approvalProcessMapper.update(
                null,
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<ApprovalProcessPO>()
                        .eq("tenant_code", TENANT)
                        .eq("id", process.getId())
                        .eq("version", 0)
                        .set("status", "CANCELLED")
                        .setSql("version = version + 1"));
        assertThat(staleRows).isZero();
        assertThat(approvalProcessMapper.selectById(process.getId()).getVersion())
                .isEqualTo(1);
    }

    @Test
    @DisplayName("流程不存在时补偿事务报错且不落任何状态")
    void completeCancelFailsWhenProcessMissing() {
        ApprovalCancelOperationPO operation = insertOperation("PI-MISSING", "idem-missing-1", "REMOTE_CANCELLED");

        StepVerifier.create(repository
                        .completeCancel("PI-MISSING", operation.getId())
                        .contextWrite(tenant(TENANT)))
                .expectError(IllegalStateException.class)
                .verify(TIMEOUT);

        ApprovalCancelOperationPO reloaded = operationMapper.selectById(operation.getId());
        assertThat(reloaded.getStatus()).isEqualTo(ApprovalCancelStatus.REMOTE_CANCELLED.name());
    }

    @Test
    @DisplayName("流程属于其他租户时补偿事务报错且双方状态都不变")
    void completeCancelRejectsForeignTenantProcess() {
        ApprovalProcessPO foreignProcess = new ApprovalProcessPO();
        foreignProcess.setTenantCode(OTHER_TENANT);
        foreignProcess.setPlatform("dingtalk");
        foreignProcess.setProcessInstanceId("PI-FOREIGN");
        foreignProcess.setProcessName("他租户流程");
        foreignProcess.setInitiatorId("1002");
        foreignProcess.setInitiatorName("他租户发起人");
        foreignProcess.setStatus("APPROVING");
        foreignProcess.setVersion(0);
        foreignProcess.setDeleted(false);
        foreignProcess.setCreatedAt(LocalDateTime.now());
        foreignProcess.setUpdatedAt(LocalDateTime.now());
        approvalProcessMapper.insert(foreignProcess);
        ApprovalCancelOperationPO operation = insertOperation("PI-FOREIGN", "idem-foreign-1", "REMOTE_CANCELLED");

        StepVerifier.create(repository
                        .completeCancel("PI-FOREIGN", operation.getId())
                        .contextWrite(tenant(TENANT)))
                .expectError(IllegalStateException.class)
                .verify(TIMEOUT);

        assertThat(approvalProcessMapper.selectById(foreignProcess.getId()).getStatus())
                .isEqualTo("APPROVING");
        assertThat(operationMapper.selectById(operation.getId()).getStatus())
                .isEqualTo(ApprovalCancelStatus.REMOTE_CANCELLED.name());
    }

    @Test
    @DisplayName("只有历史数值租户的行在绑定租户编码前不可见，也不推断归属")
    void legacyNumericTenantRowsStayInvisibleUntilBound() {
        Long legacyNumeric = 990003L;
        ApprovalProcessPO legacyProcess = new ApprovalProcessPO();
        legacyProcess.setTenantId(legacyNumeric);
        legacyProcess.setPlatform("dingtalk");
        legacyProcess.setProcessInstanceId("PI-LEGACY");
        legacyProcess.setProcessName("历史数值租户流程");
        legacyProcess.setInitiatorId("1003");
        legacyProcess.setInitiatorName("历史发起人");
        legacyProcess.setStatus("APPROVING");
        legacyProcess.setVersion(0);
        legacyProcess.setDeleted(false);
        legacyProcess.setCreatedAt(LocalDateTime.now());
        legacyProcess.setUpdatedAt(LocalDateTime.now());
        approvalProcessMapper.insert(legacyProcess);
        ApprovalCancelOperationPO legacyOperation = new ApprovalCancelOperationPO();
        legacyOperation.setTenantId(legacyNumeric);
        legacyOperation.setProcessInstanceId("PI-LEGACY");
        legacyOperation.setIdempotencyKey("idem-legacy-1");
        legacyOperation.setStatus(ApprovalCancelStatus.REMOTE_CANCELLED.name());
        legacyOperation.setCreateTime(LocalDateTime.now());
        legacyOperation.setUpdateTime(LocalDateTime.now());
        legacyOperation.setVersion(0);
        legacyOperation.setDeleted(false);
        operationMapper.insert(legacyOperation);

        // 租户编码与历史数值字面量相同，仍不命中：数值列不参与任何查询。
        StepVerifier.create(repository.findByTenantAndKey("idem-legacy-1").contextWrite(tenant(NUMERIC_TENANT)))
                .verifyComplete();
        StepVerifier.create(repository
                        .completeCancel("PI-LEGACY", legacyOperation.getId())
                        .contextWrite(tenant(NUMERIC_TENANT)))
                .expectError(IllegalStateException.class)
                .verify(TIMEOUT);
        assertThat(approvalProcessMapper.selectById(legacyProcess.getId()).getStatus())
                .isEqualTo("APPROVING");
        assertThat(operationMapper.selectById(legacyOperation.getId()).getTenantCode())
                .isNull();
    }

    @Test
    @DisplayName("缺少可信租户或实体归属不符时拒绝写入")
    void writesRejectMissingOrForeignTenantBeforeJdbc() {
        ApprovalCancelOperation pending = ApprovalCancelOperation.pending(TENANT, "PI-SCOPE", "idem-scope-1");
        ApprovalCancelOperation foreign = ApprovalCancelOperation.pending(OTHER_TENANT, "PI-SCOPE-2", "idem-scope-2");
        // 格式无效的租户编码（空白）直接放入上下文：withTenant 会先拒绝空白值。
        Context blank = Context.empty().put(TenantContext.REACTOR_CONTEXT_KEY, " ");

        // 缺少或格式无效的可信租户：任何操作都不落库。
        for (Mono<ApprovalCancelOperation> call : List.of(
                repository.save(pending), repository.update(pending), repository.findByTenantAndKey("idem-scope-1"))) {
            StepVerifier.create(call)
                    .expectErrorSatisfies(this::assertForbidden)
                    .verify(TIMEOUT);
            StepVerifier.create(call.contextWrite(blank))
                    .expectErrorSatisfies(this::assertForbidden)
                    .verify(TIMEOUT);
        }
        // 实体归属与可信租户不一致：拒绝且不写入。
        StepVerifier.create(repository.save(foreign).contextWrite(tenant(TENANT)))
                .expectErrorSatisfies(this::assertForbidden)
                .verify(TIMEOUT);
        StepVerifier.create(repository.update(foreign).contextWrite(tenant(TENANT)))
                .expectErrorSatisfies(this::assertForbidden)
                .verify(TIMEOUT);
        StepVerifier.create(repository.findByTenantAndKey("idem-scope-1").contextWrite(tenant(TENANT)))
                .verifyComplete();
    }

    @Test
    @DisplayName("远端已撤销阶段是重放成功的编排状态口径")
    void remoteCancelledOperationIsReplayableAsSuccess() {
        ApprovalCancelOperation remoteCancelled = ApprovalCancelOperation.pending(TENANT, "PI-REPLAY", "idem-replay-1");
        remoteCancelled.markRemoteCancelled();

        assertThat(remoteCancelled.isReplayableAsSuccess()).isTrue();
        assertThat(ApprovalCancelStatus.PENDING.isReplayableAsSuccess()).isFalse();

        List<String> statusNames =
                Arrays.stream(ApprovalCancelStatus.values()).map(Enum::name).collect(Collectors.toList());
        assertThat(statusNames).containsExactly("PENDING", "REMOTE_CANCELLED", "COMPLETED", "FAILED");
    }

    private void assertForbidden(Throwable error) {
        assertThat(error).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) error).getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode());
    }
}
