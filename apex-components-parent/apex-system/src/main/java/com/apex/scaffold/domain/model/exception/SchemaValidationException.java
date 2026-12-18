package com.apex.scaffold.domain.model.exception;

/**
 * 低代码 schema 结构校验异常。
 *
 * <p>当表单/页面 schema JSON 非法、包含未知字段、包含不可序列化的函数值，
 * 或枚举取值不在白名单内时抛出。应用层捕获后映射为
 * {@code BusinessException(ResultCode.PARAM_ERROR)}。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@lombok.Getter
public class SchemaValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 校验失败的字段路径（如 {@code form[0].control}），根节点为空字符串。 */
    private final String path;

    /**
     * 构造 schema 校验异常。
     *
     * @param path 校验失败的字段路径
     * @param message 失败原因说明
     */
    public SchemaValidationException(String path, String message) {
        super("schema 校验失败[" + path + "]: " + message);
        this.path = path;
    }
}
