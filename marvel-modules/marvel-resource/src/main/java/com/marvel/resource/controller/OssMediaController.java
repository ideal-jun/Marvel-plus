package com.marvel.resource.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.marvel.common.core.domain.R;
import com.marvel.common.redis.utils.RedisUtils;
import com.marvel.resource.service.OssMediaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

/** 音视频预览。浏览器播放器无法为分段请求设置 Authorization。 */
@RestController
@RequestMapping("/resource/oss/media/{ossId}")
@RequiredArgsConstructor
public class OssMediaController {

    private final OssMediaService mediaService;

    @PostMapping("/session")
    @SaCheckPermission("system:oss:download")
    public R<Void> session(@PathVariable Long ossId, HttpServletRequest request, HttpServletResponse response) {
        mediaService.requireMedia(ossId);
        String ticket = UUID.randomUUID().toString();
        Duration lifetime = Duration.ofHours(2);
        RedisUtils.setCacheObject(MediaSessionConfig.cacheKey(ossId.toString(), ticket), StpUtil.getTokenValue(), lifetime);
        // 省略 Path，由浏览器限定在当前文件的目录，同时兼容反向代理的路径前缀。
        ResponseCookie cookie = ResponseCookie.from(MediaSessionConfig.COOKIE, ticket)
            .httpOnly(true).secure(request.isSecure()).sameSite("Strict").maxAge(lifetime).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return R.ok();
    }

    @GetMapping("/stream")
    @SaCheckPermission("system:oss:download")
    public void stream(@PathVariable Long ossId, HttpServletRequest request, HttpServletResponse response) throws IOException {
        mediaService.stream(ossId, request, response);
    }
}
