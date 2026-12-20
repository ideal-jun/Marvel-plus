package com.marvel.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.api.event.OnlineUserCleanEvent;
import com.marvel.system.domain.SysRole;
import com.marvel.system.domain.SysRoleDept;
import com.marvel.system.domain.SysRoleMenu;
import com.marvel.system.domain.SysUserRole;
import com.marvel.system.domain.bo.SysRoleBo;
import com.marvel.system.domain.vo.SysRoleVo;
import com.marvel.system.mapper.SysRoleDeptMapper;
import com.marvel.system.mapper.SysRoleMapper;
import com.marvel.system.mapper.SysRoleMenuMapper;
import com.marvel.system.mapper.SysUserRoleMapper;
import com.marvel.system.service.SysRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 角色 业务层处理
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysRoleServiceImpl implements SysRoleService {

    private final ApplicationEventPublisher events;

    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleDeptMapper roleDeptMapper;

    @Override
    public PageResult<SysRoleVo> selectPageRoleList(SysRoleBo role, PageQuery pageQuery) {
        Page<SysRoleVo> page = roleMapper.selectPageRoleList(pageQuery.build(), this.buildQueryWrapper(role));
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<SysRoleVo> selectRoleList(SysRoleBo role) {
        return roleMapper.selectRoleList(this.buildQueryWrapper(role));
    }

    /**
     * 构造角色列表查询条件。
     *
     * @param bo 角色筛选条件
     * @return 包含名称、权限字符、状态和创建时间区间的查询包装器
     */
    private Wrapper<SysRole> buildQueryWrapper(SysRoleBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(SysRole.class)
            .eqIfPresent(SysRole::getRoleId, bo.getRoleId())
            .likeIfText(SysRole::getRoleName, bo.getRoleName())
            .eqIfText(SysRole::getStatus, bo.getStatus())
            .likeIfText(SysRole::getRoleKey, bo.getRoleKey())
            .betweenParams(SysRole::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(SysRole::getRoleSort, SysRole::getCreateTime)
            .build();
    }

    @Override
    public List<SysRoleVo> selectRolesByUserId(Long userId) {
        return roleMapper.selectRolesByUserId(userId);
    }

    @Override
    public List<SysRoleVo> selectRolesAuthByUserId(Long userId) {
        List<SysRoleVo> userRoles = roleMapper.selectRolesByUserId(userId);
        List<SysRoleVo> roles = selectRoleAll();
        // 使用HashSet提高查找效率
        Set<Long> userRoleIds = StreamUtils.toSet(userRoles, SysRoleVo::getRoleId);
        for (SysRoleVo role : roles) {
            if (userRoleIds.contains(role.getRoleId())) {
                role.setFlag(true);
            }
        }
        return roles;
    }

    @Override
    public Set<String> selectRolePermissionByUserId(Long userId) {
        List<SysRoleVo> perms = roleMapper.selectRolesByUserId(userId);
        Set<String> permsSet = new HashSet<>();
        for (SysRoleVo perm : perms) {
            if (ObjectUtil.isNotNull(perm)) {
                permsSet.addAll(StringUtils.splitList(perm.getRoleKey().trim()));
            }
        }
        return permsSet;
    }

    @Override
    public List<SysRoleVo> selectRoleAll() {
        return this.selectRoleList(new SysRoleBo());
    }

    @Override
    public List<Long> selectRoleListByUserId(Long userId) {
        List<SysRoleVo> list = roleMapper.selectRolesByUserId(userId);
        return StreamUtils.toList(list, SysRoleVo::getRoleId);
    }

    @Override
    public SysRoleVo selectRoleById(Long roleId) {
        checkRoleDataScope(roleId);
        return roleMapper.selectRoleById(roleId);
    }

    @Override
    public List<SysRoleVo> selectRoleByIds(Collection<Long> roleIds) {
        return roleMapper.selectRoleList(roleMapper.lambda()
            .eq(SysRole::getStatus, SystemConstants.NORMAL)
            .inIfNotEmpty(SysRole::getRoleId, roleIds)
            .build());
    }

    private boolean checkRoleNameUnique(SysRoleBo role) {
        boolean exist = roleMapper.lambda()
            .eq(SysRole::getRoleName, role.getRoleName())
            .neIfPresent(SysRole::getRoleId, role.getRoleId())
            .exists();
        return !exist;
    }

    private boolean checkRoleKeyUnique(SysRoleBo role) {
        boolean exist = roleMapper.lambda()
            .eq(SysRole::getRoleKey, role.getRoleKey())
            .neIfPresent(SysRole::getRoleId, role.getRoleId())
            .exists();
        return !exist;
    }

    private void checkRoleAllowed(SysRoleBo role) {
        if (ObjectUtil.isNotNull(role.getRoleId()) && SystemConstants.SUPER_ADMIN_ROLE_ID.equals(role.getRoleId())) {
            throw new ServiceException("不允许操作超级管理员角色");
        }
        String[] keys = new String[]{SystemConstants.SUPER_ADMIN_ROLE_KEY};
        // 新增不允许使用 管理员标识符
        if (ObjectUtil.isNull(role.getRoleId())
            && StringUtils.equalsAny(role.getRoleKey(), keys)) {
            throw new ServiceException("不允许使用系统内置管理员角色标识符!");
        }
        // 修改不允许修改 管理员标识符
        if (ObjectUtil.isNotNull(role.getRoleId())) {
            SysRole sysRole = roleMapper.selectById(role.getRoleId());
            // 如果标识符不相等 判断为修改了管理员标识符
            if (sysRole == null) {
                throw new ServiceException("角色不存在");
            }
            if (!StringUtils.equals(sysRole.getRoleKey(), role.getRoleKey())) {
                if (StringUtils.equalsAny(sysRole.getRoleKey(), keys)) {
                    throw new ServiceException("不允许修改系统内置管理员角色标识符!");
                } else if (StringUtils.equalsAny(role.getRoleKey(), keys)) {
                    throw new ServiceException("不允许使用系统内置管理员角色标识符!");
                }
            }
        }
    }

    private void checkRoleDataScope(Long roleId) {
        if (ObjectUtil.isNull(roleId)) {
            return;
        }
        this.checkRoleDataScope(Collections.singletonList(roleId));
    }

    private void checkRoleDataScope(Collection<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds) || LoginHelper.isSuperAdmin()) {
            return;
        }
        long count = roleMapper.selectRoleCount(roleIds);
        if (count != roleIds.size()) {
            throw new ServiceException("没有权限访问部分角色数据！");
        }
    }

    @Override
    public long countUserRoleByRoleId(Long roleId) {
        return userRoleMapper.lambda().eq(SysUserRole::getRoleId, roleId).count();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int insertRole(SysRoleBo bo) {
        validateRole(bo, "新增");
        SysRole role = MapstructUtils.convert(bo, SysRole.class);
        // 新增角色信息
        if (roleMapper.insert(role) < 1) {
            throw new ServiceException("新增角色失败");
        }
        bo.setRoleId(role.getRoleId());
        return insertRoleMenu(bo);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateRoleBaseInfo(SysRoleBo bo) {
        checkRoleAccess(bo.getRoleId());
        validateRole(bo, "修改");
        SysRole role = MapstructUtils.convert(bo, SysRole.class);

        if (SystemConstants.DISABLE.equals(role.getStatus()) && this.countUserRoleByRoleId(role.getRoleId()) > 0) {
            throw new ServiceException("角色已分配，不能禁用!");
        }
        SysRole old = roleMapper.selectById(role.getRoleId());
        int rows = roleMapper.lambda()
            .set(SysRole::getRoleKey, role.getRoleKey())
            .set(SysRole::getRoleName, role.getRoleName())
            .setIfPresent(SysRole::getRoleSort, role.getRoleSort())
            .setIfPresent(SysRole::getRemark, role.getRemark())
            .setIfPresent(SysRole::getStatus, role.getStatus())
            .eq(SysRole::getRoleId, role.getRoleId()).updateCount();
        boolean changed = !Objects.equals(old.getRoleKey(), role.getRoleKey())
            || role.getStatus() != null && !Objects.equals(old.getStatus(), role.getStatus());
        if (rows < 1) {
            throw new ServiceException("修改角色失败，请联系管理员");
        }
        return changed ? roleChanged(role.getRoleId(), rows) : rows;
    }

    @CacheEvict(cacheNames = CacheNames.SYS_ROLE_CUSTOM, key = "#bo.roleId")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateRolePermission(SysRoleBo bo) {
        checkRoleAccess(bo.getRoleId());
        checkRoleAllowed(bo);
        SysRole role = new SysRole();
        role.setRoleId(bo.getRoleId());
        role.setDataScope(bo.getDataScope());
        role.setMenuCheckStrictly(bo.getMenuCheckStrictly());
        role.setDeptCheckStrictly(bo.getDeptCheckStrictly());
        if (roleMapper.updateById(role) < 1) {
            throw new ServiceException("修改角色权限失败");
        }
        // 先清理旧菜单权限，再重建。
        roleMenuMapper.lambda().eq(SysRoleMenu::getRoleId, role.getRoleId()).delete();
        insertRoleMenu(bo);
        // 先清理旧数据权限，再按当前配置重建。
        roleDeptMapper.lambda().eq(SysRoleDept::getRoleId, role.getRoleId()).delete();
        return roleChanged(role.getRoleId(), insertRoleDept(bo));
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateRoleStatus(Long roleId, String status) {
        checkRoleAccess(roleId);
        if (SystemConstants.DISABLE.equals(status) && this.countUserRoleByRoleId(roleId) > 0) {
            throw new ServiceException("角色已分配，不能禁用!");
        }
        int rows = roleMapper.lambda()
            .set(SysRole::getStatus, status)
            .eq(SysRole::getRoleId, roleId)
            .updateCount();
        return roleChanged(roleId, rows);
    }

    /**
     * 新增角色菜单信息
     *
     * @param role 角色对象
     */
    private int insertRoleMenu(SysRoleBo role) {
        int rows = 1;
        // 新增用户与角色管理
        List<SysRoleMenu> list = new ArrayList<>();
        if (role.getMenuIds() == null) {
            throw new ServiceException("菜单授权列表不能为空");
        }
        for (Long menuId : role.getMenuIds()) {
            SysRoleMenu rm = new SysRoleMenu();
            rm.setRoleId(role.getRoleId());
            rm.setMenuId(menuId);
            list.add(rm);
        }
        if (CollUtil.isNotEmpty(list)) {
            rows = roleMenuMapper.insertBatch(list) ? list.size() : 0;
        }
        if (rows < 1) {
            throw new ServiceException("保存角色授权失败");
        }
        return rows;
    }

    /**
     * 新增角色部门信息(数据权限)
     *
     * @param role 角色对象
     */
    private int insertRoleDept(SysRoleBo role) {
        int rows = 1;
        // 新增角色与部门（数据权限）管理
        List<SysRoleDept> list = new ArrayList<>();
        if (role.getDeptIds() == null) {
            throw new ServiceException("部门授权列表不能为空");
        }
        for (Long deptId : role.getDeptIds()) {
            SysRoleDept rd = new SysRoleDept();
            rd.setRoleId(role.getRoleId());
            rd.setDeptId(deptId);
            list.add(rd);
        }
        if (CollUtil.isNotEmpty(list)) {
            rows = roleDeptMapper.insertBatch(list) ? list.size() : 0;
        }
        if (rows < 1) {
            throw new ServiceException("保存角色授权失败");
        }
        return rows;
    }

    @CacheEvict(cacheNames = CacheNames.SYS_ROLE_CUSTOM, key = "#roleId")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteRoleById(Long roleId) {
        return deleteRoleByIds(List.of(roleId));
    }

    @CacheEvict(cacheNames = CacheNames.SYS_ROLE_CUSTOM, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteRoleByIds(Collection<Long> roleIds) {
        this.checkRoleDataScope(roleIds);
        List<SysRole> roles = roleMapper.selectByIds(roleIds);
        for (SysRole role : roles) {
            checkRoleAllowed(BeanUtil.toBean(role, SysRoleBo.class));
            if (countUserRoleByRoleId(role.getRoleId()) > 0) {
                throw new ServiceException(String.format("%1$s已分配，不能删除!", role.getRoleName()));
            }
        }
        // 删除角色与菜单关联
        roleMenuMapper.lambda().in(SysRoleMenu::getRoleId, roleIds).delete();
        // 删除角色与部门关联
        roleDeptMapper.lambda().in(SysRoleDept::getRoleId, roleIds).delete();
        int deleted = roleMapper.deleteByIds(roleIds);
        if (deleted != roleIds.size()) {
            throw new ServiceException("删除角色失败");
        }
        return deleted;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteAuthUser(SysUserRole userRole) {
        return deleteAuthUsers(userRole.getRoleId(), List.of(userRole.getUserId()));
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteAuthUsers(Long roleId, Collection<Long> userIds) {
        checkRoleAccess(roleId);
        if (CollUtil.isEmpty(userIds)) {
            throw new ServiceException("请选择用户");
        }
        if (userIds.contains(LoginHelper.getUserId())) {
            throw new ServiceException("不允许修改当前用户角色!");
        }
        int rows = userRoleMapper.lambda()
            .eq(SysUserRole::getRoleId, roleId)
            .in(SysUserRole::getUserId, userIds)
            .deleteCount();
        if (rows > 0) {
            events.publishEvent(OnlineUserCleanEvent.byUsers(userIds));
        }
        return rows;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int insertAuthUsers(Long roleId, Collection<Long> userIds) {
        checkRoleAccess(roleId);
        if (CollUtil.isEmpty(userIds)) {
            throw new ServiceException("请选择用户");
        }
        // 新增用户与角色管理
        if (userIds.contains(LoginHelper.getUserId())) {
            throw new ServiceException("不允许修改当前用户角色!");
        }
        List<SysUserRole> list = StreamUtils.toList(userIds, userId -> {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleId(roleId);
            return ur;
        });
        if (!userRoleMapper.insertBatch(list)) {
            throw new ServiceException("保存角色用户关联失败");
        }
        events.publishEvent(OnlineUserCleanEvent.byUsers(userIds));
        return list.size();
    }

    /**
     * 根据角色 ID 列表查询角色名称映射关系
     *
     * @param roleIds 角色 ID 列表
     * @return Map，其中 key 为角色 ID，value 为对应的角色名称
     */
    @Override
    public Map<Long, String> selectRoleNamesByIds(Collection<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return Collections.emptyMap();
        }
        List<SysRole> list = roleMapper.lambda()
            .select(SysRole::getRoleId, SysRole::getRoleName)
            .in(SysRole::getRoleId, roleIds)
            .list();
        return StreamUtils.toMap(list, SysRole::getRoleId, SysRole::getRoleName);
    }

    private void validateRole(SysRoleBo role, String operation) {
        checkRoleAllowed(role);
        if (!checkRoleNameUnique(role)) {
            throw new ServiceException("{}角色'{}'失败，角色名称已存在", operation, role.getRoleName());
        }
        if (!checkRoleKeyUnique(role)) {
            throw new ServiceException("{}角色'{}'失败，角色权限已存在", operation, role.getRoleName());
        }
    }

    private void checkRoleAccess(Long roleId) {
        if (roleId == null || SystemConstants.SUPER_ADMIN_ROLE_ID.equals(roleId)) {
            throw new ServiceException("请选择可操作的普通角色");
        }
        checkRoleDataScope(roleId);
    }

    private int roleChanged(Long roleId, int rows) {
        if (rows < 1) {
            throw new ServiceException("修改角色失败，请联系管理员");
        }
        List<Long> affected = userRoleMapper.lambda()
            .select(SysUserRole::getUserId)
            .eq(SysUserRole::getRoleId, roleId)
            .list().stream().map(SysUserRole::getUserId).distinct().toList();
        events.publishEvent(OnlineUserCleanEvent.byUsers(affected));
        return rows;
    }
}
