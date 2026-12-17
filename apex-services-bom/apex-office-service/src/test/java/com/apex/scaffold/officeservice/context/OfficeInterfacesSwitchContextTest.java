package com.apex.scaffold.officeservice.context;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.office.application.OfficeMessageService;
import com.apex.scaffold.office.interfaces.router.OfficeRouter;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;

/**
 * 办公服务 basic Profile 下 interfaces-enabled=false 的装配差异测试。
 *
 * <p>验证 ADR-002 方案乙后开关为真开关：关闭协议层后核心应用服务仍在，
 * 但协议层 Router 不再装配（避免组合部署重复暴露 HTTP 入口）。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "security.config.encryption.key=01234567890123456789012345678901",
            "spring.cloud.gateway.enabled=false",
            "spring.autoconfigure.exclude=org.springframework.cloud.gateway.config.GatewayRedisAutoConfiguration",
            "apex.component.office.interfaces-enabled=false"
        })
@ActiveProfiles("basic")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class OfficeInterfacesSwitchContextTest {

    private final ApplicationContext context;

    @Test
    void interfacesDisabledKeepsCoreAndDropsProtocolLayer() {
        assertThat(context.getBeanNamesForType(OfficeMessageService.class)).hasSize(1);
        assertThat(context.getBeanNamesForType(OfficeRouter.class)).isEmpty();
    }
}
