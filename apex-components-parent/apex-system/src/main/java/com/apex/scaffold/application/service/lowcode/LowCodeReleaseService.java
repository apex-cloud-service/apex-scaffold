package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.dto.lowcode.SchemaDiffChangeDTO;
import com.apex.scaffold.application.dto.lowcode.SchemaDiffDTO;
import com.apex.scaffold.application.dto.lowcode.SchemaReleaseDTO;
import com.apex.scaffold.application.dto.lowcode.SchemaReleaseSummaryDTO;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseEntity;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseMeta;
import com.apex.scaffold.domain.model.lowcode.SchemaReleaseStatus;
import com.apex.scaffold.domain.model.lowcode.SchemaType;
import com.apex.scaffold.domain.repository.SchemaReleaseRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 低代码发布快照服务。
 *
 * <p>封装发布快照的写入、下线、查询、版本历史与 JSON 结构差异计算。
 * 发布以 {@code release_version} 唯一索引兜底并发，冲突时返回可重试的业务异常。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Service
@RequiredArgsConstructor
public class LowCodeReleaseService {

    /** 发布快照仓储。 */
    private final SchemaReleaseRepository schemaReleaseRepository;

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper;

    /**
     * 发布新快照：旧 ACTIVE 置为 INACTIVE，新快照置为 ACTIVE。
     *
     * @param tenantId 租户 ID
     * @param type Schema 类型
     * @param code Schema 编码
     * @param schemaJson Schema 快照
     * @param meta 元数据快照
     * @param publishedBy 发布人
     * @return 新写入的快照实体
     */
    public Mono<SchemaReleaseEntity> publishSnapshot(
            String tenantId,
            SchemaType type,
            String code,
            String schemaJson,
            SchemaReleaseMeta meta,
            String publishedBy) {
        return schemaReleaseRepository
                .maxReleaseVersion(tenantId, type.name(), code)
                .flatMap(max -> {
                    int nextVersion = max + 1;
                    return schemaReleaseRepository
                            .deactivateActive(tenantId, type.name(), code)
                            .then(Mono.defer(() -> {
                                SchemaReleaseEntity entity = SchemaReleaseEntity.builder()
                                        .tenantId(tenantId)
                                        .schemaType(type.name())
                                        .schemaCode(code)
                                        .releaseVersion(nextVersion)
                                        .schemaJson(schemaJson)
                                        .metaJson(serializeMeta(meta))
                                        .status(SchemaReleaseStatus.ACTIVE.name())
                                        .publishedBy(publishedBy)
                                        .publishedTime(LocalDateTime.now())
                                        .createTime(LocalDateTime.now())
                                        .build();
                                return schemaReleaseRepository.insert(entity).thenReturn(entity);
                            }));
                })
                .onErrorMap(
                        DuplicateKeyException.class, e -> new BusinessException(ResultCode.PARAM_ERROR, "发布冲突，请重试"));
    }

    /**
     * 下线当前 ACTIVE 快照。
     *
     * <p>完成语义：完成信号。
     * @param tenantId 租户 ID
     * @param type Schema 类型
     * @param code Schema 编码
     */
    public Mono<Void> deactivate(String tenantId, SchemaType type, String code) {
        return schemaReleaseRepository
                .deactivateActive(tenantId, type.name(), code)
                .then();
    }

    /**
     * 查询当前 ACTIVE 快照。
     *
     * @param tenantId 租户 ID
     * @param type Schema 类型
     * @param code Schema 编码
     * @return ACTIVE 快照
     */
    public Mono<Optional<SchemaReleaseEntity>> findActive(String tenantId, SchemaType type, String code) {
        return schemaReleaseRepository
                .findActive(tenantId, type.name(), code)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty());
    }

    /**
     * 查询指定租户下某类型的全部 ACTIVE 快照。
     *
     * @param tenantId 租户 ID
     * @param type Schema 类型
     * @return 快照列表
     */
    public Mono<List<SchemaReleaseEntity>> listActive(String tenantId, SchemaType type) {
        return schemaReleaseRepository.findActiveList(tenantId, type.name());
    }

    /**
     * 查询版本历史摘要。
     *
     * @param tenantId 租户 ID
     * @param type Schema 类型
     * @param code Schema 编码
     * @return 版本历史列表
     */
    public Mono<List<SchemaReleaseSummaryDTO>> listReleases(String tenantId, SchemaType type, String code) {
        return schemaReleaseRepository
                .listReleases(tenantId, type.name(), code)
                .map(list -> list.stream().map(this::toSummary).toList());
    }

    /**
     * 查询指定版本快照详情。
     *
     * @param tenantId 租户 ID
     * @param type Schema 类型
     * @param code Schema 编码
     * @param version 版本号
     * @return 快照详情；不存在时返回业务异常
     */
    public Mono<SchemaReleaseDTO> getRelease(String tenantId, SchemaType type, String code, Integer version) {
        return schemaReleaseRepository
                .findByVersion(tenantId, type.name(), code, version)
                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "发布版本不存在: " + version)))
                .map(this::toDto);
    }

    /**
     * 计算两个历史版本的 Schema 结构差异。
     *
     * @param tenantId 租户 ID
     * @param type Schema 类型
     * @param code Schema 编码
     * @param from 起始版本
     * @param to 目标版本
     * @return 差异结果
     */
    public Mono<SchemaDiffDTO> diff(String tenantId, SchemaType type, String code, Integer from, Integer to) {
        return schemaReleaseRepository
                .findByVersion(tenantId, type.name(), code, from)
                .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "发布版本不存在: " + from)))
                .zipWith(schemaReleaseRepository
                        .findByVersion(tenantId, type.name(), code, to)
                        .switchIfEmpty(Mono.error(new BusinessException(ResultCode.NOT_FOUND, "发布版本不存在: " + to))))
                .map(tuple ->
                        diffJson(tuple.getT1().getSchemaJson(), tuple.getT2().getSchemaJson(), from, to));
    }

    /**
     * 序列化元数据快照。
     *
     * @param meta 元数据
     * @return JSON 字符串
     */
    public String serializeMeta(SchemaReleaseMeta meta) {
        try {
            return objectMapper.writeValueAsString(meta == null ? new SchemaReleaseMeta() : meta);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "元数据快照序列化失败: " + e.getMessage());
        }
    }

    /**
     * 反序列化元数据快照。
     *
     * @param metaJson 元数据 JSON
     * @return 元数据对象；为空或非法时返回空对象
     */
    public SchemaReleaseMeta parseMeta(String metaJson) {
        if (metaJson == null || metaJson.isBlank()) {
            return new SchemaReleaseMeta();
        }
        try {
            return objectMapper.readValue(metaJson, SchemaReleaseMeta.class);
        } catch (Exception e) {
            return new SchemaReleaseMeta();
        }
    }

    /**
     * 计算两个 Schema JSON 的结构差异。
     *
     * @param fromJson 旧 Schema JSON
     * @param toJson 新 Schema JSON
     * @param fromVersion 旧版本号
     * @param toVersion 新版本号
     * @return 差异结果
     */
    public SchemaDiffDTO diffJson(String fromJson, String toJson, int fromVersion, int toVersion) {
        List<SchemaDiffChangeDTO> changes = new ArrayList<>();
        try {
            JsonNode fromNode = objectMapper.readTree(fromJson);
            JsonNode toNode = objectMapper.readTree(toJson);
            diffNode(fromNode, toNode, "", changes);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "Schema 差异计算失败: " + e.getMessage());
        }
        return SchemaDiffDTO.builder()
                .fromVersion(fromVersion)
                .toVersion(toVersion)
                .changes(changes)
                .build();
    }

    /**
     * 递归比较两个 JSON 节点并记录差异。
     *
     * @param from 旧节点
     * @param to 新节点
     * @param path 当前路径
     * @param changes 差异收集列表
     */
    private void diffNode(JsonNode from, JsonNode to, String path, List<SchemaDiffChangeDTO> changes) {
        if (from == null && to == null) {
            return;
        }
        if (from == null) {
            changes.add(SchemaDiffChangeDTO.builder()
                    .path(path)
                    .changeType("ADDED")
                    .to(to)
                    .build());
            return;
        }
        if (to == null) {
            changes.add(SchemaDiffChangeDTO.builder()
                    .path(path)
                    .changeType("REMOVED")
                    .from(from)
                    .build());
            return;
        }
        if (from.isObject() && to.isObject()) {
            Set<String> fieldNames = new HashSet<>();
            Iterator<String> fromFields = from.fieldNames();
            while (fromFields.hasNext()) {
                fieldNames.add(fromFields.next());
            }
            Iterator<String> toFields = to.fieldNames();
            while (toFields.hasNext()) {
                fieldNames.add(toFields.next());
            }
            for (String field : fieldNames) {
                diffNode(from.get(field), to.get(field), childPath(path, field), changes);
            }
            return;
        }
        if (from.isArray() && to.isArray()) {
            int max = Math.max(from.size(), to.size());
            for (int i = 0; i < max; i++) {
                diffNode(from.get(i), to.get(i), path + "[" + i + "]", changes);
            }
            return;
        }
        if (!from.equals(to)) {
            changes.add(SchemaDiffChangeDTO.builder()
                    .path(path)
                    .changeType("CHANGED")
                    .from(from)
                    .to(to)
                    .build());
        }
    }

    /**
     * 拼接对象字段路径。
     *
     * @param parent 父路径
     * @param field 字段名
     * @return 子路径
     */
    private String childPath(String parent, String field) {
        return parent == null || parent.isEmpty() ? field : parent + "." + field;
    }

    /**
     * 快照实体转摘要 DTO。
     *
     * @param entity 快照实体
     * @return 摘要 DTO
     */
    private SchemaReleaseSummaryDTO toSummary(SchemaReleaseEntity entity) {
        return SchemaReleaseSummaryDTO.builder()
                .releaseVersion(entity.getReleaseVersion())
                .status(entity.getStatus())
                .publishedBy(entity.getPublishedBy())
                .publishedTime(entity.getPublishedTime())
                .createTime(entity.getCreateTime())
                .build();
    }

    /**
     * 快照实体转详情 DTO。
     *
     * @param entity 快照实体
     * @return 详情 DTO
     */
    private SchemaReleaseDTO toDto(SchemaReleaseEntity entity) {
        return SchemaReleaseDTO.builder()
                .releaseVersion(entity.getReleaseVersion())
                .status(entity.getStatus())
                .schemaJson(entity.getSchemaJson())
                .metaJson(entity.getMetaJson())
                .publishedBy(entity.getPublishedBy())
                .publishedTime(entity.getPublishedTime())
                .createTime(entity.getCreateTime())
                .build();
    }
}
