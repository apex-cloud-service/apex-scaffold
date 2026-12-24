package com.apex.scaffold.application.service;

import com.apex.scaffold.application.dto.LoginRequest;

/**
 * 登录尝试的客户端信息解析工具。
 *
 * <p>提供账号维度标识解析与浏览器、操作系统标识解析等纯逻辑，
 * 供登录暴力破解防护计数与登录日志记录共用。</p>
 *
 * @author Apex Team
 * @version 3.0.0
 * @since 1.0.0
 */
final class LoginClientInfo {

    /** 禁止外部实例化客户端信息解析工具。 */
    private LoginClientInfo() {}

    /**
     * 解析浏览器信息（占位实现，可接入 UA 解析库）。
     *
     * @return 浏览器标识，当前返回固定值
     */
    static String resolveBrowser() {
        return "unknown";
    }

    /**
     * 解析操作系统信息（占位实现，可接入 UA 解析库）。
     *
     * @return 操作系统标识，当前返回固定值
     */
    static String resolveOs() {
        return "unknown";
    }

    /**
     * 解析登录尝试的账号维度标识（暴力破解防护与登录日志共用）。
     *
     * <p>多端登录方式的取值优先级：
     * <ol>
     *   <li>{@code phone} — 短信验证码类登录（WX_SMS/CL_SMS）：按手机号维度防护，
     *       防止攻击者对单手机号暴力穷举验证码</li>
     *   <li>{@code username} — 账号密码登录（PASSWORD）：按账号维度防护，
     *       防止绕过 IP 维度对单一账号的撞库尝试；同时补齐登录日志的账号字段</li>
     *   <li>{@code code} — 微信授权码类登录（WX_CODE/WX_MINI/WX_OAUTH）：
     *       授权码一次性有效，按码计数无累积意义，仅为兼容保留</li>
     * </ol>
     *
     * @param request 登录请求
     * @return 账号维度标识；无法识别时返回 {@code null}（仅保留 IP 维度防护）
     */
    static String resolveUsername(LoginRequest request) {
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            return request.getPhone();
        }
        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            return request.getUsername();
        }
        if (request.getCode() != null && !request.getCode().isBlank()) {
            return request.getCode();
        }
        return null;
    }
}
