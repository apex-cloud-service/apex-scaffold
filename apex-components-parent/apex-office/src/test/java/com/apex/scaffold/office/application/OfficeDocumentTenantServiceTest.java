package com.apex.scaffold.office.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.domain.document.DocumentInfo;
import com.apex.scaffold.office.domain.document.DocumentInfoRepository;
import com.apex.scaffold.office.domain.document.DocumentType;
import com.apex.scaffold.office.domain.port.DocumentPort;
import java.util.Map;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

class OfficeDocumentTenantServiceTest {
    private static final String TENANT = "default";

    private final DocumentInfoRepository repository = mock(DocumentInfoRepository.class);
    private final DocumentPort provider = mock(DocumentPort.class);
    private final OfficeDocumentService service =
            new OfficeDocumentService(repository, Map.of("feishuDocumentClient", provider));

    @Test
    void createUploadAndCopyKeepTheVerifiedCodeAcrossSchedulerBoundaries() {
        when(provider.createDocument("folder", "Title", "doc")).thenReturn(Mono.just("created"));
        when(provider.uploadFile("folder", "file.txt", "content")).thenReturn(Mono.just("uploaded"));
        when(provider.copyDocument("source", "folder", "Copy")).thenReturn(Mono.just("copied"));
        for (String providerId : new String[] {"created", "uploaded", "copied"}) {
            when(provider.getDocumentDetail(providerId))
                    .thenReturn(Mono.<Map<String, Object>>just(Map.of("title", providerId))
                            .publishOn(Schedulers.parallel()));
        }
        when(repository.findById(1L))
                .thenReturn(Mono.just(DocumentInfo.builder()
                        .tenantCode(TENANT)
                        .platform("feishu")
                        .platformDocumentId("source")
                        .documentType(DocumentType.DOC)
                        .build()));
        when(repository.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        for (Mono<DocumentInfo> creation : java.util.List.of(
                service.createDocument("feishu", "folder", "Title", DocumentType.DOC, "42", "Owner"),
                service.uploadFile("feishu", "folder", "file.txt", "content", "42", "Owner"),
                service.copyDocument(1L, "folder", "Copy"))) {
            StepVerifier.create(creation.contextWrite(TenantContext.withTenant(TENANT)))
                    .assertNext(document -> {
                        assertThat(document.getTenantCode()).isEqualTo(TENANT);
                        assertThat(document.getTenantId()).isNull();
                    })
                    .verifyComplete();
        }
    }

    @Test
    void missingContextRejectsCreationBeforeCallingExternalProvider() {
        StepVerifier.create(service.createDocument("feishu", "folder", "Title", DocumentType.DOC, "42", "Owner"))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                failure -> assertThat(failure.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();
        StepVerifier.create(service.uploadFile("feishu", "folder", "file.txt", "content", "42", "Owner"))
                .expectError(BusinessException.class)
                .verify();
        StepVerifier.create(service.copyDocument(1L, "folder", "Copy"))
                .expectError(BusinessException.class)
                .verify();
        verifyNoInteractions(provider, repository);
    }

    @Test
    void missingScopedDocumentCannotTriggerProviderDownloadOrDelete() {
        when(repository.findById(1L)).thenReturn(Mono.empty());
        for (Mono<?> operation : java.util.List.of(service.downloadDocument(1L, "pdf"), service.deleteDocument(1L))) {
            StepVerifier.create(operation.contextWrite(TenantContext.withTenant(TENANT)))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOfSatisfying(
                                    BusinessException.class,
                                    failure -> assertThat(failure.getCode()).isEqualTo(ResultCode.NOT_FOUND.getCode())))
                    .verify();
        }
        verifyNoInteractions(provider);
    }
}
