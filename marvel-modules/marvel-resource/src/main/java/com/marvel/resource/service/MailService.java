package com.marvel.resource.service;

import com.marvel.resource.api.MailApi;
import java.util.Set;

/** 邮件发送服务。 */
public interface MailService extends MailApi {
    void deliver(Set<String> recipients, String subject, String message);
}
