package com.marvel.resource.service;

import com.marvel.resource.api.domain.PushPayloadDTO;
import com.marvel.resource.domain.SysMessage;
import com.marvel.resource.mapper.SysMessageMapper;
import com.marvel.resource.sse.SseEmitterSessionManager;
import cn.hutool.extra.spring.SpringUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import tools.jackson.databind.json.JsonMapper;
import com.marvel.common.json.utils.JsonUtils;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

class SysMessageServiceTest {
    private final SysMessageMapper mapper = mock(SysMessageMapper.class);
    private final SseEmitterSessionManager sse = mock(SseEmitterSessionManager.class);
    private final SysMessageService service = new SysMessageService(mapper, Optional.of(sse));
    private final PushPayloadDTO payload = PushPayloadDTO.of("message", "backend", "test", null);

    @BeforeAll
    static void initializeJsonMapper() {
        try (var spring = mockStatic(SpringUtil.class)) {
            spring.when(() -> SpringUtil.getBean(JsonMapper.class)).thenReturn(JsonMapper.builder().build());
            JsonUtils.getJsonMapper();
        }
    }

    @Test
    void emptyRecipientsDoNotBroadcast() {
        service.publishMessage(List.of(), payload);
        verifyNoInteractions(mapper, sse);
    }

    @Test
    void deliversOnlyToRecipients() {
        payload.setMessageId(101L);
        service.publishMessage(List.of(1L, 2L), payload);
        verify(mapper).insert(any(SysMessage.class));
        verify(sse).sendMessage(1L, payload);
        verify(sse).sendMessage(2L, payload);
        verifyNoMoreInteractions(sse);
    }

    @Test
    void disabledSseStillStoresMessages() {
        payload.setMessageId(102L);
        new SysMessageService(mapper, Optional.empty()).publishAll(payload);
        verify(mapper).insert(any(SysMessage.class));
    }
}
