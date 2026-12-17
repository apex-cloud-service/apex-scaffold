package com.apex.scaffold.authservice.context;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.auth.application.service.AuthenticationApplicationService;
import com.apex.scaffold.auth.interfaces.router.AuthenticationRouter;
import com.apex.scaffold.authservice.EmbeddedRedisBootTestSupport;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;

/**
 * 认证服务 basic Profile 下 interfaces-enabled=false 的装配差异测试。
 *
 * <p>验证 ADR-002 方案乙后开关为真开关：关闭协议层后核心应用服务仍在，
 * 但协议层 Router 不再装配（避免组合部署重复暴露 HTTP 入口）。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "security.encryption.key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "apex.security.data-encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "apex.security.config-encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "security.config.encryption.key=01234567890123456789012345678901",
            "apex.component.auth.interfaces-enabled=false"
        })
@ActiveProfiles("basic")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class AuthInterfacesSwitchContextTest extends EmbeddedRedisBootTestSupport {

    private final ApplicationContext context;

    @Test
    void interfacesDisabledKeepsCoreAndDropsProtocolLayer() {
        assertThat(context.getBeanNamesForType(AuthenticationApplicationService.class))
                .hasSize(1);
        assertThat(context.getBeanNamesForType(AuthenticationRouter.class)).isEmpty();
    }
}
