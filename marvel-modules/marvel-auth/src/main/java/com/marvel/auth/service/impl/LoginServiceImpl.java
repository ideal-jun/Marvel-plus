package com.marvel.auth.service.impl;

import com.marvel.auth.session.LoginWindow;
import com.marvel.common.core.exception.ServiceException;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.marvel.auth.domain.bo.PasswordLoginBo;
import com.marvel.auth.domain.vo.LoginVo;
import com.marvel.auth.service.CaptchaService;
import com.marvel.auth.service.LoginService;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.Constants;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.exception.user.CaptchaException;
import com.marvel.common.core.exception.user.CaptchaExpireException;
import com.marvel.common.core.exception.user.UserException;
import com.marvel.common.core.utils.*;
import com.marvel.common.core.utils.MessageUtils;
import com.marvel.common.log.event.LoginInfoEvent;
import com.marvel.common.redis.utils.RedisUtils;
import com.marvel.common.security.model.LoginUser;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.api.AccountApi;
import com.marvel.system.api.dto.AccountDTO;
import com.marvel.system.api.dto.AccountPermissionDTO;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * 登录校验方法
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Slf4j
@Service
public class LoginServiceImpl implements LoginService {

    private final ApplicationEventPublisher events;

    /**
     * 最大重试次数。
     */
    @Value("${user.password.maxRetryCount}")
    private Integer maxRetryCount;

    /**
     * 锁定时间。
     */
    @Value("${user.password.lockTime}")
    private Integer lockTime;

    private final AccountApi accountApi;
    private final LoginWindow window;
    private final CaptchaService captchaService;

    @Override
    public void logout() {
        try {
            LoginUser loginUser = LoginHelper.getLoginUser();
            if (ObjectUtil.isNull(loginUser)) {
                return;
            }
            recordLoginInfo(loginUser.getUsername(), Constants.LOGOUT, MessageUtils.message("user.logout.success"));
        } catch (NotLoginException ignored) {
        } finally {
            try {
                StpUtil.logout();
            } catch (NotLoginException ignored) {
            }
        }
    }

    @Override
    public void recordLoginInfo(String username, String status, String message) {
        LoginInfoEvent loginInfoEvent = new LoginInfoEvent();
        loginInfoEvent.setUsername(username);
        loginInfoEvent.setStatus(status);
        loginInfoEvent.setMessage(message);
        HttpServletRequest request = ServletUtils.getRequest();
        if (request != null) {
            loginInfoEvent.setIp(ServletUtils.getClientIP(request));
            loginInfoEvent.setUserAgent(request.getHeader("User-Agent"));
        }
        events.publishEvent(loginInfoEvent);
    }

    private LoginUser buildLoginUser(AccountDTO user) {
        LoginUser loginUser = new LoginUser();
        Long userId = user.getUserId();
        loginUser.setUserId(userId);
        loginUser.setDeptId(user.getDeptId());
        loginUser.setUsername(user.getUserName());
        loginUser.setNickname(user.getNickName());
        loginUser.setUserType(user.getUserType());
        AccountPermissionDTO permissions = accountApi.getPermissions(userId, user.getDeptId());
        loginUser.setDeptName(permissions.getDeptName());
        loginUser.setDeptCategory(permissions.getDeptCategory());
        loginUser.setMenuPermission(permissions.getMenuPermission());
        loginUser.setRolePermission(permissions.getRolePermission());
        loginUser.setRoles(permissions.getRoles());
        loginUser.setDataScopeRoleMap(permissions.getDataScopeRoleMap());
        loginUser.setPosts(permissions.getPosts());
        return loginUser;
    }

    private void checkLogin(String username, Supplier<Boolean> supplier) {
        String errorKey = CacheNames.PWD_ERR_CNT_KEY + username;
        String loginFail = Constants.LOGIN_FAIL;

        // 获取用户登录错误次数，默认为0 (可自定义限制策略 例如: key + username + ip)
        int errorNumber = ObjectUtil.defaultIfNull(RedisUtils.getCacheObject(errorKey), 0);
        // 锁定时间内登录 则踢出
        if (errorNumber >= maxRetryCount) {
            recordLoginInfo(username, loginFail, MessageUtils.message("user.password.retry.limit.exceed", maxRetryCount, lockTime));
            throw new UserException("user.password.retry.limit.exceed", maxRetryCount, lockTime);
        }

        if (supplier.get()) {
            // 错误次数递增
            errorNumber++;
            RedisUtils.setCacheObject(errorKey, errorNumber, Duration.ofMinutes(lockTime));
            // 达到规定错误次数 则锁定登录
            if (errorNumber >= maxRetryCount) {
                recordLoginInfo(username, loginFail, MessageUtils.message("user.password.retry.limit.exceed", maxRetryCount, lockTime));
                throw new UserException("user.password.retry.limit.exceed", maxRetryCount, lockTime);
            } else {
                // 未达到规定错误次数
                recordLoginInfo(username, loginFail, MessageUtils.message("user.password.retry.limit.count", errorNumber));
                throw new UserException("user.password.retry.limit.count", errorNumber);
            }
        }

        // 登录成功 清空错误次数
        RedisUtils.deleteObject(errorKey);
    }

    @Override
    public LoginVo login(PasswordLoginBo loginBody) {
        String username = loginBody.getUsername();
        String password = loginBody.getPassword();
        String code = loginBody.getCode();
        String uuid = loginBody.getUuid();

        try {
            captchaService.validate(code, uuid);
        } catch (CaptchaExpireException | CaptchaException ex) {
            String key = ex instanceof CaptchaExpireException ? "user.jcaptcha.expire" : "user.jcaptcha.error";
            recordLoginInfo(username, Constants.LOGIN_FAIL, MessageUtils.message(key));
            throw ex;
        }
        try (var attempt = window.begin()) {
            AccountDTO user = loadUserByUsername(username);
            checkLogin(username, () -> !BCrypt.checkpw(password, user.passwordHash()));
            // 此处可根据登录用户的数据不同 自行创建 loginUser
            LoginUser loginUser = buildLoginUser(user);
            loginUser.setLoginTime(attempt.start());
            SaLoginParameter model = new SaLoginParameter();
            model.setDeviceType("pc");
            // 生成token
            LoginHelper.login(loginUser, model);
            if (attempt.invalidated(user.getUserId())) {
                StpUtil.logout();
                throw new ServiceException("登录期间权限发生变化，请重新登录");
            }
        }

        LoginVo loginVo = new LoginVo();
        loginVo.setAccessToken(StpUtil.getTokenValue());
        loginVo.setExpireIn(StpUtil.getTokenTimeout());
        return loginVo;
    }

    /**
     * 按用户名加载可登录用户，并校验是否存在或被停用。
     *
     * @param username 用户名
     * @return 用户信息
     */
    private AccountDTO loadUserByUsername(String username) {
        AccountDTO user = accountApi.getAccountByUsername(username);
        if (ObjectUtil.isNull(user)) {
            log.info("登录用户：{} 不存在.", username);
            throw new UserException("user.not.exists", username);
        } else if (SystemConstants.DISABLE.equals(user.getStatus())) {
            log.info("登录用户：{} 已被停用.", username);
            throw new UserException("user.blocked", username);
        }
        return user;
    }

}
