package com.apex.scaffold.application.service;

import com.apex.scaffold.application.dto.admin.ColumnInfoDTO;
import com.apex.scaffold.application.dto.admin.GenFieldMappingDTO;
import com.apex.scaffold.application.dto.admin.GenPreviewResponse;
import com.apex.scaffold.application.dto.admin.GenTemplateCatalogDTO;
import com.apex.scaffold.application.dto.admin.TableInfoDTO;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.generator.GenConfigEntity;
import com.apex.scaffold.domain.model.generator.GenTemplateEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * 代码生成向导渲染数据模型与预览转换辅助。
 *
 * <p>负责构造模板渲染数据模型、合并字段映射覆盖、解析模板输出相对路径、
 * 将渲染结果转换为限量预览片段，以及计算绑定预览输入摘要与模板目录条目。
 * 纯内存计算，不触碰文件系统。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
final class GeneratorRenderingSupport {

    /** JSON 序列化器，用于输入摘要中字段映射的序列化。 */
    private final ObjectMapper objectMapper;

    /**
     * 构造渲染辅助。
     *
     * @param objectMapper JSON 序列化器
     */
    GeneratorRenderingSupport(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 单个模板的渲染产物。
     *
     * @param table 表渲染上下文
     * @param template 使用的模板
     * @param content 渲染后的文件内容
     * @param relativePath 相对输出根目录的路径
     */
    record RenderedFile(TableInfo table, GenTemplateEntity template, String content, String relativePath) {}

    /**
     * 单表渲染上下文：表元数据与列定义。
     *
     * @param source 表元数据（表名、注释等）
     * @param columns 列定义列表，顺序与数据库一致
     */
    record TableInfo(TableInfoDTO source, List<ColumnInfoDTO> columns) {}

    /**
     * 构造模板渲染数据模型。
     *
     * @param config 生成器配置
     * @param table 表渲染上下文
     * @return 渲染数据模型
     */
    Mono<Map<String, Object>> dataModel(GenConfigEntity config, TableInfo table) {
        Map<String, Object> model = new HashMap<>(8);
        LocalDateTime now = LocalDateTime.now();
        model.put("tableName", table.source().getTableName());
        model.put("tableComment", table.source().getTableComment());
        model.put("columns", table.columns());
        model.put("packageName", config.getPackageName());
        model.put("moduleName", config.getModuleName());
        model.put("author", config.getAuthor());
        model.put("datetime", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        model.put("date", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        return Mono.just(model);
    }

    /**
     * 合并字段映射覆盖。
     *
     * <p>未列出的列沿用元数据；{@code ignored=true} 的列从渲染数据模型中剔除；
     * 其余覆盖项只影响渲染，不改写源库结构。</p>
     *
     * @param table 表元数据
     * @param fieldMappings 字段映射列表，可为 {@code null}
     * @return 合并后的列定义列表
     */
    List<ColumnInfoDTO> applyMapping(TableInfoDTO table, List<GenFieldMappingDTO> fieldMappings) {
        Map<String, GenFieldMappingDTO.ColumnMapping> overrides = new LinkedHashMap<>();
        if (fieldMappings != null) {
            for (GenFieldMappingDTO mapping : fieldMappings) {
                if (mapping == null
                        || !Objects.equals(mapping.getTableName(), table.getTableName())
                        || mapping.getColumns() == null) {
                    continue;
                }
                for (GenFieldMappingDTO.ColumnMapping column : mapping.getColumns()) {
                    if (column != null && column.getColumnName() != null) {
                        overrides.put(column.getColumnName(), column);
                    }
                }
            }
        }
        List<ColumnInfoDTO> columns = new ArrayList<>();
        for (ColumnInfoDTO column : table.getColumns() == null ? List.<ColumnInfoDTO>of() : table.getColumns()) {
            GenFieldMappingDTO.ColumnMapping override = overrides.get(column.getColumnName());
            if (override != null && Boolean.TRUE.equals(override.getIgnored())) {
                continue;
            }
            if (override == null) {
                columns.add(column);
                continue;
            }
            columns.add(ColumnInfoDTO.builder()
                    .columnName(column.getColumnName())
                    .dataType(column.getDataType())
                    .javaType(override.getJavaType() == null ? column.getJavaType() : override.getJavaType())
                    .javaFieldName(
                            override.getJavaFieldName() == null
                                    ? column.getJavaFieldName()
                                    : override.getJavaFieldName())
                    .columnComment(
                            override.getColumnComment() == null
                                    ? column.getColumnComment()
                                    : override.getColumnComment())
                    .isPrimaryKey(column.getIsPrimaryKey())
                    .isNullable(column.getIsNullable())
                    .columnLength(column.getColumnLength())
                    .defaultValue(column.getDefaultValue())
                    .build());
        }
        return columns;
    }

    /**
     * 解析模板输出相对路径。
     *
     * <p>模板路径中的 {@code ${tableName}} 会被替换为真实表名；结果必须是任务目录内的相对路径，
     * 含绝对路径、盘符、反斜杠或 {@code ..} 的路径直接拒绝。</p>
     *
     * @param template 使用的模板
     * @param model 渲染数据模型
     * @return 相对输出路径
     * @throws BusinessException 当路径超出任务目录时抛出
     */
    String resolveRelativePath(GenTemplateEntity template, Map<String, Object> model) {
        String tableName = String.valueOf(model.get("tableName"));
        String relative = template.getTemplatePath();
        if (relative == null || relative.isBlank()) {
            relative = template.getTemplateType() + "/" + tableName
                    + (template.getFileSuffix() == null ? "" : template.getFileSuffix());
        } else {
            relative = relative.replace(GeneratorWizardService.TEMPLATE_VARIABLE, tableName);
        }
        if (GeneratorWizardService.UNSAFE_PATH.matcher(relative).find()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模板输出路径超出任务目录");
        }
        return relative;
    }

    /**
     * 将渲染产物转换为限量预览片段。
     *
     * @param file 渲染产物
     * @return 预览文件 DTO
     */
    GenPreviewResponse.GenPreviewFileDTO toPreviewFile(RenderedFile file) {
        String content = file.content();
        boolean truncated = content.length() > GeneratorWizardService.PREVIEW_SNIPPET_LIMIT;
        return GenPreviewResponse.GenPreviewFileDTO.builder()
                .tableName(file.table().source().getTableName())
                .templateId(file.template().getId())
                .templateType(file.template().getTemplateType())
                .relativePath(file.relativePath())
                .contentSize(content.getBytes(StandardCharsets.UTF_8).length)
                .lineCount((int) content.lines().count())
                .contentDigest(GeneratorSupport.digest(content))
                .contentPreview(
                        truncated ? content.substring(0, GeneratorWizardService.PREVIEW_SNIPPET_LIMIT) : content)
                .truncated(truncated)
                .build();
    }

    /**
     * 计算绑定输入摘要。
     *
     * <p>摘要覆盖配置版本（更新时间与乐观锁版本）、模板内容、字段映射与目标表集合，
     * 任一变化都会使预览令牌失效。</p>
     *
     * @param config 生成器配置
     * @param templates 本次使用的模板列表
     * @param tableNames 目标表名列表
     * @param fieldMappings 字段映射列表
     * @return 输入摘要
     */
    String inputDigest(
            GenConfigEntity config,
            List<GenTemplateEntity> templates,
            List<String> tableNames,
            List<GenFieldMappingDTO> fieldMappings) {
        StringBuilder builder = new StringBuilder(256);
        builder.append(config.getId())
                .append('|')
                .append(config.getUpdateTime())
                .append('|')
                .append(config.getLockVersion())
                .append('|');
        templates.forEach(template -> builder.append(template.getId())
                .append(':')
                .append(GeneratorSupport.digest(template.getTemplateContent()))
                .append(';'));
        builder.append('|');
        tableNames.forEach(name -> builder.append(name).append(','));
        builder.append('|').append(GeneratorSupport.toJson(objectMapper, fieldMappings));
        return GeneratorSupport.digest(builder.toString());
    }

    /**
     * 将模板实体转换为模板目录条目。
     *
     * @param template 模板实体
     * @return 模板目录条目
     */
    GenTemplateCatalogDTO toCatalog(GenTemplateEntity template) {
        boolean builtin = Integer.valueOf(1).equals(template.getIsBuiltin());
        return GenTemplateCatalogDTO.builder()
                .templateId(template.getId())
                .templateName(template.getTemplateName())
                .templateType(template.getTemplateType())
                .fileSuffix(template.getFileSuffix())
                .templatePath(template.getTemplatePath())
                .engine(GeneratorWizardService.ENGINE)
                .engineCapabilities(GeneratorWizardService.ENGINE_CAPABILITIES)
                .contentVersion(
                        template.getUpdateTime() == null
                                ? null
                                : template.getUpdateTime().toString())
                .contentSha256(GeneratorSupport.digest(template.getTemplateContent()))
                .builtin(builtin)
                .readOnly(builtin)
                .build();
    }
}
