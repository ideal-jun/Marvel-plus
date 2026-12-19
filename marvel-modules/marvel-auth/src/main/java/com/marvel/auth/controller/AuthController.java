package com.marvel.auth.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.marvel.auth.domain.bo.PasswordLoginBo;
import com.marvel.auth.domain.vo.LoginVo;
import com.marvel.auth.service.LoginService;
import com.marvel.common.core.domain.R;
import com.marvel.common.encrypt.annotation.ApiEncrypt;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 认证控制器，提供登录和退出能力。
 *
 * @author Lion Li
 */
@SaIgnore
@RequiredArgsConstructor
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final LoginService loginService;
    /**
     * 登录方法
     *
     * @param body 登录信息
     * @return 结果
     */
    @ApiEncrypt
    @PostMapping("/login")
    public R<LoginVo> login(@Validated @RequestBody PasswordLoginBo body) {
        return R.ok(loginService.login(body));
    }

    /**
     * 退出登录
     */
    @PostMapping("/logout")
    public R<Void> logout() {
        loginService.logout();
        return R.ok("退出成功");
    }

}
