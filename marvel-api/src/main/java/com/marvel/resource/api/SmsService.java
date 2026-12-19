package com.marvel.resource.api;

import java.util.Set;

/** 使用已配置的业务通知模板发送短信。 */
public interface SmsService {

    void send(Set<String> phones, String message);

}
