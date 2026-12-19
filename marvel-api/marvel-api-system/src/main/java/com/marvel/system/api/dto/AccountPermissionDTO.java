package com.marvel.system.api.dto;

import com.marvel.common.security.model.PostDTO;
import com.marvel.common.security.model.RoleDTO;
import lombok.Data;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 登录成功后加载的权限和组织信息。 */
@Data
public class AccountPermissionDTO {

    private String deptName;
    private String deptCategory;
    private Set<String> menuPermission;
    private Set<String> rolePermission;
    private List<RoleDTO> roles;
    private Map<String, List<Long>> dataScopeRoleMap;
    private List<PostDTO> posts;
}
