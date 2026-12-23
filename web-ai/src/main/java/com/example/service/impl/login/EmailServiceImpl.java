package com.example.service.impl.login;

import com.example.service.API.loginAPI.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * 邮件服务实现类
 */
@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    private final JavaMailSender mailSender;

    @Value("${email.from}")
    private String fromEmail;

    public EmailServiceImpl(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public boolean sendVerificationCode(String email, String code) {
        String subject = "邮箱验证码";
        String content = String.format(
            "<html><body>" +
            "<h2>邮箱验证码</h2>" +
            "<p>您的验证码是：<strong style='color: red; font-size: 20px;'>%s</strong></p>" +
            "<p>该验证码 5 分钟内有效，请勿泄露给他人。</p>" +
            "</body></html>", 
            code
        );
        return sendEmail(email, subject, content);
    }

    @Override
    public boolean sendEmail(String to, String subject, String content) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(content, true); // true 表示 HTML 格式
            
            mailSender.send(message);
            logger.info("邮件发送成功：{}", to);
            return true;
        } catch (MessagingException e) {
            logger.error("邮件发送失败：{}", to, e);
            return false;
        }
    }
}
