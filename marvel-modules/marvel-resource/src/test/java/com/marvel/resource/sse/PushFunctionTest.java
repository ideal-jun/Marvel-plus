package com.marvel.resource.sse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;

@DisplayName("SSE 功能单元测试")
class PushFunctionTest {

    @Test
    @DisplayName("旧 SSE 回调不移除重连后的新连接")
    @SuppressWarnings("unchecked")
    void shouldKeepReplacementEmitterWhenOldConnectionCompletes() {
        ScheduledExecutorService scheduler = mock(ScheduledExecutorService.class);
        SseEmitterSessionManager manager = new SseEmitterSessionManager(scheduler, new MessageProperties());
        Map<Long, Map<String, SseEmitter>> sessions =
            (Map<Long, Map<String, SseEmitter>>) ReflectionTestUtils.getField(manager, "sessions");
        long userId = 999_999L;
        String token = "replacement-test";
        SseEmitter oldEmitter = new SseEmitter();
        SseEmitter newEmitter = new SseEmitter();
        sessions.put(userId, new ConcurrentHashMap<>(Map.of(token, newEmitter)));
        try {
            ReflectionTestUtils.invokeMethod(manager, "removeEmitter", userId, token, oldEmitter);
            assertEquals(newEmitter, sessions.get(userId).get(token));

            ReflectionTestUtils.invokeMethod(manager, "removeEmitter", userId, token, newEmitter);
            assertFalse(sessions.containsKey(userId));
        } finally {
            sessions.remove(userId);
        }
    }
}
