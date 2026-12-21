package com.marvel.resource.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.marvel.common.redis.utils.RedisUtils;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.WebUtils;

import java.util.Map;

/** 仅为当前文件的只读播放请求恢复登录上下文，随后由常规 Sa-Token 拦截器校验登录和权限。 */
@Configuration(proxyBeanMethods = false)
public class MediaSessionConfig implements WebMvcConfigurer, HandlerInterceptor {

    static final String COOKIE = "marvel_media";

    static String cacheKey(String id, String ticket) {
        return "oss:media:" + id + ":" + ticket;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/resource/oss/media/{ossId}/stream").order(-1);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!("GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod()))
            || request.getHeader(HttpHeaders.AUTHORIZATION) != null) {
            return true;
        }
        Cookie cookie = WebUtils.getCookie(request, COOKIE);
        if (cookie != null && cookie.getValue().matches("[0-9a-f-]{36}")
            && request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables
            && variables.get("ossId") instanceof String id) {
            String token = RedisUtils.getCacheObject(cacheKey(id, cookie.getValue()));
            if (token != null) {
                StpUtil.getStpLogic().setTokenValueToStorage(token);
            }
        }
        return true;
    }
}
