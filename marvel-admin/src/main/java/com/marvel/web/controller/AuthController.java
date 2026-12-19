package com.marvel.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import com.marvel.common.core.domain.R;
import com.marvel.web.domain.model.PasswordLoginBody;
import com.marvel.common.core.enums.PushSourceEnum;
import com.marvel.common.core.enums.PushTypeEnum;
import com.marvel.common.core.utils.DateUtils;
import com.marvel.common.encrypt.annotation.ApiEncrypt;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.resource.api.MessageService;
import com.marvel.resource.api.domain.PushPayloadDTO;
import com.marvel.web.domain.vo.LoginVo;
import com.marvel.web.service.SysLoginService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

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

    private final SysLoginService loginService;
    private final ScheduledExecutorService scheduledExecutorService;
    private final MessageService messageService;

    /**
     * 登录方法
     *
     * @param body 登录信息
     * @return 结果
     */
    @ApiEncrypt
    @PostMapping("/login")
    public R<LoginVo> login(@Validated @RequestBody PasswordLoginBody body) {
        LoginVo loginVo = loginService.login(body);

        Long userId = LoginHelper.getUserId();
        scheduledExecutorService.schedule(() -> {
            messageService.publishMessage(
                List.of(userId),
                PushPayloadDTO.of(
                    PushTypeEnum.MESSAGE,
                    PushSourceEnum.BACKEND,
                    DateUtils.getTodayHour(new Date()) + "好，欢迎登录 Marvel-Plus 后台管理系统",
                    null
                )
            );
        }, 5, TimeUnit.SECONDS);
        return R.ok(loginVo);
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
