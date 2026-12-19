package com.marvel.system.controller;

import com.marvel.auth.api.SessionApi;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.controller.monitor.SysLoginInfoController;
import com.marvel.system.domain.vo.SysUserVo;
import com.marvel.system.mapper.SysRoleMapper;
import com.marvel.system.mapper.SysUserMapper;
import com.marvel.system.service.impl.SysUserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountUnlockTest {

    @Mock SessionApi sessions;
    @Mock SysUserMapper mapper;
    @Mock SysRoleMapper roles;
    @InjectMocks SysUserServiceImpl users;
    @InjectMocks SysLoginInfoController loginInfoController;

    @Test
    void bothSelectorsUseTheSameAccountName() {
        SysUserVo user = new SysUserVo();
        user.setUserName("demo");
        when(mapper.selectVoById(42L)).thenReturn(user);
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            users.unlockUser(42L);
        }
        loginInfoController.unlock("demo");
        verify(sessions, times(2)).unlock("demo");
    }

    @Test
    void missingUserDoesNotUnlockAnyAccount() {
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            assertThrows(ServiceException.class, () -> users.unlockUser(42L));
        }
        verifyNoInteractions(sessions);
    }

    @Test
    void inaccessibleUserDoesNotUnlockAnyAccount() {
        try (var login = mockStatic(LoginHelper.class)) {
            assertThrows(ServiceException.class, () -> users.unlockUser(42L));
            verify(mapper).countUserById(42L);
            verifyNoInteractions(sessions);
        }
    }
}
