package com.marvel.system.api.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 本地认证专用，密码摘要不参与序列化或 Bean 属性复制。 */
@Getter
@RequiredArgsConstructor
public class AccountDTO {

    private final Long userId;
    private final Long deptId;
    private final String userName;
    private final String nickName;
    private final String userType;
    private final String status;
    @Getter(AccessLevel.NONE)
    private final transient String passwordHash;

    public String passwordHash() {
        return passwordHash;
    }
}
