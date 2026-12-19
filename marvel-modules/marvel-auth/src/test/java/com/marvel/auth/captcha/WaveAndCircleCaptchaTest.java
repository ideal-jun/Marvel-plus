package com.marvel.auth.captcha;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Image;

import static org.junit.jupiter.api.Assertions.*;

class WaveAndCircleCaptchaTest {

    /**
     * 验证自定义验证码仍兼容 Hutool 的验证码生命周期，并生成符合配置尺寸和字符数的图片。
     */
    @Test
    @DisplayName("生成带干扰元素的验证码")
    void shouldGenerateCaptchaThroughHutoolContract() {
        WaveAndCircleCaptcha captcha = new WaveAndCircleCaptcha(160, 60, 5, 4);

        captcha.createCode();
        Image image = captcha.getImage();

        assertEquals(5, captcha.getCode().length());
        assertEquals(160, image.getWidth(null));
        assertEquals(60, image.getHeight(null));
        assertTrue(captcha.verify(captcha.getCode()));
        assertFalse(captcha.verify("incorrect"));
    }
}
