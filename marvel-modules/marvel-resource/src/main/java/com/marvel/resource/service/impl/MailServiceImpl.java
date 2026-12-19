package com.marvel.resource.service.impl;

import com.marvel.resource.infrastructure.mail.config.properties.MailProperties;
import com.marvel.resource.infrastructure.mail.core.MailBuilder;
import com.marvel.resource.service.MailService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Set;

/** 邮件投递开关和邮件客户端由资源模块统一处理。 */
@Service
@RequiredArgsConstructor
public class MailServiceImpl implements MailService {

    private final MailProperties properties;

    @Override
    public void send(Set<String> emails, String subject, String message) {
        if (!Boolean.TRUE.equals(properties.getEnabled()) || emails.isEmpty()) {
            return;
        }
        MailBuilder.of().to(emails).subject(subject).text(message).send();
    }
}
