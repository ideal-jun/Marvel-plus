package com.marvel.system.service.impl;

import com.marvel.common.core.utils.*;
import com.marvel.common.core.utils.BeanCopies;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.helper.DataPermissionHelper;
import com.marvel.common.security.model.PostDTO;
import com.marvel.common.security.model.RoleDTO;
import com.marvel.system.api.dto.AccountDTO;
import com.marvel.system.api.dto.AccountPermissionDTO;
import com.marvel.system.domain.SysUser;
import com.marvel.system.domain.vo.*;
import com.marvel.system.mapper.SysUserMapper;
import com.marvel.system.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 提供认证所需的账户和权限信息
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysAccountServiceImpl implements SysAccountService {

    private final SysUserService userService;
    private final SysUserMapper userMapper;
    private final SysPermissionService permissionService;
    private final SysRoleService roleService;
    private final SysDeptService deptService;
    private final SysPostService postService;

    @Override
    public AccountDTO getAccountByUsername(String username) {
        SysUserVo user = userService.selectUserByUserName(username);
        if (user == null) {
            return null;
        }
        return new AccountDTO(user.getUserId(), user.getDeptId(), user.getUserName(),
            user.getNickName(), user.getUserType(), user.getStatus(), user.getPassword());
    }

    @Override
    public AccountPermissionDTO getPermissions(Long userId, Long deptId) {
        AccountPermissionDTO permissions = new AccountPermissionDTO();
        if (deptId != null) {
            Optional<SysDeptVo> deptOpt = Optional.ofNullable(deptId).map(deptService::selectDeptById);
            permissions.setDeptName(deptOpt.map(SysDeptVo::getDeptName).orElse(StringUtils.EMPTY));
            permissions.setDeptCategory(deptOpt.map(SysDeptVo::getDeptCategory).orElse(StringUtils.EMPTY));
        }
        ThreadUtils.virtualInvokeAll(() -> {
            permissions.setMenuPermission(permissionService.getMenuPermission(userId));
        }, () -> {
            permissions.setRolePermission(permissionService.getRolePermission(userId));
        }, () -> {
            List<SysRoleVo> roles = roleService.selectRolesByUserId(userId);
            List<RoleDTO> roleDtos = BeanCopies.copyList(roles, RoleDTO.class);
            permissions.setRoles(roleDtos);
            permissions.setDataScopeRoleMap(permissionService.getDataScopeRoleMap(roleDtos));
        }, () -> {
            List<SysPostVo> posts = postService.selectPostsByUserId(userId);
            permissions.setPosts(BeanCopies.copyList(posts, PostDTO.class));
        });
        return permissions;
    }

    @Override
    public void updateLastLoginInfo(Long userId, String ip) {
        SysUser sysUser = new SysUser();
        sysUser.setUserId(userId);
        sysUser.setLoginIp(ip);
        sysUser.setLoginDate(LocalDateTime.now());
        sysUser.setUpdateBy(userId);
        DataPermissionHelper.ignore(() -> userMapper.updateById(sysUser));
    }

}
