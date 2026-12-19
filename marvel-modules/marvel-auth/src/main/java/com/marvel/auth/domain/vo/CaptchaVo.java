package com.marvel.auth.domain.vo;

/**
 * 图片验证码响应对象。
 *
 * @param captchaEnabled 是否启用验证码
 * @param uuid           验证码标识
 * @param img            Base64 图片数据
 */
public record CaptchaVo(Boolean captchaEnabled, String uuid, String img) {
}
