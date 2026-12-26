package com.apex.scaffold.generator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * 低代码数据模型字段定义。
 *
 * <p>支持的类型：{@code string}、{@code text}、{@code number}、{@code decimal}、
 * {@code boolean}、{@code date}、{@code datetime}、{@code json}、{@code enum}。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodeModel
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LowCodeField {

    /**
     * 字段编码（物理列名，小写字母、数字、下划线）。
     */
    private String fieldCode;

    /**
     * 字段标签（业务展示名）。
     */
    private String label;

    /**
     * 字段类型。
     */
    private String type;

    /**
     * 字符串/枚举类型长度；为空时按类型取默认值（string=255，enum=64）。
     */
    private Integer length;

    /**
     * 小数位数（decimal 类型使用）；为空时默认 2。
     */
    private Integer precision;

    /**
     * 是否允许为空；仅显式 {@code false} 时生成 NOT NULL。
     */
    private Boolean nullable;

    /**
     * 默认值（字符串原样存储，数值/布尔需为合法字面量）。
     */
    private String defaultValue;

    /**
     * 枚举选项（逗号分隔，enum 类型使用）。
     */
    private String enumOptions;

    /**
     * 是否建立索引。
     */
    private Boolean indexed;

    /**
     * 排序号（升序）。
     */
    private Integer sort;
}
