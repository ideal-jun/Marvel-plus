package com.marvel.system.api.event;

import java.util.Collection;
import java.util.List;

/** 权限变更涉及的用户，解绑后仍保留原始用户范围。 */
public record OnlineUserCleanEvent(Collection<Long> userIds, long cutoff) {
    public OnlineUserCleanEvent {
        userIds = List.copyOf(userIds);
    }

    public static OnlineUserCleanEvent byUsers(Collection<Long> userIds) {
        return new OnlineUserCleanEvent(userIds, System.currentTimeMillis());
    }
}
