package com.marvel.workflow.service;

import com.marvel.resource.api.MailService;
import com.marvel.resource.api.MessageService;
import com.marvel.resource.api.SmsService;
import com.marvel.system.api.domain.UserDTO;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.*;

class WorkflowNotificationTest {

    @Test
    void deliversOncePerRecipientThroughResourceContracts() {
        MessageService inbox = mock(MessageService.class);
        MailService mail = mock(MailService.class);
        SmsService sms = mock(SmsService.class);
        FlwCommonService service = new FlwCommonService(inbox, mail, sms);
        UserDTO user = new UserDTO();
        user.setUserId(1L);
        user.setEmail("test@example.invalid");
        user.setPhoneNumber("test");
        UserDTO other = new UserDTO();
        other.setUserId(1L);
        other.setPhoneNumber(" ");
        service.sendMessage(List.of("1", "2", "3"), "text", "subject", List.of(user, user, other), "/task");
        verify(inbox).publishMessage(eq(List.of(1L)), any());
        verify(mail).send(Set.of("test@example.invalid"), "subject", "text");
        verify(sms).send(Set.of("test"), "text");
    }
}
