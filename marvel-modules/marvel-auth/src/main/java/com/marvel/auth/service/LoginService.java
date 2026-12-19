package com.marvel.auth.service;

import com.marvel.auth.domain.bo.PasswordLoginBo;
import com.marvel.auth.domain.vo.LoginVo;

public interface LoginService {

    LoginVo login(PasswordLoginBo loginBody);

    void logout();

    void recordLoginInfo(String username, String status, String message);
}
