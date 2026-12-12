package com.apex.scaffold.office.context;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;

/**
 * 办公域可信租户编码的唯一入口。
 *
 * <p>只采用已认证请求经身份中继写入 Reactor Context 的原始租户编码，不从请求头、路径或
 * ThreadLocal 取值，也不存在 {@code default} 到数值 ID 的映射。文档、日历、审批与平台消息
 * 的租户列都是 {@code VARCHAR(64)}，这里用同一格式做等值匹配与写入。
 *
 * @author Apex Team
 * @since 1.3.2
 */
public final class TrustedTenant {

    /**
     * 可信租户编码格式：1-64 位字母、数字、下划线或连字符，长度与各表 {@code tenant_code} 列宽对齐。
     *
     * <p>刻意不收点号：办公域只用该编码做等值匹配与写入，收紧可避免把带点号的自由文本
     * 当成合法租户写入。当前种子与部署未使用含点号租户；若未来引入，须同时放宽此处并回归
     * 相关租户用例。
     */
    private static final Pattern TENANT_CODE = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private TrustedTenant() {}

    /**
     * 判断编码是否符合可信租户格式。
     *
     * @param code 待校验的租户编码
     * @return 符合格式时为 true
     */
    public static boolean isValid(String code) {
        return code != null && TENANT_CODE.matcher(code).matches();
    }

    /**
     * 从响应式上下文取原始租户编码，不从 ThreadLocal 或历史数值回退。
     *
     * @return 当前可信租户；缺失或格式无效时以 {@code FORBIDDEN} 拒绝
     */
    public static Mono<String> requireCurrent() {
        return Mono.deferContextual(context -> {
            Object value = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, "");
            String code = value instanceof String text ? text : "";
            return isValid(code) ? Mono.just(code) : Mono.error(new BusinessException(ResultCode.FORBIDDEN));
        });
    }
}
