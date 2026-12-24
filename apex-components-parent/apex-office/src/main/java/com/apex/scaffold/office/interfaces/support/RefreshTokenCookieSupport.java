package com.apex.scaffold.office.interfaces.support;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 办公平台登录刷新令牌 HttpOnly Cookie 支持。
 *
 * <p>办公平台授权回调签发的刷新令牌仅通过 HttpOnly、SameSite、Path 受限的 Cookie 下发，
 * 响应体不返回刷新令牌；安全属性通过 {@code apex.auth.refresh-cookie.*} 配置，
 * 与认证中心保持同一 Cookie 名称和路径，以便前端统一走认证中心刷新端点。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Component
public class RefreshTokenCookieSupport {

    /** 刷新令牌 Cookie 名称（与认证中心一致）。 */
    public static final String COOKIE_NAME = "apex_refresh_token";

    /** 是否要求 HTTPS 传输。 */
    private final boolean secure;

    /** SameSite 策略。 */
    private final String sameSite;

    /** Cookie 作用路径。 */
    private final String path;

    /** Cookie 有效期。 */
    private final Duration maxAge;

    /**
     * 构造刷新令牌 Cookie 支持组件。
     *
     * @param secure 是否要求 HTTPS 传输
     * @param sameSite SameSite 策略
     * @param path Cookie 作用路径
     * @param maxAgeSeconds Cookie 最长有效期（秒）
     */
    public RefreshTokenCookieSupport(
            @Value("${apex.auth.refresh-cookie.secure:true}") boolean secure,
            @Value("${apex.auth.refresh-cookie.same-site:Strict}") String sameSite,
            @Value("${apex.auth.refresh-cookie.path:/auth/v1}") String path,
            @Value("${apex.auth.refresh-cookie.max-age-seconds:604800}") long maxAgeSeconds) {
        this.secure = secure;
        this.sameSite = sameSite;
        this.path = path;
        this.maxAge = Duration.ofSeconds(maxAgeSeconds);
    }

    /**
     * 构造签发刷新令牌的 Set-Cookie 响应体。
     *
     * @param refreshToken 刷新令牌
     * @return HttpOnly Cookie
     */
    public ResponseCookie buildCookie(String refreshToken) {
        return ResponseCookie.from(COOKIE_NAME, refreshToken)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
