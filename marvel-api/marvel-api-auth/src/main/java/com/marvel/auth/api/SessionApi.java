package com.marvel.auth.api;

/** 登录会话管理契约。 */
public interface SessionApi {

    /** 清除指定账号的登录失败计数。 */
    void unlock(String username);
}
