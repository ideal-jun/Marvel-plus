package com.marvel.integration;

import com.marvel.auth.session.LoginWindow;
import cn.hutool.crypto.digest.BCrypt;
import com.marvel.auth.config.properties.CaptchaProperties;
import com.marvel.auth.domain.bo.PasswordLoginBo;
import com.marvel.auth.service.impl.CaptchaServiceImpl;
import com.marvel.auth.service.impl.LoginServiceImpl;
import com.marvel.auth.service.impl.SessionServiceImpl;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.GlobalConstants;
import com.marvel.common.core.exception.user.CaptchaException;
import com.marvel.common.core.exception.user.CaptchaExpireException;
import com.marvel.common.core.exception.user.UserException;
import com.marvel.system.api.AccountApi;
import com.marvel.system.api.dto.AccountDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(IsolatedDatabase.class)
class AuthenticationIntegrationTest {

    @Autowired RedissonClient redis;
    private final AccountApi accounts = mock(AccountApi.class);
    private final CaptchaProperties properties = new CaptchaProperties();
    private final LoginServiceImpl service = new LoginServiceImpl(event -> {}, accounts, new LoginWindow(), new CaptchaServiceImpl(properties));
    private final PasswordLoginBo body = new PasswordLoginBo();

    @BeforeEach
    void prepare() {
        reset(redis);
        properties.setEnable(true);
        ReflectionTestUtils.setField(service, "maxRetryCount", 2);
        ReflectionTestUtils.setField(service, "lockTime", 10);
        body.setUsername("test");
        body.setPassword("incorrect");
        body.setUuid("challenge");
        body.setCode("5");
    }

    @Test
    void wrongAndConsumedChallengesStopBeforeAccountLookup() {
        RBucket<String> captcha = mock();
        when(redis.<String>getBucket(GlobalConstants.CAPTCHA_CODE_KEY + body.getUuid())).thenReturn(captcha);
        when(captcha.getAndDelete()).thenReturn("4", (String) null);
        assertThrows(CaptchaException.class, () -> service.login(body));
        assertThrows(CaptchaExpireException.class, () -> service.login(body));
        verifyNoInteractions(accounts);
        verify(captcha, times(2)).getAndDelete();
    }

    @Test
    void retryLimitStopsFurtherAttemptsAndUnlockClearsCounter() {
        properties.setEnable(false);
        String key = CacheNames.PWD_ERR_CNT_KEY + body.getUsername();
        RBucket<Integer> counter = mock();
        when(redis.<Integer>getBucket(key)).thenReturn(counter);
        when(counter.get()).thenReturn(null, 1, 2);
        when(accounts.getAccountByUsername("test")).thenReturn(
            new AccountDTO(42L, 1L, "test", "name", "sys_user", "0", BCrypt.hashpw("correct")));

        assertEquals("user.password.retry.limit.count", assertThrows(UserException.class, () -> service.login(body)).getCode());
        assertEquals("user.password.retry.limit.exceed", assertThrows(UserException.class, () -> service.login(body)).getCode());
        body.setPassword("correct");
        assertEquals("user.password.retry.limit.exceed", assertThrows(UserException.class, () -> service.login(body)).getCode());
        verify(counter).set(1, Duration.ofMinutes(10));
        verify(counter).set(2, Duration.ofMinutes(10));
        verify(counter, never()).delete();
        verify(accounts, never()).getPermissions(any(), any());
        new SessionServiceImpl().unlock(body.getUsername());
        verify(counter).delete();
    }
}
