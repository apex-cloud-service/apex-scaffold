package com.apex.scaffold.office.infrastructure.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.office.domain.document.DocumentInfo;
import com.apex.scaffold.office.infrastructure.converter.DocumentInfoConverter;
import com.apex.scaffold.office.infrastructure.mapper.DocumentInfoMapper;
import com.apex.scaffold.office.infrastructure.po.DocumentInfoPO;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class DocumentInfoTenantQueryTest {
    private final DocumentInfoMapper mapper = mock(DocumentInfoMapper.class);
    private final DocumentInfoConverter converter = mock(DocumentInfoConverter.class);
    private final DocumentInfoRepositoryImpl repository = new DocumentInfoRepositoryImpl(mapper, converter);

    @Test
    void listQueriesResolveTrustedTenantBeforeJdbc() {
        DocumentInfoPO firstRow = new DocumentInfoPO();
        firstRow.setId(1L);
        DocumentInfoPO secondRow = new DocumentInfoPO();
        secondRow.setId(2L);
        DocumentInfo firstDocument = mock(DocumentInfo.class);
        DocumentInfo secondDocument = mock(DocumentInfo.class);
        when(converter.toEntity(firstRow)).thenReturn(firstDocument);
        when(converter.toEntity(secondRow)).thenReturn(secondDocument);
        when(mapper.selectByOwner("tenant-A", "owner")).thenReturn(List.of(firstRow));
        when(mapper.selectByOwner("tenant-a", "owner")).thenReturn(List.of(secondRow));
        when(mapper.selectByParentFolder("10", "folder")).thenReturn(List.of(firstRow));
        when(mapper.selectByParentFolder("010", "folder")).thenReturn(List.of(secondRow));

        StepVerifier.create(repository.findByOwner("owner").contextWrite(TenantContext.withTenant("tenant-A")))
                .expectNext(List.of(firstDocument))
                .verifyComplete();
        StepVerifier.create(repository.findByOwner("owner").contextWrite(TenantContext.withTenant("tenant-a")))
                .expectNext(List.of(secondDocument))
                .verifyComplete();
        StepVerifier.create(repository.findByParentFolder("folder").contextWrite(TenantContext.withTenant("10")))
                .expectNext(List.of(firstDocument))
                .verifyComplete();
        StepVerifier.create(repository.findByParentFolder("folder").contextWrite(TenantContext.withTenant("010")))
                .expectNext(List.of(secondDocument))
                .verifyComplete();
        verify(mapper).selectByOwner("tenant-A", "owner");
        verify(mapper).selectByParentFolder("010", "folder");
    }

    @Test
    void missingOrInvalidTenantDoesNotReachJdbc() {
        StepVerifier.create(repository.findByOwner("owner"))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(
                                BusinessException.class,
                                failure -> assertThat(failure.getCode()).isEqualTo(ResultCode.FORBIDDEN.getCode())))
                .verify();
        StepVerifier.create(repository.findByParentFolder("folder").contextWrite(TenantContext.withTenant("bad code")))
                .expectError(BusinessException.class)
                .verify();
        verifyNoInteractions(mapper);
    }

    @Test
    void mapperBindsTenantAsAnSqlPredicateForBothLists() {
        Configuration config = new Configuration();
        config.addMapper(DocumentInfoMapper.class);
        for (String method : List.of(
                "selectByOwner",
                "selectByParentFolder",
                "selectByPlatformAndDocumentId",
                "searchByTitle",
                "selectByCollaborator",
                "selectArchivedDocuments")) {
            var sql = config.getMappedStatement(DocumentInfoMapper.class.getName() + "." + method)
                    .getBoundSql(Map.of(
                            "tenantCode",
                            "default",
                            "ownerId",
                            "owner",
                            "parentFolderId",
                            "folder",
                            "platform",
                            "feishu",
                            "platformDocumentId",
                            "doc",
                            "titleKeyword",
                            "title",
                            "collaboratorId",
                            "user"));
            assertThat(sql.getSql()).contains("WHERE tenant_code = ? AND ");
            assertThat(sql.getParameterMappings())
                    .extracting(ParameterMapping::getProperty)
                    .startsWith("tenantCode");
        }
    }
}
