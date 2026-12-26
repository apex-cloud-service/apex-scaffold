package com.apex.scaffold.generator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * 低代码数据模型关联关系定义。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodeModel
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LowCodeRelation {

    /**
     * 关联字段编码。
     */
    private String fieldCode;

    /**
     * 目标模型编码。
     */
    private String targetModelCode;

    /**
     * 关联类型，例如 {@code many-to-one}、{@code one-to-many}。
     */
    private String relationType;

    /**
     * 目标表名（可选；目标模型不在当前导出包时显式指定）。
     */
    private String targetTable;

    /**
     * 目标展示字段（可选；many-to-one 联表展示列）。
     */
    private String targetDisplayField;
}
