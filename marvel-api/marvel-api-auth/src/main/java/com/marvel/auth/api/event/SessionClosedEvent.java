package com.marvel.auth.api.event;

/** 本地会话结束通知，仅用于关闭对应设备的长连接。 */
public record SessionClosedEvent(Long userId, String token) {
    @Override
    public String toString() {
        return "SessionClosedEvent[userId=" + userId + "]";
    }
}
