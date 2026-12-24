package com.apex.scaffold.application.service;

import com.apex.scaffold.application.dto.admin.GenFieldMappingDTO;
import com.apex.scaffold.application.dto.admin.GenIssueDTO;
import com.apex.scaffold.application.dto.admin.GenPreflightResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.generator.GenTemplateEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * 代码生成向导纯函数解析与摘要辅助。
 *
 * <p>集中提供摘要计算、JSON 序列化/反序列化、配置表名与模板 ID 解析、问题项构造、
 * 字段映射规范化与模板可见性判断等无状态工具方法，供
 * {@link GeneratorRenderingSupport}、{@link GeneratorArtifactStore} 与
 * {@link GeneratorWizardService} 共用。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class GeneratorSupport {

    /** 禁止外部实例化纯函数辅助类。 */
    private GeneratorSupport() {}

    /**
     * 计算字符串摘要，空值按空串处理并截取固定长度前缀。
     *
     * @param value 待摘要字符串，可为 {@code null}
     * @return 固定长度的十六进制摘要
     * @throws BusinessException 当摘要算法不可用时抛出
     */
    static String digest(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance(GeneratorWizardService.DIGEST_ALGORITHM);
            byte[] hashed = digest.digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hashed.length * 2);
            for (byte item : hashed) {
                hex.append(String.format("%02x", item));
            }
            return hex.substring(0, GeneratorWizardService.DIGEST_LENGTH);
        } catch (NoSuchAlgorithmException error) {
            throw new BusinessException(ResultCode.ERROR, "摘要算法不可用");
        }
    }

    /**
     * 将对象序列化为 JSON；空值返回空串，序列化失败时回退为字符串表示。
     *
     * @param objectMapper JSON 序列化器
     * @param value 待序列化对象，可为 {@code null}
     * @return JSON 文本或回退字符串
     */
    static String toJson(ObjectMapper objectMapper, Object value) {
        if (value == null) {
            return "";
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception error) {
            return String.valueOf(value);
        }
    }

    /**
     * 解析配置中持久化的表名 JSON 列表，空值或损坏时返回空列表。
     *
     * @param objectMapper JSON 序列化器
     * @param value 持久化 JSON
     * @return 过滤空白后的表名列表
     */
    static List<String> parseTableNames(ObjectMapper objectMapper, String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            List<String> names = objectMapper.readValue(
                    value, objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
            return names.stream()
                    .filter(name -> name != null && !name.isBlank())
                    .toList();
        } catch (Exception error) {
            return List.of();
        }
    }

    /**
     * 解析配置中持久化的模板 ID JSON 列表，空值或损坏时返回空列表。
     *
     * @param objectMapper JSON 序列化器
     * @param value 持久化 JSON
     * @return 模板 ID 列表
     */
    static List<Long> parseTemplateIds(ObjectMapper objectMapper, String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(
                    value, objectMapper.getTypeFactory().constructCollectionType(List.class, Long.class));
        } catch (Exception error) {
            return List.of();
        }
    }

    /**
     * 规范化字段映射集合，保证 {@code null} 与空列表产出一致。
     *
     * @param fieldMappings 原始字段映射，可为 {@code null}
     * @return 非空字段映射列表
     */
    static List<GenFieldMappingDTO> normalizeMappings(List<GenFieldMappingDTO> fieldMappings) {
        return fieldMappings == null ? List.of() : fieldMappings;
    }

    /**
     * 构造结构化问题项。
     *
     * @param level 问题级别
     * @param code 问题编码
     * @param field 关联字段或路径
     * @param message 问题说明
     * @return 问题项
     */
    static GenIssueDTO issue(String level, String code, String field, String message) {
        return GenIssueDTO.builder()
                .level(level)
                .code(code)
                .field(field)
                .message(message)
                .build();
    }

    /**
     * 判断模板是否对指定租户可见：租户自有模板，或内置租户下的内置模板。
     *
     * @param template 模板实体
     * @param tenant 当前租户标识
     * @return 可见时返回 {@code true}
     */
    static boolean isVisible(GenTemplateEntity template, String tenant) {
        return tenant.equals(template.getTenantId())
                || (Integer.valueOf(1).equals(template.getIsBuiltin())
                        && GeneratorWizardService.BUILTIN_TENANT.equals(template.getTenantId()));
    }

    /**
     * 构造结构化预检响应。
     *
     * <p>任何 ERROR 级问题都会使 {@code ready=false}，此时预计产物数量按 0 返回。</p>
     *
     * @param tableCount 实际可读表数量
     * @param targetTableCount 目标表数量
     * @param templateCount 模板数量
     * @param issues 问题项列表
     * @return 预检响应
     */
    static GenPreflightResponse preflightResponse(
            int tableCount, int targetTableCount, int templateCount, List<GenIssueDTO> issues) {
        boolean ready = issues.stream().noneMatch(item -> GeneratorWizardService.ISSUE_ERROR.equals(item.getLevel()));
        return GenPreflightResponse.builder()
                .ready(ready)
                .issues(List.copyOf(issues))
                .tableCount(tableCount)
                .templateCount(templateCount)
                .artifactCount(ready ? targetTableCount * templateCount : 0)
                .outputRootAlias(GeneratorWizardService.OUTPUT_ROOT_ALIAS)
                .build();
    }
}
