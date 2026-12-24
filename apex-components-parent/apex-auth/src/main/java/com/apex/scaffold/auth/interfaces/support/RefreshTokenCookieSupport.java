package com.apex.scaffold.auth.interfaces.support;

import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpCookie;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;

/**
 * 刷新令牌 HttpOnly Cookie 支持。
 *
 * <p>刷新令牌仅通过 HttpOnly、SameSite、Path 受限的 Cookie 在浏览器与认证中心之间流转，
 * 不再出现在登录/刷新响应 JSON 中，降低 XSS 窃取刷新令牌的风险。
 * 安全属性通过 {@code apex.auth.refresh-cookie.*} 配置，生产必须保持 {@code secure=true}。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Component
public class RefreshTokenCookieSupport {

    /** 刷新令牌 Cookie 名称。 */
    public static final String COOKIE_NAME = "apex_refresh_token";

    /** 是否要求 HTTPS 传输。 */
    private final boolean secure;

    /** SameSite 策略（默认 Strict）。 */
    private final String sameSite;

    /** Cookie 作用路径（默认 /auth/v1，覆盖登录/刷新/登出端点）。 */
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
     * 构造签发/轮换刷新令牌的 Set-Cookie 响应体。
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

    /**
     * 构造清除刷新令牌 Cookie 的 Set-Cookie 响应体（登出或刷新失败时下发）。
     *
     * @return 过期 Cookie
     */
    public ResponseCookie clearCookie() {
        return ResponseCookie.from(COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path)
                .maxAge(Duration.ZERO)
                .build();
    }

    /**
     * 从请求 Cookie 中读取刷新令牌。
     *
     * @param request 当前请求
     * @return 非空刷新令牌；不存在或空白时返回空
     */
    public Optional<String> readRefreshToken(ServerRequest request) {
        return Optional.ofNullable(request.cookies().getFirst(COOKIE_NAME))
                .map(HttpCookie::getValue)
                .filter(token -> token != null && !token.isBlank());
    }
}
