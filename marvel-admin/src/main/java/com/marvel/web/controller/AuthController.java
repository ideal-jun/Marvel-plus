package com.marvel.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.R;
import com.marvel.system.api.model.PasswordLoginBody;
import com.marvel.common.core.enums.PushSourceEnum;
import com.marvel.common.core.enums.PushTypeEnum;
import com.marvel.common.core.utils.DateUtils;
import com.marvel.common.core.utils.MessageUtils;
import com.marvel.common.core.utils.ValidatorUtils;
import com.marvel.common.encrypt.annotation.ApiEncrypt;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.common.satoken.utils.LoginHelper;
import com.marvel.resource.api.MessageService;
import com.marvel.resource.api.domain.PushPayloadDTO;
import com.marvel.system.api.model.RegisterBody;
import com.marvel.system.domain.vo.SysClientVo;
import com.marvel.system.service.SysClientService;
import com.marvel.system.service.SysConfigService;
import com.marvel.web.domain.vo.LoginVo;
import com.marvel.web.service.PasswordLoginService;
import com.marvel.web.service.SysLoginService;
import com.marvel.web.service.SysRegisterService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 认证控制器，提供登录、注册和退出能力。
 *
 * @author Lion Li
 */
@Slf4j
@SaIgnore
@RequiredArgsConstructor
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final PasswordLoginService passwordLoginService;
    private final SysLoginService loginService;
    private final SysRegisterService registerService;
    private final SysConfigService configService;
    private final SysClientService clientService;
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
    public R<LoginVo> login(@RequestBody String body) {
        PasswordLoginBody loginBody = JsonUtils.parseObject(body, PasswordLoginBody.class);
        ValidatorUtils.validate(loginBody);
        // 授权类型和客户端id
        String clientId = loginBody.getClientId();
        String grantType = loginBody.getGrantType();
        SysClientVo client = clientService.queryByClientId(clientId);
        // 仅允许已启用密码授权的客户端登录
        if (ObjectUtil.isNull(client) || !"password".equals(grantType) || !"password".equals(client.getGrantType())) {
            log.info("客户端id: {} 认证类型：{} 异常!.", clientId, grantType);
            return R.fail(MessageUtils.message("auth.grant.type.error"));
        } else if (!SystemConstants.NORMAL.equals(client.getStatus())) {
            return R.fail(MessageUtils.message("auth.grant.type.blocked"));
        }
        // 登录
        LoginVo loginVo = passwordLoginService.login(loginBody, client);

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

    /**
     * 用户注册。
     *
     * @param user 注册信息
     * @return 操作结果
     */
    @ApiEncrypt
    @PostMapping("/register")
    public R<Void> register(@Validated @RequestBody RegisterBody user) {
        if (!configService.selectRegisterEnabled()) {
            return R.fail("当前系统没有开启注册功能！");
        }
        registerService.register(user);
        return R.ok();
    }

}
