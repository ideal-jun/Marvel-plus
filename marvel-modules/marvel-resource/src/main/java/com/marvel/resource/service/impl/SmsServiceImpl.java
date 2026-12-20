package com.marvel.resource.service.impl;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.resource.service.AsyncTaskService;
import com.marvel.resource.service.SmsService;
import java.util.LinkedHashMap;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.dromara.sms4j.api.SmsBlend;
import org.dromara.sms4j.api.entity.SmsResponse;
import org.dromara.sms4j.core.factory.SmsFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 使用独立的业务通知模板，避免误用验证码模板。 */
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(SmsServiceImpl.Settings.class)
public class SmsServiceImpl implements SmsService {

    private final AsyncTaskService tasks;
    private final Settings settings;

    @ConfigurationProperties("resource.sms")
    public record Settings(boolean enabled, String configId, String templateId, String messageParam) {
        public Settings {
            if (enabled && (StringUtils.isBlank(configId) || StringUtils.isBlank(templateId) || StringUtils.isBlank(messageParam))) {
                throw new IllegalArgumentException("启用业务短信前请配置供应商、模板 ID 和消息参数名");
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void send(Set<String> phones, String message) {
        if (settings.enabled()) {
            for (String recipient : phones) {
                tasks.enqueue(null, new AsyncTaskService.Sms(recipient, message));
            }
        }
    }

    @Override
    public void deliver(String recipient, String message) {
        if (!settings.enabled()) {
            throw new IllegalStateException("通知渠道已关闭");
        }
        SmsBlend sender = SmsFactory.getSmsBlend(settings.configId());
        if (sender == null) {
            throw new ServiceException("业务短信供应商未配置");
        }
        LinkedHashMap<String, String> params = new LinkedHashMap<>();
        params.put(settings.messageParam(), message);
        SmsResponse response = sender.sendMessage(recipient, settings.templateId(), params);
        if (response == null || !response.isSuccess()) {
            throw new ServiceException("业务短信投递失败");
        }
    }
}
