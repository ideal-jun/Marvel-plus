package com.marvel.resource.infrastructure.mail;

import com.marvel.resource.infrastructure.mail.config.properties.MailProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("common-mail 功能单元测试")
class MailPropertiesTest {

    /**
     * 验证业务邮件属性能够完整转换为邮件账户，避免发送时遗漏安全和超时配置。
     */
    @Test
    @DisplayName("转换邮件账户配置")
    void shouldConfigureSmtpSender() {
        MailProperties properties = new MailProperties();
        properties.setHost("smtp.example.com");
        properties.setPort(465);
        properties.setAuth(true);
        properties.setUser("sender@example.com");
        properties.setPass("secret");
        properties.setFrom("Sender <sender@example.com>");
        properties.setStarttlsEnable(true);
        properties.setSslEnable(true);
        properties.setTimeout(5000L);
        properties.setConnectionTimeout(3000L);

        var sender = properties.createSender();
        assertEquals("smtp.example.com", sender.getHost());
        assertEquals(465, sender.getPort());
        assertEquals("sender@example.com", sender.getUsername());
        assertEquals("secret", sender.getPassword());
        var smtp = sender.getJavaMailProperties();
        assertEquals("true", smtp.getProperty("mail.smtp.auth"));
        assertEquals("true", smtp.getProperty("mail.smtp.starttls.enable"));
        assertEquals("true", smtp.getProperty("mail.smtp.ssl.enable"));
        assertEquals("5000", smtp.getProperty("mail.smtp.timeout"));
        assertEquals("3000", smtp.getProperty("mail.smtp.connectiontimeout"));
    }
}
