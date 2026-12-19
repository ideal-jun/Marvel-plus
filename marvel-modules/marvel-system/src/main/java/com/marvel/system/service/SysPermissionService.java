package com.marvel.system.service;

import com.marvel.common.core.service.PermissionService;
import com.marvel.common.security.model.RoleDTO;

import java.util.List;
import java.util.Map;

/** 用户权限服务。 */
public interface SysPermissionService extends PermissionService {

    /**
     * 按权限标识汇总具备数据权限的角色集合。
     *
     * @param roles 角色传输对象列表
     * @return key 为权限标识、value 为拥有该权限的角色主键列表
     */
    Map<String, List<Long>> getDataScopeRoleMap(List<RoleDTO> roles);
}
