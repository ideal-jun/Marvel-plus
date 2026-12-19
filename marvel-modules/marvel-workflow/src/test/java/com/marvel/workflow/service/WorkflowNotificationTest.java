package com.marvel.workflow.service;

import com.marvel.resource.api.MailApi;
import com.marvel.resource.api.MessageApi;
import com.marvel.resource.api.SmsApi;
import com.marvel.system.api.dto.UserDTO;
import com.marvel.workflow.service.impl.FlwCommonServiceImpl;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import java.util.List;
import java.util.Set;
import static org.mockito.Mockito.*;

class WorkflowNotificationTest {

    @Test
    void deliversOncePerRecipientThroughResourceContracts() {
        MessageApi inbox = mock(MessageApi.class);
        MailApi mail = mock(MailApi.class);
        SmsApi sms = mock(SmsApi.class);
        FlwCommonService service = new FlwCommonServiceImpl(inbox, mail, sms);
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

    @Test
    void rollbackSuppressesExternalDeliveryButInboxUsesCallerTransaction() throws Exception {
        DataSource source = mock(DataSource.class);
        when(source.getConnection()).thenReturn(mock(Connection.class));
        TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        MessageApi inbox = mock(MessageApi.class);
        MailApi mail = mock(MailApi.class);
        SmsApi sms = mock(SmsApi.class);
        FlwCommonService service = new FlwCommonServiceImpl(inbox, mail, sms);
        UserDTO user = new UserDTO();
        user.setUserId(1L);
        user.setEmail("test@example.invalid");
        user.setPhoneNumber("test");
        Runnable send = () -> service.sendMessage(List.of("1", "2", "3"), "text", "subject", List.of(user));
        tx.executeWithoutResult(status -> {
            send.run();
            verify(inbox).publishMessage(eq(List.of(1L)), any());
            status.setRollbackOnly();
        });
        verifyNoInteractions(mail, sms);
        tx.executeWithoutResult(status -> {
            send.run();
            verifyNoInteractions(mail, sms);
        });
        verify(mail).send(Set.of("test@example.invalid"), "subject", "text");
        verify(sms).send(Set.of("test"), "text");
    }
}
