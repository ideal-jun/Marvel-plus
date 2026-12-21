package com.marvel.resource.service;

import com.marvel.auth.api.event.SessionClosedEvent;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.resource.api.dto.PushPayloadDTO;
import com.marvel.resource.domain.SysMessage;
import com.marvel.resource.mapper.SysMessageMapper;
import com.marvel.resource.service.impl.SysMessageServiceImpl;
import com.marvel.resource.sse.MessageProperties;
import com.marvel.resource.sse.SseEmitterSessionManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class SysMessageServiceTest {
    private final SysMessageMapper mapper = mock(SysMessageMapper.class);
    private final SseEmitterSessionManager sse = mock(SseEmitterSessionManager.class);
    private final SysMessageService service = new SysMessageServiceImpl(mapper, Optional.of(sse));
    private final PushPayloadDTO payload = PushPayloadDTO.of("message", "backend", "test", null);

    @Test
    void closesOnlyTheRevokedStream() {
        var manager = new SseEmitterSessionManager(mock(ScheduledExecutorService.class), new MessageProperties());
        manager.connect(1L, "first");
        manager.connect(1L, "second");
        manager.closeSession(new SessionClosedEvent(1L, "first"));
        manager.closeSession(new SessionClosedEvent(1L, "first"));
        assertEquals(1, manager.connectionCount());
        manager.closeSession(new SessionClosedEvent(1L, "second"));
        assertEquals(0, manager.connectionCount());
    }

    @BeforeAll
    static void initializeJsonMapper() {
        try (var spring = mockStatic(SpringUtils.class)) {
            spring.when(() -> SpringUtils.getBean(JsonMapper.class)).thenReturn(JsonMapper.builder().build());
            JsonUtils.getJsonMapper();
        }
    }

    @Test
    void oversizedRecipientListDoesNotInsertOrBroadcast() {
        payload.setMessageId(123L);
        var ids = java.util.stream.LongStream.range(0, 101).map(i -> Long.MAX_VALUE - i).boxed().toList();
        assertThrows(ServiceException.class, () -> service.publishMessage(ids, payload));
        verifyNoInteractions(mapper, sse);
    }

    @Test
    void invalidCategoryNeverMarksAllMessages() {
        for (String category : List.of("", "all", "unknown")) {
            assertThrows(ServiceException.class, () -> service.readAll(1L, category));
            assertThrows(ServiceException.class, () -> service.inbox(1L, category, "unread", 1));
        }
        verifyNoInteractions(mapper);
    }

    @Test
    void invalidClearScopeOrCountsNeverTouchMessages() {
        for (String scope : List.of("", "unknown")) {
            assertThrows(ServiceException.class, () -> service.clear(1L, scope, "all", 10L, 3, 1));
        }
        assertThrows(ServiceException.class, () -> service.clear(1L, null, "all", 10L, 3, 1));
        assertThrows(ServiceException.class, () -> service.clear(1L, "all", "all", 10L, 1, 2));
        assertThrows(ServiceException.class, () -> service.clear(1L, "system", "all", 0L, 1, 0));
        assertThrows(ServiceException.class, () -> service.clear(1L, "all", "unknown", 10L, 1, 0));
        assertThrows(ServiceException.class, () -> service.clear(1L, "all", "read", 10L, 1, 1));
        assertThrows(ServiceException.class, () -> service.clear(1L, "all", "unread", 10L, 1, 0));
        verifyNoInteractions(mapper);
    }

    @Test
    void emptyRecipientsDoNotBroadcast() {
        service.publishMessage(List.of(), payload);
        verifyNoInteractions(mapper, sse);
    }

    @Test
    void deliversOnlyToRecipients() {
        when(mapper.insert(any(SysMessage.class))).thenReturn(1);
        payload.setMessageId(101L);
        service.publishMessage(List.of(1L, 2L), payload);
        verify(mapper).insert(any(SysMessage.class));
        verify(sse).sendMessage(1L, payload);
        verify(sse).sendMessage(2L, payload);
        verifyNoMoreInteractions(sse);
    }

    @Test
    void disabledSseStillStoresMessages() {
        when(mapper.insert(any(SysMessage.class))).thenReturn(1);
        payload.setMessageId(102L);
        new SysMessageServiceImpl(mapper, Optional.empty()).publishAll(payload);
        verify(mapper).insert(any(SysMessage.class));
    }

    @Test
    void failedInsertDoesNotPush() {
        payload.setMessageId(103L);
        assertThrows(ServiceException.class, () -> service.publishAll(payload));
        verifyNoInteractions(sse);
    }

    @Test
    void pushOnlyAfterCommit() throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(source.getConnection()).thenReturn(connection);
        TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        when(mapper.insert(any(SysMessage.class))).thenReturn(1);
        payload.setMessageId(104L);
        tx.executeWithoutResult(status -> {
            service.publishAll(payload);
            verify(mapper).insert(any(SysMessage.class));
            verifyNoInteractions(sse);
            status.setRollbackOnly();
        });
        verify(connection).rollback();
        verifyNoInteractions(sse);

        tx.executeWithoutResult(status -> {
            service.publishMessage(List.of(1L), payload);
            verifyNoInteractions(sse);
        });
        var order = inOrder(connection, sse);
        order.verify(connection).commit();
        order.verify(sse).sendMessage(1L, payload);
        verifyNoMoreInteractions(sse);
    }
}
