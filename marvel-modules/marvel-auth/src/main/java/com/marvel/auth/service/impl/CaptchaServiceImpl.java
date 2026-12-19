package com.marvel.auth.service.impl;

import cn.hutool.captcha.generator.CodeGenerator;
import cn.hutool.captcha.generator.MathGenerator;
import cn.hutool.captcha.generator.RandomGenerator;
import cn.hutool.core.util.IdUtil;
import com.marvel.auth.captcha.WaveAndCircleCaptcha;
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
import lombok.RequiredArgsConstructor;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Service;

import java.awt.Font;
import java.time.Duration;

@Service
@RequiredArgsConstructor
public class CaptchaServiceImpl implements CaptchaService {

    private final CaptchaProperties captchaProperties;

    @Override
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    public CaptchaVo generate() {
        // 保存验证码信息
        String uuid = IdUtil.simpleUUID();
        String verifyKey = GlobalConstants.CAPTCHA_CODE_KEY + uuid;
        // 生成验证码
        String captchaType = captchaProperties.getType();
        CodeGenerator codeGenerator;
        if ("math".equals(captchaType)) {
            codeGenerator = new MathGenerator(captchaProperties.getNumberLength(), false);
        } else {
            codeGenerator = new RandomGenerator(captchaProperties.getCharLength());
        }
        WaveAndCircleCaptcha captcha = new WaveAndCircleCaptcha(160, 60);
        // captcha.setBackground(Color.WHITE); // 不设置就是透明底
        captcha.setFont(new Font("Arial", Font.BOLD, 45));
        captcha.setGenerator(codeGenerator);
        captcha.createCode();
        // 如果是数学验证码，使用SpEL表达式处理验证码结果
        String code = captcha.getCode();
        if ("math".equals(captchaType)) {
            ExpressionParser parser = new SpelExpressionParser();
            Expression exp = parser.parseExpression(StringUtils.remove(code, "="));
            code = exp.getValue(String.class);
        }
        RedisUtils.setCacheObject(verifyKey, code, Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION));
        return new CaptchaVo(true, uuid, captcha.getImageBase64());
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
