package com.marvel.common.web.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.concurrent.TimeUnit;

/** 仅记录匹配的路由模板，避免参数或设备令牌进入访问日志。 */
@Slf4j
public class PlusWebInvokeTimeInterceptor implements HandlerInterceptor {
    private static final String START = PlusWebInvokeTimeInterceptor.class.getName() + ".start";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (request.getAttribute(START) == null) {
            request.setAttribute(START, System.nanoTime());
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (request.getAttribute(START) instanceof Long start) {
            log.info("{} {} HTTP {} {}ms", request.getMethod(),
                request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE), response.getStatus(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }
    }
}
