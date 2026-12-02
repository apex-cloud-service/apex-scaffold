package com.apex.scaffold.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * MailService 装配契约测试（BE-074 缺陷④回归）。
 *
 * <p>背景：原实现以 {@code private final JavaMailSender mailSender} 强依赖注入，
 * 而 {@code JavaMailSender} 仅在宿主配置 {@code spring.mail.host} 时由
 * {@code MailSenderAutoConfiguration} 提供。任何装配本共享库但未启用邮件能力的宿主
 * （system-service、file-service 等）都会因缺少该 bean 导致**整个上下文启动失败**。
 *
 * <p>本测试锁定修复后的两点契约：
 * <ol>
 *   <li>构造参数类型为 {@link ObjectProvider}，不再是强依赖的 {@link JavaMailSender}；</li>
 *   <li>发送器缺失时，发送方法抛出明确的 {@link IllegalStateException}（fail-closed
 *       语义下沉到调用点），而不是让应用无法启动。</li>
 * </ol>
 *
 * @author Apex Team
 */
@DisplayName("MailService 装配契约（BE-074）")
class MailServiceAssemblyContractTest {

    /**
     * 断言构造参数已改为 ObjectProvider，证明宿主缺少 JavaMailSender 时仍可创建 bean。
     *
     * @throws Exception 反射失败时抛出
     */
    @Test
    @DisplayName("构造参数为 ObjectProvider<JavaMailSender>，不再强依赖 JavaMailSender")
    void constructorShouldUseObjectProviderNotDirectDependency() throws Exception {
        Constructor<?>[] ctors = MailService.class.getDeclaredConstructors();
        assertThat(ctors).as("MailService 应有且仅有 1 个构造器").hasSize(1);

        Class<?>[] paramTypes = ctors[0].getParameterTypes();
        assertThat(paramTypes)
                .as("构造参数应为 ObjectProvider 而非 JavaMailSender（否则无 mail 配置的宿主启动失败）")
                .containsExactly(ObjectProvider.class);

        Field[] fields = MailService.class.getDeclaredFields();
        assertThat(Arrays.stream(fields).map(Field::getType))
                .as("不应存在 JavaMailSender 类型的实例字段（强依赖残留）")
                .doesNotContain(JavaMailSender.class);
        assertThat(Arrays.stream(fields).map(Field::getType))
                .as("应存在 ObjectProvider 类型的实例字段")
                .contains(ObjectProvider.class);
    }

    /**
     * 断言发送器缺失时抛出的异常信息可定位，便于运维判断是「未配置邮件」而非其他错误。
     */
    @Test
    @DisplayName("发送器缺失时抛出可定位的 IllegalStateException")
    void shouldFailClosedWithActionableMessageWhenSenderAbsent() {
        ObjectProvider<JavaMailSender> emptyProvider = new ObjectProvider<>() {
            @Override
            public JavaMailSender getObject() {
                throw new IllegalStateException("no sender");
            }

            @Override
            public JavaMailSender getObject(Object... args) {
                throw new IllegalStateException("no sender");
            }

            @Override
            public JavaMailSender getIfAvailable() {
                return null;
            }

            @Override
            public JavaMailSender getIfUnique() {
                return null;
            }
        };

        MailService service = new MailService(emptyProvider);

        assertThatThrownBy(() -> service.sendSimple("to@example.com", "s", "t"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("spring.mail.host");
    }
}
