package com.marvel.resource.service.impl;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.resource.infrastructure.mail.config.properties.MailProperties;
import com.marvel.resource.infrastructure.mail.core.MailBuilder;
import org.dromara.sms4j.api.SmsBlend;
import org.dromara.sms4j.api.entity.SmsResponse;
import org.dromara.sms4j.core.factory.SmsFactory;
import org.junit.jupiter.api.Test;
import com.marvel.resource.service.AsyncTaskService;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class ResourceDeliveryTest {

    @Test
    void disabledChannelsDoNotContactProviders() {
        try (var mail = mockStatic(MailBuilder.class); var sms = mockStatic(SmsFactory.class)) {
            new MailServiceImpl(mock(AsyncTaskService.class), new MailProperties()).send(Set.of("test@example.invalid"), "subject", "text");
            new SmsServiceImpl(mock(AsyncTaskService.class), new SmsServiceImpl.Settings(false, null, null, null)).send(Set.of("test"), "text");
            mail.verifyNoInteractions();
            sms.verifyNoInteractions();
        }
    }

    @Test
    void sendsMailOnlyWithRecipients() {
        MailProperties properties = new MailProperties();
        properties.setEnabled(true);
        MailServiceImpl service = new MailServiceImpl(mock(AsyncTaskService.class), properties);
        try (var mail = mockStatic(MailBuilder.class)) {
            MailBuilder builder = mock(MailBuilder.class, RETURNS_SELF);
            mail.when(MailBuilder::of).thenReturn(builder);
            service.deliver(Set.of(), "subject", "text");
            service.deliver(Set.of("test@example.invalid"), "subject", "text");
            verify(builder).to(Set.of("test@example.invalid"));
            verify(builder).subject("subject");
            verify(builder).text("text");
            verify(builder).send();
        }
    }

    @Test
    void requiresTemplateBeforeEnablingSms() {
        assertThrows(IllegalArgumentException.class, () -> new SmsServiceImpl.Settings(true, "provider", "", "notice"));
    }

    @Test
    void smsUsesConfiguredTemplateAndContinuesAfterFailure() {
        SmsServiceImpl service = new SmsServiceImpl(mock(AsyncTaskService.class), new SmsServiceImpl.Settings(true, "provider", "template", "notice"));
        try (var sms = mockStatic(SmsFactory.class)) {
            SmsBlend sender = mock(SmsBlend.class);
            sms.when(() -> SmsFactory.getSmsBlend("provider")).thenReturn(sender);
            SmsResponse ok = mock(SmsResponse.class);
            when(ok.isSuccess()).thenReturn(true);
            var params = new LinkedHashMap<>(Map.of("notice", "text"));
            when(sender.sendMessage(anyString(), eq("template"), eq(params)))
                .thenThrow(new IllegalStateException()).thenReturn(ok);
            assertThrows(ServiceException.class, () -> service.deliver(Set.of("a", "b"), "text"));
            verify(sender).sendMessage("a", "template", params);
            verify(sender).sendMessage("b", "template", params);
        }
    }
}
