package com.marvel.integration;

import com.marvel.auth.config.properties.CaptchaProperties;
import com.marvel.auth.domain.bo.PasswordLoginBo;
import com.marvel.auth.service.impl.CaptchaServiceImpl;
import com.marvel.auth.service.impl.LoginServiceImpl;
import com.marvel.auth.service.impl.SessionServiceImpl;
import com.marvel.auth.session.LoginWindow;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.Constants;
import com.marvel.common.core.constant.GlobalConstants;
import com.marvel.common.core.exception.user.CaptchaException;
import com.marvel.common.core.exception.user.CaptchaExpireException;
import com.marvel.common.core.exception.user.UserException;
import com.marvel.system.api.AccountApi;
import com.marvel.system.api.dto.AccountDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(IsolatedDatabase.class)
class AuthenticationIntegrationTest {

    @Autowired RedissonClient redis;
    private final AccountApi accounts = mock(AccountApi.class);
    private final CaptchaProperties properties = new CaptchaProperties();
    private final LoginServiceImpl service = new LoginServiceImpl(event -> {}, accounts, new LoginWindow(), new CaptchaServiceImpl(properties));
    private final PasswordLoginBo body = new PasswordLoginBo();

    @Test
    void acceptsExistingPasswordHash() {
        String hash = "$2a$10$g/4LEDrVw2yh2nsjXm61Qu2IA7tH8tZErgJMxFowHgyyFgDH78Ui2";
        assertTrue(BCrypt.checkpw("fixture-only", hash));
        assertFalse(BCrypt.checkpw("bad", hash));
    }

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

    private static boolean hasWave(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            if (image.getRGB(image.getWidth() / 2, y) == 0xFFC5CB8D) {
                return true;
            }
        }
        return false;
    }

    @ParameterizedTest
    @ValueSource(strings = {"math", "char"})
    void captchaReturnsPngAndStoresOneTimeAnswer(String type) throws IOException {
        properties.setType(type);
        properties.setNumberLength(1);
        properties.setCharLength(5);
        var captchas = new CaptchaServiceImpl(properties);
        RBucket<String> bucket = mock();
        when(redis.<String>getBucket(startsWith(GlobalConstants.CAPTCHA_CODE_KEY))).thenReturn(bucket);

        var challenge = captchas.generate();
        assertTrue(challenge.captchaEnabled());
        assertTrue(challenge.uuid().matches("[a-f0-9]{32}"));
        var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(challenge.img())));
        assertNotNull(image);
        assertEquals(160, image.getWidth());
        assertEquals(60, image.getHeight());
        assertTrue(hasWave(image), "字符和算式均应绘制波浪线");
        verify(redis).getBucket(GlobalConstants.CAPTCHA_CODE_KEY + challenge.uuid());
        var answer = ArgumentCaptor.forClass(String.class);
        verify(bucket).set(answer.capture(), eq(Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION)));
        String code = answer.getValue();
        assertTrue("math".equals(type) ? code.matches("[0-9]{1,2}") : code.matches("(?i)[347ACDEFHJKMNPRTUVWXY]{5}"));
        when(bucket.getAndDelete()).thenReturn(code, (String) null);
        captchas.validate(code.toLowerCase(java.util.Locale.ROOT), challenge.uuid());
        assertThrows(CaptchaExpireException.class, () -> captchas.validate(code, challenge.uuid()));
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
            new AccountDTO(42L, 1L, "test", "name", "sys_user", "0", BCrypt.hashpw("correct", BCrypt.gensalt())));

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
