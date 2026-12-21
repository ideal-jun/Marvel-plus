package com.marvel.workflow.config;

import cn.dev33.satoken.stp.StpUtil;
import com.marvel.common.core.utils.ServletUtils;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.HandlerMapping;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

class WarmFlowConfigTest {

    @Test
    void designerSeparatesReadAndWriteAndDoesNotExposeTaskExecution() {
        var auth = new WarmFlowConfig().designerAuthHandler();
        var request = new MockHttpServletRequest();
        String mapping = HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE;
        try (var session = mockStatic(StpUtil.class); var servlet = mockStatic(ServletUtils.class)) {
            servlet.when(ServletUtils::getRequest).thenReturn(request);
            request.setMethod("GET");
            request.setAttribute(mapping, "/warm-flow/query-def/{id}");
            assertFalse(auth.isAuthorized());
            session.when(StpUtil::isLogin).thenReturn(true);
            assertFalse(auth.isAuthorized());
            session.when(() -> StpUtil.hasPermission("workflow:definition:query")).thenReturn(true);
            assertTrue(auth.isAuthorized());
            request.setAttribute(mapping, "/warm-flow/execute/load/{taskId}");
            assertFalse(auth.isAuthorized());
            request.setMethod("POST");
            request.setAttribute(mapping, "/warm-flow/save-json");
            assertFalse(auth.isAuthorized());
            session.when(() -> StpUtil.hasPermission("workflow:definition:edit")).thenReturn(true);
            assertTrue(auth.isAuthorized());
            request.setAttribute(mapping, "/warm-flow/execute/handle");
            assertFalse(auth.isAuthorized());
        }
    }
}
