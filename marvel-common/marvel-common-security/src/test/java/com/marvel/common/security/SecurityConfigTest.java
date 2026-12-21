package com.marvel.common.security;

import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.security.config.properties.SecurityProperties;
import com.marvel.common.security.handler.AllUrlHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.condition.PathPatternsRequestCondition;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@DisplayName("common-security 功能单元测试")
class SecurityConfigTest {

    /**
     * 验证安全排除路径配置可以完整保存，供拦截器注册时使用。
     */
    @Test
    @DisplayName("保存安全排除路径")
    void shouldStoreSecurityExcludePaths() {
        SecurityProperties properties = new SecurityProperties();
        properties.setExcludes(new String[]{"/login", "/captcha"});

        assertArrayEquals(new String[]{"/login", "/captcha"}, properties.getExcludes());
    }

    /**
     * 验证控制器路径中的变量会归一化为通配符，并去重保存为统一鉴权 URL 列表。
     */
    @Test
    @DisplayName("收集并归一化全部控制器路径")
    void shouldCollectNormalizedControllerUrls() {
        RequestMappingHandlerMapping mapping = mock(RequestMappingHandlerMapping.class);
        RequestMappingInfo info = mock(RequestMappingInfo.class);
        PathPatternsRequestCondition condition = mock(PathPatternsRequestCondition.class);
        when(condition.getPatterns()).thenReturn(Set.of(
            PathPatternParser.defaultInstance.parse("/users/{id}"),
            PathPatternParser.defaultInstance.parse("/users/list")));
        when(info.getPathPatternsCondition()).thenReturn(condition);
        when(mapping.getHandlerMethods()).thenReturn(Map.of(info, mock(HandlerMethod.class)));

        try (var spring = mockStatic(SpringUtils.class)) {
            spring.when(() -> SpringUtils.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class))
                .thenReturn(mapping);
            AllUrlHandler handler = new AllUrlHandler();

            handler.afterPropertiesSet();

            assertEquals(Set.of("/users/*", "/users/list"), Set.copyOf(handler.getUrls()));
        }
    }

}
