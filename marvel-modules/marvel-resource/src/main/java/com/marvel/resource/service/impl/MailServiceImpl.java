package com.marvel.resource.service.impl;

import com.marvel.resource.infrastructure.mail.config.properties.MailProperties;
import com.marvel.resource.infrastructure.mail.core.MailBuilder;
import com.marvel.resource.service.AsyncTaskService;
import com.marvel.resource.service.MailService;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 邮件投递开关和邮件客户端由资源模块统一处理。 */
@Service
@RequiredArgsConstructor
public class MailServiceImpl implements MailService {

    private final AsyncTaskService tasks;
    private final MailProperties properties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void send(Set<String> emails, String subject, String message) {
        if (Boolean.TRUE.equals(properties.getEnabled())) {
            for (String recipient : emails) {
                tasks.enqueue("MAIL", null,
                    new AsyncTaskService.Payload(recipient, subject, message));
            }
        }
    }

    @Override
    public void deliver(Set<String> emails, String subject, String message) {
        if (!(Boolean.TRUE.equals(properties.getEnabled()))) {
            throw new IllegalStateException("通知渠道已关闭");
        }
        if (!Boolean.TRUE.equals(properties.getEnabled()) || emails.isEmpty()) {
            return;
        }
        MailBuilder.of().to(emails).subject(subject).text(message).send();
    }
}
