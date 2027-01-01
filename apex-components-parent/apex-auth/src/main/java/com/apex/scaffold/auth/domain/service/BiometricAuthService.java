package com.apex.scaffold.auth.domain.service;

import com.apex.scaffold.auth.domain.model.BiometricAuth;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 生物识别认证服务接口
 * @author Apex Team
 * @since 1.2.0
 */
public interface BiometricAuthService {

    /**
     * 注册生物识别认证
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @param type 生物识别类型
     * @param deviceId 设备ID
     * @param deviceName 设备名称
     * @param publicKey 公钥（WebAuthn）
     * @return 注册结果
     */
    Mono<BiometricAuth> registerBiometric(
            String userId,
            String tenantId,
            BiometricAuth.BiometricType type,
            String deviceId,
            String deviceName,
            String publicKey);

    /**
     * 验证生物识别
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @param type 生物识别类型
     * @param challenge 挑战数据
     * @param signature 签名
     * @return 验证是否成功
     */
    @SuppressWarnings("PMD.AbstractMethodOrInterfaceMethodMustUseJavadocRule")
    Mono<Boolean> verifyBiometric(
            String userId, String tenantId, BiometricAuth.BiometricType type, String challenge, String signature);

    /**
     * 启用生物识别认证
     *
     * @param id 认证配置ID
     * @param operator 操作人
     * @return 启用完成信号（空完成）。
     */
    Mono<Void> enableBiometric(Long id, String operator);

    /**
     * 禁用生物识别认证
     *
     * @param id 认证配置ID
     * @param operator 操作人
     * @return 禁用完成信号（空完成）。
     */
    Mono<Void> disableBiometric(Long id, String operator);

    /**
     * 删除生物识别认证
     *
     * @param id 认证配置ID
     * @param operator 操作人
     * @return 删除完成信号（空完成）。
     */
    Mono<Void> deleteBiometric(Long id, String operator);

    /**
     * 查询用户的生物识别配置
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @return 用户的生物识别配置列表
     */
    @SuppressWarnings("PMD.AbstractMethodOrInterfaceMethodMustUseJavadocRule")
    Flux<BiometricAuth> getUserBiometrics(String userId, String tenantId);

    /**
     * 检查用户是否启用了生物识别
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @return 是否已启用
     */
    @SuppressWarnings("PMD.AbstractMethodOrInterfaceMethodMustUseJavadocRule")
    Mono<Boolean> isBiometricEnabled(String userId, String tenantId);

    /**
     * 解锁生物识别
     *
     * @param id 认证配置ID
     * @param operator 操作人
     * @return 解锁完成信号（空完成）。
     */
    Mono<Void> unlockBiometric(Long id, String operator);

    /**
     * 生成WebAuthn注册挑战
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @return 注册挑战数据
     */
    @SuppressWarnings("PMD.AbstractMethodOrInterfaceMethodMustUseJavadocRule")
    Mono<RegistrationChallenge> createRegistrationChallenge(String userId, String tenantId);

    /**
     * 生成WebAuthn认证挑战
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @return 认证挑战数据
     */
    @SuppressWarnings("PMD.AbstractMethodOrInterfaceMethodMustUseJavadocRule")
    Mono<AuthenticationChallenge> createAuthenticationChallenge(String userId, String tenantId);

    /**
     * WebAuthn 注册挑战。
     *
     * @param challenge 一次性注册挑战值
     * @param userId 挑战绑定的用户标识
     * @param timeout 挑战有效期（毫秒）
     */
    record RegistrationChallenge(String challenge, String userId, long timeout) {}

    /**
     * WebAuthn认证挑战
     *
     * @param challenge 一次性认证挑战值
     * @param timeout 挑战有效期
     */
    record AuthenticationChallenge(String challenge, long timeout) {}
}
