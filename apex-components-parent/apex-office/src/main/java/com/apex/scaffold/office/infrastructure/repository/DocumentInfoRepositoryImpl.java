package com.apex.scaffold.office.infrastructure.repository;

import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.office.application.DocumentTenant;
import com.apex.scaffold.office.domain.document.DocumentInfo;
import com.apex.scaffold.office.domain.document.DocumentInfoRepository;
import com.apex.scaffold.office.infrastructure.converter.DocumentInfoConverter;
import com.apex.scaffold.office.infrastructure.mapper.DocumentInfoMapper;
import com.apex.scaffold.office.infrastructure.po.DocumentInfoPO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * 文档持久化；Office 无租户 SQL 插件，所有访问显式使用可信租户编码。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Repository
@RequiredArgsConstructor
public class DocumentInfoRepositoryImpl implements DocumentInfoRepository {

    private final DocumentInfoMapper mapper;
    private final DocumentInfoConverter converter;

    @Override
    public Mono<DocumentInfo> save(DocumentInfo documentInfo) {
        return scoped(tenantCode -> insert(documentInfo, tenantCode));
    }

    @Override
    public Mono<DocumentInfo> findById(Long id) {
        return scoped(tenantCode -> {
            DocumentInfoPO po = mapper.selectOne(Wrappers.lambdaQuery(DocumentInfoPO.class)
                    .eq(DocumentInfoPO::getTenantCode, tenantCode)
                    .eq(DocumentInfoPO::getId, id));
            return po == null ? null : converter.toEntity(po);
        });
    }

    @Override
    public Mono<DocumentInfo> findByPlatformAndDocumentId(String platform, String platformDocumentId) {
        return scoped(tenantCode -> {
            DocumentInfoPO po = mapper.selectByPlatformAndDocumentId(tenantCode, platform, platformDocumentId);
            return po == null ? null : converter.toEntity(po);
        });
    }

    @Override
    public Mono<List<DocumentInfo>> findByOwner(String ownerId) {
        return scoped(tenantCode -> toEntities(mapper.selectByOwner(tenantCode, ownerId)));
    }

    @Override
    public Mono<List<DocumentInfo>> findByParentFolder(String parentFolderId) {
        return scoped(tenantCode -> toEntities(mapper.selectByParentFolder(tenantCode, parentFolderId)));
    }

    @Override
    public Mono<List<DocumentInfo>> searchByTitle(String titleKeyword) {
        return scoped(tenantCode -> toEntities(mapper.searchByTitle(tenantCode, titleKeyword)));
    }

    @Override
    public Mono<List<DocumentInfo>> findByCollaborator(String collaboratorId) {
        return scoped(tenantCode -> toEntities(mapper.selectByCollaborator(tenantCode, collaboratorId)));
    }

    @Override
    public Mono<List<DocumentInfo>> findArchivedDocuments(String ownerId) {
        return scoped(tenantCode -> toEntities(mapper.selectArchivedDocuments(tenantCode, ownerId)));
    }

    @Override
    public Mono<DocumentInfo> update(DocumentInfo documentInfo) {
        return scoped(tenantCode -> {
            requireOwner(documentInfo, tenantCode);
            DocumentInfoPO po = converter.toPO(documentInfo);
            po.setUpdateTime(LocalDateTime.now());
            if (mapper.update(
                            po,
                            Wrappers.lambdaUpdate(DocumentInfoPO.class)
                                    .eq(DocumentInfoPO::getTenantCode, tenantCode)
                                    .eq(DocumentInfoPO::getId, po.getId()))
                    != 1) {
                throw new BusinessException(ResultCode.NOT_FOUND);
            }
            return converter.toEntity(po);
        });
    }

    @Override
    public Mono<Boolean> deleteById(Long id) {
        return scoped(tenantCode -> mapper.delete(Wrappers.lambdaQuery(DocumentInfoPO.class)
                        .eq(DocumentInfoPO::getTenantCode, tenantCode)
                        .eq(DocumentInfoPO::getId, id))
                > 0);
    }

    @Override
    public Mono<Integer> batchSave(List<DocumentInfo> documentInfoList) {
        return scoped(tenantCode -> {
            documentInfoList.forEach(document -> requireOwner(document, tenantCode));
            documentInfoList.forEach(document -> insert(document, tenantCode));
            return documentInfoList.size();
        });
    }

    private DocumentInfo insert(DocumentInfo document, String tenantCode) {
        requireOwner(document, tenantCode);
        DocumentInfoPO po = converter.toPO(document);
        po.setTenantId(null);
        mapper.insert(po);
        return converter.toEntity(po);
    }

    private static void requireOwner(DocumentInfo document, String tenantCode) {
        if (!tenantCode.equals(document.getTenantCode())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }

    private <T> Mono<T> scoped(Function<String, T> operation) {
        return DocumentTenant.requireCurrent()
                .flatMap(tenantCode ->
                        Mono.fromCallable(() -> operation.apply(tenantCode)).subscribeOn(BlockingIoSchedulers.jdbc()));
    }

    private List<DocumentInfo> toEntities(List<DocumentInfoPO> rows) {
        return rows.stream().map(converter::toEntity).toList();
    }
}
