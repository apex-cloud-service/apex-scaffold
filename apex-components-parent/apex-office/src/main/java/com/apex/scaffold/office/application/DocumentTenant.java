package com.apex.scaffold.office.application;

import com.apex.scaffold.office.context.TrustedTenant;
import reactor.core.publisher.Mono;

/**
 * 文档业务只使用已验证的响应式租户编码。
 *
 * <p>校验规则由 {@link TrustedTenant} 统一维护，文档、日历、审批与平台消息共用同一口径。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public final class DocumentTenant {

    private DocumentTenant() {}

    /**
     * 从响应式上下文取原始租户编码，不从 ThreadLocal 或历史数值回退。
     *
     * <p>可信租户编码为 1-64 位字母、数字、下划线或连字符，与
     * {@code office_document_info.tenant_code VARCHAR(64)} 对齐。刻意不收点号（system 侧
     * {@code TenantAspect} 的请求头校验允许 {@code .}）：office 域只用该编码做等值匹配与写入，
     * 收紧可避免把带点号的自由文本当成合法租户写入。当前种子与部署未使用含点号租户；
     * 若未来引入，须同时放宽 {@link TrustedTenant} 并回归 {@code DocumentInfoTenantQueryTest}。
     *
     * @return 当前可信租户；缺失或格式无效时拒绝
     */
    public static Mono<String> requireCurrent() {
        return TrustedTenant.requireCurrent();
    }
}
