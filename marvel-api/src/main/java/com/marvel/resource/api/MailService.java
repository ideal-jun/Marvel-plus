package com.marvel.resource.api;

import java.util.Set;

/** 发送纯文本业务邮件。 */
public interface MailService {

    void send(Set<String> emails, String subject, String message);

}
