package com.apex.scaffold.office.context;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import reactor.core.publisher.Mono;

/**
 * 日历数值租户的受信边界，不将两个不同的租户编码折叠到同一 BIGINT。
 *
 * @author Apex Team
 * @since 1.3.2
 */
public final class CalendarTenantScope {
    private CalendarTenantScope() {}

    /**
     * 在订阅时读取已认证的 Reactor 租户，不回退到线程上下文。
     *
     * @return 无损转换的日历租户 ID；缺失、溢出或非规范编码以 FORBIDDEN 失败
     */
    public static Mono<Long> requireId() {
        return Mono.deferContextual(context -> {
            Object value = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, "");
            if (!(value instanceof String code)) {
                return Mono.error(new BusinessException(ResultCode.FORBIDDEN));
            }
            try {
                long id = Long.parseLong(code);
                return Long.toString(id).equals(code)
                        ? Mono.just(id)
                        : Mono.error(new BusinessException(ResultCode.FORBIDDEN));
            } catch (NumberFormatException invalid) {
                return Mono.error(new BusinessException(ResultCode.FORBIDDEN));
            }
        });
    }
}
