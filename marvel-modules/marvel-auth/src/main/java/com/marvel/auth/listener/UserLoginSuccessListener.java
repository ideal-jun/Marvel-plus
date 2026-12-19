package com.marvel.auth.listener;

import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import com.marvel.auth.api.dto.UserOnlineDTO;
import com.marvel.auth.event.UserLoginSuccessEvent;
import com.marvel.auth.service.LoginService;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.Constants;
import com.marvel.common.core.enums.PushSourceEnum;
import com.marvel.common.core.enums.PushTypeEnum;
import com.marvel.common.core.utils.DateUtils;
import com.marvel.common.core.utils.MessageUtils;
import com.marvel.common.core.utils.ServletUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.core.utils.ip.AddressUtils;
import com.marvel.common.redis.utils.RedisUtils;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.resource.api.MessageApi;
import com.marvel.resource.api.dto.PushPayloadDTO;
import com.marvel.system.api.AccountApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 用户登录成功监听器。
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Component
@Slf4j
public class UserLoginSuccessListener {

    private final LoginService loginService;
    private final AccountApi accountApi;

    /**
     * 登录成功后记录在线信息、登录日志与最近登录信息。
     *
     * @param event 用户登录成功事件
     */
    private final ScheduledExecutorService scheduledExecutorService;
    private final MessageApi messageApi;

    @EventListener
    public void handleLoginSuccess(UserLoginSuccessEvent event) {
        SaLoginParameter loginParameter = event.loginParameter();
        UserAgent userAgent = UserAgentUtil.parse(ServletUtils.getRequest().getHeader("User-Agent"));
        String ip = ServletUtils.getClientIP();
        String username = (String) loginParameter.getExtra(LoginHelper.USER_NAME_KEY);
        String tokenValue = event.tokenValue();

        UserOnlineDTO dto = new UserOnlineDTO();
        dto.setIpaddr(ip);
        dto.setLoginLocation(AddressUtils.getRealAddressByIP(ip));
        dto.setBrowser(userAgent.getBrowser().getName());
        dto.setOs(userAgent.getOs().getName());
        dto.setLoginTime(System.currentTimeMillis());
        dto.setTokenId(tokenValue);
        dto.setUserName(username);
        dto.setDeviceType(loginParameter.getDeviceType());
        dto.setDeptName((String) loginParameter.getExtra(LoginHelper.DEPT_NAME_KEY));
        if (loginParameter.getTimeout() == -1) {
            RedisUtils.setCacheObject(CacheNames.ONLINE_TOKEN_KEY + tokenValue, dto);
        } else {
            RedisUtils.setCacheObject(CacheNames.ONLINE_TOKEN_KEY + tokenValue, dto, Duration.ofSeconds(loginParameter.getTimeout()));
        }

        loginService.recordLoginInfo(username, Constants.LOGIN_SUCCESS, MessageUtils.message("user.login.success"));
        Long userId = (Long) loginParameter.getExtra(LoginHelper.USER_KEY);
        accountApi.updateLastLoginInfo(userId, ip);
        sendWelcomeMessage(userId);
        log.info("user doLogin, userId:{}, token:***{}", event.loginId(), StringUtils.right(tokenValue, 8));
    }

    private void sendWelcomeMessage(Long userId) {
        scheduledExecutorService.schedule(() -> {
            messageApi.publishMessage(
                List.of(userId),
                PushPayloadDTO.of(
                    PushTypeEnum.MESSAGE,
                    PushSourceEnum.BACKEND,
                    DateUtils.getTodayHour(new Date()) + "好，欢迎登录 Marvel-Plus 后台管理系统",
                    null
                )
            );
        }, 5, TimeUnit.SECONDS);
    }
}
