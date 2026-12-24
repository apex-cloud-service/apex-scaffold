package com.apex.scaffold.infrastructure.remote.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.util.MultiValueMap;

/**
 * 远程 API multipart 表单体构建支持。
 *
 * <p>负责单文件与多文件 multipart 表单体组装，并按白名单校验文件字段名，
 * 防止调用方传入任意字段名。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class RemoteApiMultipartSupport {

    /** Python 分析服务当前支持的文件字段名。 */
    static final Set<String> SUPPORTED_FILE_FIELD_NAMES = Set.of(
            "image",
            "image_a",
            "image_b",
            "file",
            "identity_reference",
            "photo",
            "photos",
            "match_record",
            "feature_table",
            "model_json");

    private RemoteApiMultipartSupport() {}

    /**
     * 构建单文件 multipart 表单体。
     *
     * @param fileFieldName 文件对应的表单字段名
     * @param fileResource 文件资源
     * @param fileContentType 文件的 MIME 类型，可为 null
     * @param formData 额外普通表单字段，可为 null
     * @return Spring 的 {@link MultiValueMap} 格式 multipart 请求体
     */
    static MultiValueMap<String, HttpEntity<?>> buildMultipartBody(
            String fileFieldName, Resource fileResource, MediaType fileContentType, Map<String, String> formData) {
        validateFileFieldName(fileFieldName);
        if (fileResource == null) {
            throw new IllegalArgumentException("multipart文件不能为空");
        }

        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        MultipartBodyBuilder.PartBuilder filePart = builder.part(fileFieldName, fileResource);
        String filename = fileResource.getFilename();
        if (filename != null && !filename.isBlank()) {
            filePart.filename(filename);
        }
        if (fileContentType != null) {
            filePart.contentType(fileContentType);
        }
        if (formData != null) {
            formData.forEach(builder::part);
        }
        return builder.build();
    }

    /**
     * 构建多文件 multipart 表单体。
     *
     * @param fileParts 多个文件部件列表，每个部件包含字段名、资源和可选的 MIME 类型
     * @param formData 额外普通表单字段，可为 null
     * @return Spring 的 {@link MultiValueMap} 格式 multipart 请求体
     */
    static MultiValueMap<String, HttpEntity<?>> buildMultipartBody(
            List<RemoteApiClient.MultipartFilePart> fileParts, Map<String, String> formData) {
        if (fileParts == null || fileParts.isEmpty()) {
            throw new IllegalArgumentException("multipart文件不能为空");
        }

        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        for (RemoteApiClient.MultipartFilePart part : fileParts) {
            if (part == null) {
                throw new IllegalArgumentException("multipart文件part不能为空");
            }
            validateFileFieldName(part.fieldName());
            if (part.resource() == null) {
                throw new IllegalArgumentException("multipart文件不能为空");
            }
            MultipartBodyBuilder.PartBuilder filePart = builder.part(part.fieldName(), part.resource());
            String filename = part.resource().getFilename();
            if (filename != null && !filename.isBlank()) {
                filePart.filename(filename);
            }
            if (part.contentType() != null) {
                filePart.contentType(part.contentType());
            }
        }
        if (formData != null) {
            formData.forEach(builder::part);
        }
        return builder.build();
    }

    /**
     * 校验 multipart 文件字段名是否在允许的集合内。
     *
     * @param fileFieldName 待校验的文件字段名，如 "file", "photo", "image" 等
     * @throws IllegalArgumentException 如果字段名不在 {@link #SUPPORTED_FILE_FIELD_NAMES} 白名单中
     */
    static void validateFileFieldName(String fileFieldName) {
        if (!SUPPORTED_FILE_FIELD_NAMES.contains(fileFieldName)) {
            throw new IllegalArgumentException(
                    "不支持的multipart文件字段名: " + fileFieldName + ", 仅支持 " + SUPPORTED_FILE_FIELD_NAMES);
        }
    }
}
