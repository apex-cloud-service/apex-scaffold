package com.apex.scaffold.infrastructure.mail;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * 邮件发送服务（C7 邮件发送）。
 *
 * <p>基于 {@link JavaMailSender} 提供文本/HTML 邮件发送能力，支持
 * 简单文本邮件与富文本（HTML）邮件，供业务场景（欢迎、重置密码、
 * 告警通知等）复用。</p>
 *
 * <p><b>配置要求</b>：{@code spring.mail.*} 配置已就绪（见 application.yml），
 * 生产环境通过环境变量注入真实 SMTP 账号；未配置时发送调用将抛异常，
 * 业务方可按需捕获降级。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 2.2.0
 * @see JavaMailSender
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MailService {

    /**
     * JavaMail 发送器提供者。
     *
     * <p>BE-074 修复：原实现以 {@code private final JavaMailSender mailSender} 强依赖注入，
     * 而 {@code JavaMailSender} 仅在宿主配置了 {@code spring.mail.host} 时才由
     * {@code MailSenderAutoConfiguration} 提供。任何装配本共享库但未启用邮件能力
     * （如 system-service、file-service）的宿主服务都会因缺少该 bean 而**整个上下文启动失败**。
     *
     * <p>改为 {@link ObjectProvider} 延迟获取：
     * <ul>
     *   <li>宿主未配置邮件时，本 bean 仍可正常注册，应用正常启动；</li>
     *   <li>真正调用发送方法时才要求发送器可用，缺失则抛出明确异常（fail-closed 语义保留在调用点）；</li>
     *   <li>既有调用方（如 auth 的 {@code MfaServiceImpl} 直接注入 {@code MailService}）签名不变。</li>
     * </ul>
     */
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    /**
     * 解析当前可用的邮件发送器。
     *
     * @return JavaMail 发送器
     * @throws IllegalStateException 宿主未配置邮件能力（缺少 {@code spring.mail.host}）
     */
    private JavaMailSender requireMailSender() {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException(
                    "邮件发送器不可用：宿主未配置 spring.mail.host，邮件能力未启用。"
                            + "如仅需启动服务而不发信，可忽略本异常；如确需发信请补齐 mail 配置。");
        }
        return sender;
    }

    /**
     * 发送简单文本邮件。
     *
     * @param to      收件人地址
     * @param subject 主题
     * @param text    正文（纯文本）
     */
    public void sendSimple(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        requireMailSender().send(message);
        log.debug("简单邮件已发送: to={}, subject={}", to, subject);
    }

    /**
     * 发送 HTML 富文本邮件。
     *
     * @param to      收件人地址
     * @param subject 主题
     * @param html    正文（HTML）
     * @throws IllegalStateException 邮件构造发生 {@link jakarta.mail.MessagingException} 时包装抛出
     * @throws org.springframework.mail.MailException 邮件发送器发生错误时透传
     */
    public void sendHtml(String to, String subject, String html) {
        try {
            JavaMailSender sender = requireMailSender();
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            sender.send(message);
            log.debug("HTML 邮件已发送: to={}, subject={}", to, subject);
        } catch (jakarta.mail.MessagingException e) {
            throw new IllegalStateException("HTML 邮件构造失败: " + e.getMessage(), e);
        }
    }
}
