package com.apex.scaffold.application.openplatform;

import com.apex.scaffold.application.service.OAuth2ClientManagementService;
import com.apex.scaffold.domain.gateway.OpenAppRegistryGateway;
import com.apex.scaffold.domain.repository.OAuth2RegisteredClientRepository;
import com.apex.scaffold.domain.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 开放应用管理服务生产装配配置（BE-080）。
 *
 * <p>生产装配唯一入口：读取 {@code apex.open-app.registry} 配置并执行生产侧约束
 * ——system V92 之后 local 单源不可用，配置取 {@code local} 直接 fail-fast。
 * 装配走 @Bean 工厂而非构造器 {@code @Value}，使 {@link OpenAppAdminService}
 * 保持唯一构造器（Spring 唯一构造器注入），同时为 {@code forTesting} 程序化
 * 装配保留 local 取值域。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@Configuration(proxyBeanMethods = false)
public class OpenAppAdminServiceConfig {

    /**
     * 生产装配开放应用管理服务。
     *
     * @param management OAuth2 客户端管理服务
     * @param repository 已注册客户端仓储
     * @param scopeRegistry 开放平台 scope 注册表
     * @param objectMapper JSON 序列化器
     * @param authRegistry 认证服务开放应用注册网关
     * @param userRepository 用户仓储
     * @param registry 注册表实现取值（生产配置仅允许 {@code auth}）
     * @return 开放应用管理服务
     * @throws IllegalStateException 配置取 {@code local}（system V92 后不可用）
     */
    @Bean
    public OpenAppAdminService openAppAdminService(
            OAuth2ClientManagementService management,
            OAuth2RegisteredClientRepository repository,
            OpenPlatformScopeRegistry scopeRegistry,
            ObjectMapper objectMapper,
            OpenAppRegistryGateway authRegistry,
            UserRepository userRepository,
            @Value("${apex.open-app.registry:auth}") String registry) {
        // system V92 已删除 oauth2_registered_client：生产配置不允许再选 local，
        // 否则运行期只会得到 SQL 异常。forTesting 的程序化装配不受此约束。
        if (OpenAppAdminService.REGISTRY_LOCAL.equals(registry)) {
            throw new IllegalStateException(
                    "apex.open-app.registry=local 在 system V92 之后不可用（oauth2_registered_client 已删除），请使用 auth 单源");
        }
        return new OpenAppAdminService(
                management, repository, scopeRegistry, objectMapper, authRegistry, userRepository, registry);
    }
}
