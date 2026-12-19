package com.marvel.resource.sse;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import com.marvel.common.core.domain.R;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.marvel.common.security.utils.LoginHelper;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * SSE 控制器
 *
 * @author Lion Li
 */
@RestController
@ConditionalOnProperty(prefix = "message", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class SseController {

    private final SseEmitterSessionManager sessionManager;

    /**
     * 建立当前登录用户的 SSE 连接。
     *
     * @return SSE 发射器
     */
    @GetMapping(value = "${message.path:/resource/message}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connect(HttpServletResponse response) {
        prepareSseResponse(response);
        String tokenValue = StpUtil.getTokenValue();
        Long userId = LoginHelper.getUserId();
        return sessionManager.connect(userId, tokenValue);
    }

    /**
     * 关闭当前登录用户的 SSE 连接。
     *
     * @return 操作结果
     */
    @SaIgnore
    @GetMapping(value = "${message.path:/resource/message}/close")
    public R<Void> close() {
        String tokenValue = StpUtil.getTokenValue();
        Long userId = LoginHelper.getUserId();
        sessionManager.disconnect(userId, tokenValue);
        return R.ok();
    }

    /**
     * 设置 SSE 响应头，覆盖统一鉴权成功路径中的默认 JSON 响应类型。
     *
     * @param response 当前响应
     */
    private void prepareSseResponse(HttpServletResponse response) {
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
    }
}
