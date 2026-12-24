package com.apex.scaffold.application.service;

import com.apex.scaffold.application.config.LoginProtectionProperties;
import com.apex.scaffold.application.dto.LoginRequest;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import reactor.core.publisher.Mono;

/**
 * 登录暴力破解防护守卫。
 *
 * <p>基于 Redis 计数器检查并维护客户端 IP 与用户名（或手机号）维度的登录失败次数，
 * 超过阈值后抛出 {@code LOGIN_LOCKED}；登录成功后清理失败计数，登录失败后递增计数并设置过期窗口。
 * 同时负责写入登录成功/失败日志，日志写入失败仅告警不阻断主流程。</p>
 *
 * @author Apex Team
 * @version 3.0.0
 * @since 1.0.0
 */
@Slf4j
final class LoginBruteForceGuard {

    /** Redis 登录失败 IP 计数器键前缀 */
    static final String LOGIN_FAIL_IP_PREFIX = "login:fail:ip:";

    /**
     * Redis 登录失败用户名计数器键前缀。
     *
     * <p>与用户名组合构成 Redis key，用于记录指定用户的登录失败次数。</p>
     */
    static final String LOGIN_FAIL_USERNAME_PREFIX = "login:fail:username:";

    /** Redis 响应式字符串模板，用于登录失败计数器的原子递增和过期设置。 */
    private final ReactiveStringRedisTemplate redisTemplate;

    /** 登录保护配置属性，包含失败次数阈值与时间窗口。 */
    private final LoginProtectionProperties loginProtectionProperties;

    /** 登录日志服务，用于记录每次登录尝试（成功/失败）。 */
    private final LoginLogService loginLogService;

    /**
     * 构造登录暴力破解防护守卫。
     *
     * @param redisTemplate Redis 响应式字符串模板
     * @param loginProtectionProperties 登录保护配置属性
     * @param loginLogService 登录日志服务
     */
    LoginBruteForceGuard(
            ReactiveStringRedisTemplate redisTemplate,
            LoginProtectionProperties loginProtectionProperties,
            LoginLogService loginLogService) {
        this.redisTemplate = redisTemplate;
        this.loginProtectionProperties = loginProtectionProperties;
        this.loginLogService = loginLogService;
    }

    /**
     * 构造客户端 IP 维度的登录失败计数器键。
     *
     * @param clientIp 客户端 IP
     * @return Redis 计数器键
     */
    static String ipKey(String clientIp) {
        return LOGIN_FAIL_IP_PREFIX + clientIp;
    }

    /**
     * 将 Redis 中的失败计数字符串解析为整数，格式异常时视为 0。
     *
     * @param count 计数字符串
     * @return 解析后的失败次数
     */
    int parseFailCount(String count) {
        try {
            return Integer.parseInt(count);
        } catch (NumberFormatException e) {
            log.warn("登录失败计数格式异常: {}", count);
            return 0;
        }
    }

    /**
     * 检查暴力破解防护。
     *
     * <p>基于 Redis 计数器检查客户端 IP 和用户名的登录失败次数是否超过阈值。
     * 任意一个维度超过阈值则抛出 {@link BusinessException}。</p>
     *
     * @param request 登录请求
     * @param clientIp 客户端 IP
     * @return 校验通过时完成
     * @throws BusinessException 超过失败次数限制时抛出
     */
    Mono<Void> checkBruteForce(LoginRequest request, String clientIp) {
        String ipKey = LOGIN_FAIL_IP_PREFIX + clientIp;
        String username = LoginClientInfo.resolveUsername(request);

        Mono<Void> ipCheck = redisTemplate
                .opsForValue()
                .get(ipKey)
                .flatMap(count -> {
                    try {
                        int failCount = Integer.parseInt(count);
                        if (failCount >= loginProtectionProperties.getIpMaxAttempts()) {
                            log.warn("IP登录失败次数过多, ip: {}, count: {}", clientIp, failCount);
                            return Mono.error(new BusinessException(ResultCode.LOGIN_LOCKED));
                        }
                    } catch (NumberFormatException e) {
                        log.warn("IP登录失败计数格式异常, ip: {}, count: {}", clientIp, count);
                    }
                    return Mono.empty();
                })
                .switchIfEmpty(Mono.empty())
                .then();

        if (username == null || username.isBlank()) {
            return ipCheck;
        }

        String usernameKey = LOGIN_FAIL_USERNAME_PREFIX + username;
        Mono<Void> usernameCheck = redisTemplate
                .opsForValue()
                .get(usernameKey)
                .flatMap(count -> {
                    try {
                        int failCount = Integer.parseInt(count);
                        if (failCount >= loginProtectionProperties.getUsernameMaxAttempts()) {
                            log.warn("用户名登录失败次数过多, username: {}, count: {}", username, failCount);
                            return Mono.error(new BusinessException(ResultCode.LOGIN_LOCKED));
                        }
                    } catch (NumberFormatException e) {
                        log.warn("用户名登录失败计数格式异常, username: {}, count: {}", username, count);
                    }
                    return Mono.empty();
                })
                .switchIfEmpty(Mono.empty())
                .then();

        return ipCheck.then(usernameCheck);
    }

    /**
     * 记录登录成功。
     *
     * <p>登录成功后清除 IP 和用户名的失败计数，并写入成功登录日志。</p>
     *
     * @param request 登录请求
     * @param clientIp 客户端 IP
     * @return 清理与日志记录完成信号
     */
    Mono<Void> recordLoginSuccess(LoginRequest request, String clientIp) {
        String username = LoginClientInfo.resolveUsername(request);
        Mono<Void> cleanup;
        if (Boolean.FALSE.equals(loginProtectionProperties.getEnabled())) {
            // 配置诚实性：登录保护关闭时失败计数从未写入，跳过 Redis 清理，仅记录登录日志。
            cleanup = Mono.empty();
        } else {
            String ipKey = LOGIN_FAIL_IP_PREFIX + clientIp;
            Mono<Void> deleteIp = redisTemplate.opsForValue().delete(ipKey).then();
            cleanup = username == null || username.isBlank()
                    ? deleteIp
                    : deleteIp.then(redisTemplate
                            .opsForValue()
                            .delete(LOGIN_FAIL_USERNAME_PREFIX + username)
                            .then());
        }
        return cleanup.then(
                safeRecordLoginLog(username, clientIp, request.getClientType(), request.getPlatform(), true, "登录成功"));
    }

    /**
     * 记录登录失败。
     *
     * <p>递增 IP 和用户名的失败计数并设置过期时间，同时写入失败登录日志。</p>
     *
     * @param request 登录请求
     * @param clientIp 客户端 IP
     * @return 计数与日志记录完成信号
     */
    Mono<Void> recordLoginFailure(LoginRequest request, String clientIp) {
        String username = LoginClientInfo.resolveUsername(request);
        Mono<Void> counters;
        if (Boolean.FALSE.equals(loginProtectionProperties.getEnabled())) {
            // 配置诚实性：登录保护关闭时失败计数无实际用途，跳过递增，仅记录登录日志。
            counters = Mono.empty();
        } else {
            String ipKey = LOGIN_FAIL_IP_PREFIX + clientIp;
            Duration windowSize = Duration.ofSeconds(loginProtectionProperties.getWindowSize());
            Mono<Void> incrementIp = redisTemplate
                    .opsForValue()
                    .increment(ipKey)
                    .flatMap(count -> {
                        if (count == 1) {
                            return redisTemplate.expire(ipKey, windowSize).then();
                        }
                        return Mono.empty();
                    })
                    .then();
            counters = username == null || username.isBlank()
                    ? incrementIp
                    : incrementIp.then(incrementLoginFailCount(LOGIN_FAIL_USERNAME_PREFIX + username, windowSize));
        }
        return counters.then(
                safeRecordLoginLog(username, clientIp, request.getClientType(), request.getPlatform(), false, "登录失败"));
    }

    /**
     * 递增登录失败计数并设置过期时间。
     *
     * @param key 计数器 Redis 键
     * @param windowSize 计数窗口
     * @return 递增与过期设置完成信号
     */
    private Mono<Void> incrementLoginFailCount(String key, Duration windowSize) {
        return redisTemplate
                .opsForValue()
                .increment(key)
                .flatMap(count -> {
                    if (count == 1) {
                        return redisTemplate.expire(key, windowSize).then();
                    }
                    return Mono.empty();
                })
                .then();
    }

    /**
     * 记录登录日志（失败不阻塞主流程）。
     *
     * <p>登录日志写入失败仅记录 WARN 日志，不向登录流程传播异常，
     * 保证审计能力不影响登录可用性。</p>
     *
     * @param username 登录账号
     * @param clientIp 客户端 IP
     * @param clientType 客户端类型（{@code ClientType} 编码，多端终端标识），可为 {@code null}
     * @param platform 客户端平台标识（android/ios/h5/harmony/wechat），可为 {@code null}
     * @param success 是否成功
     * @param message 登录消息
     * @return 日志记录完成信号
     */
    private Mono<Void> safeRecordLoginLog(
            String username, String clientIp, String clientType, String platform, boolean success, String message) {
        if (loginLogService == null) {
            return Mono.empty();
        }
        com.apex.scaffold.domain.model.entity.LoginLogEntity entity =
                com.apex.scaffold.domain.model.entity.LoginLogEntity.create(
                        username,
                        clientIp,
                        LoginClientInfo.resolveBrowser(),
                        LoginClientInfo.resolveOs(),
                        success,
                        message);
        entity.setClientType(clientType);
        entity.setPlatform(platform);
        return loginLogService.record(entity).onErrorResume(error -> {
            log.warn("登录日志记录失败，username: {}, error: {}", username, error.getMessage());
            return Mono.empty();
        });
    }
}
