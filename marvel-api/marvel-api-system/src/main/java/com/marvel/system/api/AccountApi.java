package com.marvel.system.api;

import com.marvel.system.api.dto.AccountDTO;
import com.marvel.system.api.dto.AccountPermissionDTO;

/** 仅供认证模块调用的账户契约。 */
public interface AccountApi {

    AccountDTO getAccountByUsername(String username);

    AccountPermissionDTO getPermissions(Long userId, Long deptId);

    void updateLastLoginInfo(Long userId, String ip);
}
