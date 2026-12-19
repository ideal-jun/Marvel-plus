package com.marvel.auth.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.marvel.auth.config.properties.CaptchaProperties;
import com.marvel.auth.domain.vo.CaptchaVo;
import com.marvel.auth.service.CaptchaService;
import com.marvel.common.core.domain.R;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 验证码操作处理
 *
 * @author Lion Li
 */
@SaIgnore
@Validated
@RequiredArgsConstructor
@RestController
public class CaptchaController {

    private final CaptchaService captchaService;
    private final CaptchaProperties captchaProperties;

    /**
     * 获取图片验证码。
     *
     * @return 验证码信息
     */
    @GetMapping("/auth/code")
    public R<CaptchaVo> getCode() {
        boolean captchaEnabled = captchaProperties.getEnable();
        if (!captchaEnabled) {
            return R.ok(new CaptchaVo(false, null, null));
        }
        return R.ok(captchaService.generate());
    }
}
