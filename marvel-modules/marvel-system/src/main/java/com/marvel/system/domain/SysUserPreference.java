package com.marvel.system.domain;

/** 每个用户、偏好键唯一，值以 JSON 格式保存。 */
public record SysUserPreference(Long userId, String preferenceKey, String preferenceValue) {
}
