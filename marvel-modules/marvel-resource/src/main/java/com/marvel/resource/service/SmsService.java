package com.marvel.resource.service;

import com.marvel.resource.api.SmsApi;
import java.util.Set;

/** 短信发送服务。 */
public interface SmsService extends SmsApi {
    void deliver(Set<String> recipients, String message);
}
