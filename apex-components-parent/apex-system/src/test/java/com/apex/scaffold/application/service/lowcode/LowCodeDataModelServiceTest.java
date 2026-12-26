package com.apex.scaffold.application.service.lowcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.assembler.lowcode.LowCodeDataModelAssembler;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataFieldRequest;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelDTO;
import com.apex.scaffold.application.dto.lowcode.LowCodeDataModelRequest;
import com.apex.scaffold.application.service.TenantGuard;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataFieldEntity;
import com.apex.scaffold.domain.model.lowcode.LowCodeDataModelEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaStatus;
import com.apex.scaffold.domain.repository.LowCodeDataModelRepository;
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
 * 低代码数据模型元数据应用服务测试。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("LowCodeDataModelService 单元测试")
class LowCodeDataModelServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private LowCodeDataModelRepository repository;

    @Mock
    private LowCodeDataModelAssembler assembler;

    @Mock
    private TenantGuard tenantGuard;

    @Mock
    private LowCodeMetrics metrics;

    private LowCodeDataModelService service;

    @BeforeEach
    void setUp() {
        service = new LowCodeDataModelService(repository, assembler, new LowCodeDdlGenerator(), tenantGuard, metrics);
        lenient().when(tenantGuard.assertActive()).thenReturn(Mono.empty());
        lenient().when(assembler.toEntity(any())).thenAnswer(invocation -> {
            LowCodeDataModelRequest request = invocation.getArgument(0);
            LowCodeDataModelEntity entity = new LowCodeDataModelEntity();
            entity.setCode(request.getCode());
            entity.setName(request.getName());
            entity.setPhysicalTable(request.getPhysicalTable());
            entity.setFields(request.getFields().stream().map(this::toField).toList());
            return entity;
        });
        lenient().when(assembler.toDTO(any())).thenAnswer(invocation -> {
            LowCodeDataModelEntity entity = invocation.getArgument(0);
            return LowCodeDataModelDTO.builder()
                    .id(entity.getId())
                    .code(entity.getCode())
                    .status(entity.getStatus())
                    .version(entity.getLockVersion())
                    .lockVersion(entity.getLockVersion())
                    .build();
        });
    }

    @Test
    @DisplayName("创建草稿成功并返回自增ID")
    void createsDraft() {
        when(repository.findByCode(TENANT, "customer")).thenReturn(Mono.empty());
        when(repository.insert(any())).thenAnswer(invocation -> {
            LowCodeDataModelEntity entity = invocation.getArgument(0);
            entity.setId(100L);
            return Mono.just(1);
        });
        StepVerifier.create(service.create(validRequest()).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(dto -> {
                    assertThat(dto.getId()).isEqualTo(100L);
                    assertThat(dto.getStatus()).isEqualTo(SchemaStatus.DRAFT.getCode());
                    assertThat(dto.getVersion()).isZero();
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("重复编码创建失败")
    void rejectsDuplicateCode() {
        LowCodeDataModelEntity existing = new LowCodeDataModelEntity();
        existing.setId(1L);
        when(repository.findByCode(TENANT, "customer")).thenReturn(Mono.just(existing));
        StepVerifier.create(service.create(validRequest()).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error ->
                        assertThat(error).isInstanceOf(BusinessException.class).hasMessageContaining("模型编码已存在"))
                .verify();
    }

    @Test
    @DisplayName("更新时乐观锁版本不一致被拒绝")
    void rejectsStaleVersion() {
        LowCodeDataModelEntity existing = existingModel();
        when(repository.findById(1L)).thenReturn(Mono.just(existing));
        LowCodeDataModelRequest request = validRequest();
        request.setVersion(0);
        StepVerifier.create(service.update(1L, request).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error ->
                        assertThat(error).isInstanceOf(BusinessException.class).hasMessageContaining("刷新后重试"))
                .verify();
    }

    @Test
    @DisplayName("发布成功记录指标")
    void publishesAndRecordsMetric() {
        LowCodeDataModelEntity existing = existingModel();
        when(repository.findById(1L)).thenReturn(Mono.just(existing));
        when(repository.updateById(any())).thenReturn(Mono.just(1));
        StepVerifier.create(service.publish(1L).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(dto -> assertThat(dto.getStatus()).isEqualTo(SchemaStatus.PUBLISHED.getCode()))
                .verifyComplete();
        verify(metrics).recordPublish("data-model");
    }

    @Test
    @DisplayName("无字段模型不可发布")
    void rejectsPublishWithoutFields() {
        LowCodeDataModelEntity existing = existingModel();
        existing.setFields(List.of());
        when(repository.findById(1L)).thenReturn(Mono.just(existing));
        StepVerifier.create(service.publish(1L).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error ->
                        assertThat(error).isInstanceOf(BusinessException.class).hasMessageContaining("至少需要一个字段"))
                .verify();
    }

    @Test
    @DisplayName("已发布模型不可删除")
    void rejectsDeletePublished() {
        LowCodeDataModelEntity existing = existingModel();
        existing.setStatus(SchemaStatus.PUBLISHED.getCode());
        when(repository.findById(1L)).thenReturn(Mono.just(existing));
        StepVerifier.create(service.delete(1L).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error ->
                        assertThat(error).isInstanceOf(BusinessException.class).hasMessageContaining("不能删除"))
                .verify();
    }

    @Test
    @DisplayName("DDL 预览返回双库脚本")
    void previewsDdl() {
        when(repository.findById(1L)).thenReturn(Mono.just(existingModel()));
        StepVerifier.create(service.ddlPreview(1L).contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(ddl -> {
                    assertThat(ddl.getMysql()).contains("CREATE TABLE IF NOT EXISTS `lc_customer`");
                    assertThat(ddl.getPostgresql()).contains("CREATE TABLE IF NOT EXISTS lc_customer");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("非法字段类型被拒绝")
    void rejectsInvalidFieldType() {
        LowCodeDataModelRequest request = validRequest();
        request.getFields().get(0).setType("blob");
        StepVerifier.create(service.create(request).contextWrite(TenantContext.withTenant(TENANT)))
                .expectErrorSatisfies(error ->
                        assertThat(error).isInstanceOf(BusinessException.class).hasMessageContaining("不支持的字段类型"))
                .verify();
    }

    @Test
    @DisplayName("导出返回模型列表")
    void exportsModels() {
        when(repository.findAllWithDetails(anyString())).thenReturn(Mono.just(List.of(existingModel())));
        StepVerifier.create(service.export().contextWrite(TenantContext.withTenant(TENANT)))
                .assertNext(result -> assertThat(result.getModels()).hasSize(1))
                .verifyComplete();
    }

    private LowCodeDataModelRequest validRequest() {
        LowCodeDataFieldRequest field = new LowCodeDataFieldRequest();
        field.setFieldCode("name");
        field.setLabel("名称");
        field.setType("string");
        field.setLength(64);
        field.setNullable(false);
        LowCodeDataModelRequest request = new LowCodeDataModelRequest();
        request.setCode("customer");
        request.setName("客户");
        request.setPhysicalTable("lc_customer");
        request.setFields(List.of(field));
        return request;
    }

    private LowCodeDataFieldEntity toField(LowCodeDataFieldRequest request) {
        LowCodeDataFieldEntity field = new LowCodeDataFieldEntity();
        field.setFieldCode(request.getFieldCode());
        field.setLabel(request.getLabel());
        field.setType(request.getType());
        field.setLength(request.getLength());
        field.setPrecision(request.getPrecision());
        field.setNullable(request.getNullable());
        field.setSort(request.getSort());
        return field;
    }

    private LowCodeDataModelEntity existingModel() {
        LowCodeDataModelEntity entity = new LowCodeDataModelEntity();
        entity.setId(1L);
        entity.setTenantId(TENANT);
        entity.setCode("customer");
        entity.setName("客户");
        entity.setPhysicalTable("lc_customer");
        entity.setStatus(SchemaStatus.DRAFT.getCode());
        entity.setLockVersion(1);
        LowCodeDataFieldEntity field = new LowCodeDataFieldEntity();
        field.setFieldCode("name");
        field.setLabel("名称");
        field.setType("string");
        field.setLength(64);
        field.setNullable(false);
        field.setIndexed(true);
        field.setSort(0);
        entity.setFields(new java.util.ArrayList<>(List.of(field)));
        return entity;
    }
}
