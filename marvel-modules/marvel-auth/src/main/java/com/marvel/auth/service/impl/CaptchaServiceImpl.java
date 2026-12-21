package com.marvel.auth.service.impl;

import com.marvel.auth.captcha.WaveCaptcha;
import com.marvel.auth.config.properties.CaptchaProperties;
import com.marvel.auth.domain.vo.CaptchaVo;
import com.marvel.auth.service.CaptchaService;
import com.marvel.common.core.constant.Constants;
import com.marvel.common.core.constant.GlobalConstants;
import com.marvel.common.core.exception.user.CaptchaException;
import com.marvel.common.core.exception.user.CaptchaExpireException;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.redis.annotation.RateLimiter;
import com.marvel.common.redis.enums.LimitType;
import com.marvel.common.redis.utils.RedisUtils;
import com.pig4cloud.captcha.base.Captcha;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CaptchaServiceImpl implements CaptchaService {

    private final CaptchaProperties captchaProperties;

    @Override
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    public CaptchaVo generate() {
        Captcha captcha = "math".equals(captchaProperties.getType())
            ? WaveCaptcha.arithmetic(captchaProperties.getNumberLength())
            : WaveCaptcha.characters(captchaProperties.getCharLength());
        String image = captcha.toBase64("");
        if (image.isBlank()) {
            throw new IllegalStateException("验证码图片生成失败");
        }
        String uuid = UUID.randomUUID().toString().replace("-", "");
        RedisUtils.setCacheObject(GlobalConstants.CAPTCHA_CODE_KEY + uuid, captcha.text(),
            Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION));
        return new CaptchaVo(true, uuid, image);
    }

    @Override
    public void validate(String code, String uuid) {
        if (!captchaProperties.getEnable()) {
            return;
        }
        String key = GlobalConstants.CAPTCHA_CODE_KEY + StringUtils.blankToDefault(uuid, "");
        String captcha = RedisUtils.getClient().<String>getBucket(key).getAndDelete();
        if (captcha == null) {
            throw new CaptchaExpireException();
        }
        if (!StringUtils.equalsIgnoreCase(code, captcha)) {
            throw new CaptchaException();
        }
    }
}
