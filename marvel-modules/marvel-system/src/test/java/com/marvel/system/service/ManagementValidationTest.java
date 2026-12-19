package com.marvel.system.service;

import com.marvel.common.core.constant.HttpStatus;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.domain.bo.SysUserBo;
import com.marvel.system.mapper.SysDeptMapper;
import com.marvel.system.mapper.SysRoleMapper;
import com.marvel.system.mapper.SysUserMapper;
import com.marvel.system.service.impl.SysDeptServiceImpl;
import com.marvel.system.service.impl.SysRoleServiceImpl;
import com.marvel.system.service.impl.SysUserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ManagementValidationTest {

    @Mock SysDeptService departments;
    @Mock SysDeptMapper deptMapper;
    @Mock SysUserMapper userMapper;
    @Mock SysRoleMapper roleMapper;
    @InjectMocks SysUserServiceImpl users;
    @InjectMocks SysRoleServiceImpl roles;
    @InjectMocks SysDeptServiceImpl deptService;

    @Test
    void createAndUpdateBothRequireDepartmentAccess() {
        SysUserBo user = new SysUserBo();
        user.setDeptId(42L);
        doThrow(new ServiceException("无部门权限")).when(departments).checkDeptDataScope(42L);
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            assertThrows(ServiceException.class, () -> users.insertUser(user));
            user.setUserId(10L);
            assertThrows(ServiceException.class, () -> users.updateUser(user));
            verify(departments, times(2)).checkDeptDataScope(42L);
            verifyNoInteractions(userMapper);
        }
    }

    @Test
    void protectedRoleCannotBeGrantedOrDisabled() {
        Long id = SystemConstants.SUPER_ADMIN_ROLE_ID;
        assertThrows(ServiceException.class, () -> roles.insertAuthUsers(id, List.of(5L)));
        assertThrows(ServiceException.class, () -> roles.updateRoleStatus(id, SystemConstants.DISABLE));
        verifyNoInteractions(roleMapper);
    }

    @Test
    void defaultDepartmentDeletionRetainsWarningCode() {
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> deptService.deleteDeptById(SystemConstants.DEFAULT_DEPT_ID));
            assertEquals(HttpStatus.WARN, ex.getCode());
            verifyNoInteractions(deptMapper);
        }
    }

    @Test
    void selfDeletionIsRejectedForSingleAndBatchRequests() {
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(42L);
            assertThrows(ServiceException.class, () -> users.deleteUserById(42L));
            assertThrows(ServiceException.class, () -> users.deleteUserByIds(new Long[]{5L, 42L}));
            verifyNoInteractions(userMapper);
        }
    }
}
