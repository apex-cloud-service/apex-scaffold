package com.apex.scaffold.office.application;

import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;

/**
 * 文档业务只使用已验证的响应式租户编码。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public final class DocumentTenant {
    /**
     * 可信租户编码格式：1-64 位字母/数字/下划线/连字符，长度与
     * {@code office_document_info.tenant_code VARCHAR(64)} 对齐。
     *
     * <p>刻意不收点号（system 侧 {@code TenantAspect} 的请求头校验允许 {@code .}）：
     * office 文档域只用该编码做等值匹配与写入，不需要点号；收紧可避免把
     * 带点号的自由文本当成合法租户写入。当前种子与部署未使用含点号租户；
     * 若未来引入，须同时放宽此处并回归 {@code DocumentInfoTenantQueryTest}。</p>
     */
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
