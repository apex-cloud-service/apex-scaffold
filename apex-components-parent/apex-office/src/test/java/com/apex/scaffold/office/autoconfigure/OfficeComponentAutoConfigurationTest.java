package com.apex.scaffold.office.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.ComponentScan;

/**
 * Office 组件自动装配开关结构守护（ADR-002 方案乙）。
 *
 * <p>验证 {@code interfaces-enabled} 子开关已由空实现转为真实扫描：协议层配置类存在
 * {@code @ComponentScan("com.apex.scaffold.office.interfaces")} 且受
 * {@code apex.component.office.interfaces-enabled} 条件控制（缺省 true）。
 * 开关关闭后的装配差异由运行模块集成测试验证。</p>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@DisplayName("Office 组件 interfaces-enabled 开关结构")
class OfficeComponentAutoConfigurationTest {

    @Test
    @DisplayName("协议层配置类真实扫描 interfaces 包并受开关条件控制")
    void interfacesConfigurationScansAndHonorsSwitch() {
        Class<?> nested = loadNested();
        ComponentScan scan = nested.getAnnotation(ComponentScan.class);
        assertThat(scan).isNotNull();
        assertThat(scan.basePackages()).contains("com.apex.scaffold.office.interfaces");
        ConditionalOnProperty condition = nested.getAnnotation(ConditionalOnProperty.class);
        assertThat(condition).isNotNull();
        assertThat(condition.prefix()).isEqualTo("apex.component.office");
        assertThat(condition.name()).contains("interfaces-enabled");
        assertThat(condition.havingValue()).isEqualTo("true");
        assertThat(condition.matchIfMissing()).isTrue();
    }

    private static Class<?> loadNested() {
        try {
            return Class.forName(
                    "com.apex.scaffold.office.autoconfigure.OfficeComponentAutoConfiguration$OfficeInterfacesConfiguration");
        } catch (ClassNotFoundException e) {
            throw new AssertionError("缺少协议层配置类（interfaces-enabled 开关未接线）", e);
        }
    }
}
