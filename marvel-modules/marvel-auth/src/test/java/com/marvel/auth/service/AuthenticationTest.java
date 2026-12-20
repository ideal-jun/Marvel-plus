package com.marvel.auth.service;

import com.marvel.auth.session.LoginWindow;
import cn.dev33.satoken.stp.StpUtil;
import com.marvel.auth.config.properties.CaptchaProperties;
import com.marvel.auth.controller.CaptchaController;
import com.marvel.auth.domain.bo.PasswordLoginBo;
import com.marvel.auth.domain.vo.CaptchaVo;
import com.marvel.auth.service.impl.CaptchaServiceImpl;
import com.marvel.auth.service.impl.LoginServiceImpl;
import com.marvel.auth.service.impl.SessionServiceImpl;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.exception.user.UserException;
import com.marvel.common.security.model.LoginUser;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.api.AccountApi;
import com.marvel.system.api.dto.AccountDTO;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthenticationTest {

    @Test
    void disabledCaptchaSkipsGenerationAndValidation() {
        CaptchaProperties properties = new CaptchaProperties();
        properties.setEnable(false);
        CaptchaService service = new CaptchaServiceImpl(properties);
        CaptchaController controller = new CaptchaController(service, properties);
        assertEquals(new CaptchaVo(false, null, null), controller.getCode().getData());
        assertDoesNotThrow(() -> service.validate(null, null));
    }

    @Test
    void missingOrDisabledAccountCannotLoadPermissions() {
        AccountApi accounts = mock(AccountApi.class);
        CaptchaService captcha = mock(CaptchaService.class);
        LoginService service = new LoginServiceImpl(event -> {}, accounts, new LoginWindow(), captcha);
        PasswordLoginBo body = new PasswordLoginBo();
        body.setUsername("test");
        when(accounts.getAccountByUsername("test")).thenReturn(null,
            new AccountDTO(1L, 2L, "test", "Test", "sys_user", SystemConstants.DISABLE, null));

        assertThrows(UserException.class, () -> service.login(body));
        assertThrows(UserException.class, () -> service.login(body));
        verify(accounts, never()).getPermissions(any(), any());
    }

    @Test
    void userCanOnlyRemoveOwnDevice() {
        SessionService sessions = new SessionServiceImpl();
        try (var tokens = mockStatic(StpUtil.class)) {
            tokens.when(StpUtil::getLoginIdAsString).thenReturn("user-1");
            tokens.when(() -> StpUtil.getTokenValueListByLoginId("user-1")).thenReturn(List.of("mine"));
            sessions.removeMyDevice("another");
            sessions.removeMyDevice("mine");
            tokens.verify(() -> StpUtil.kickoutByTokenValue("another"), never());
            tokens.verify(() -> StpUtil.kickoutByTokenValue("mine"));
        }
    }

    @Test
    void administratorKickoutTargetsOnlyTheRequestedSession() {
        SessionService sessions = new SessionServiceImpl();
        try (var tokens = mockStatic(StpUtil.class)) {
            sessions.forceLogout("selected");
            tokens.verify(() -> StpUtil.kickoutByTokenValue("selected"));
            tokens.verifyNoMoreInteractions();
        }
    }

    @Test
    void revocationOnlyTargetsOlderSessionsOfTheChangedAccount() {
        var old = new LoginUser();
        old.setUserId(42L);
        old.setLoginTime(100L);
        var fresh = new LoginUser();
        fresh.setUserId(42L);
        fresh.setLoginTime(102L);
        try (var tokens = mockStatic(StpUtil.class);
             var users = mockStatic(LoginHelper.class)) {
            tokens.when(() -> StpUtil.getTokenValueListByLoginId("sys_user-42"))
                .thenReturn(List.of("old", "fresh"));
            users.when(() -> LoginHelper.getLoginUser("old")).thenReturn(old);
            users.when(() -> LoginHelper.getLoginUser("fresh")).thenReturn(fresh);
            new SessionServiceImpl().logoutByUsers(List.of(42L), 101L);
            tokens.verify(() -> StpUtil.logoutByTokenValue("old"));
            tokens.verify(() -> StpUtil.logoutByTokenValue("fresh"), never());
        }
    }
}
