package com.apex.scaffold.generator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 低代码数据模型定义。
 *
 * <p>描述一个低代码数据模型及其物理表、业务字段与关联关系，
 * 代码生成器为每个模型生成独立的 DDD 模块目录与 MySQL/PostgreSQL 双库迁移。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodeField
 * @see LowCodeRelation
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LowCodeModel {

    /**
     * 模型编码（小写字母、数字、下划线，用作包名与输出子目录名）。
     */
    private String code;

    /**
     * 模型名称（业务展示名）。
     */
    private String name;

    /**
     * 物理表名；为空时默认使用 {@code lc_<模型编码>}。
     */
    private String physicalTable;

    /**
     * 模型描述。
     */
    private String description;

    /**
     * 业务字段列表。
     */
    private List<LowCodeField> fields = new ArrayList<>();

    /**
     * 模型关联关系列表。
     */
    private List<LowCodeRelation> relations = new ArrayList<>();
}
