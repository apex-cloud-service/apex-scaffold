package com.apex.scaffold.office.application;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;

/** 文档业务只使用已验证的响应式租户编码。 */
public final class DocumentTenant {
    private static final Pattern TENANT_CODE = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private DocumentTenant() {}

    /**
     * 从响应式上下文取原始租户编码，不从 ThreadLocal 或历史数值回退。
     *
     * @return 当前可信租户；缺失或格式无效时拒绝
     */
    public static Mono<String> requireCurrent() {
        return Mono.deferContextual(context -> {
            String code = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, "");
            return TENANT_CODE.matcher(code).matches()
                    ? Mono.just(code)
                    : Mono.error(new BusinessException(ResultCode.FORBIDDEN));
        });
    }
}
