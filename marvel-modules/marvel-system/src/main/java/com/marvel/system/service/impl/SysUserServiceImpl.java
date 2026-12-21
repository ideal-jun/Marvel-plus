package com.marvel.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.auth.api.SessionApi;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.*;
import com.marvel.common.core.utils.BeanCopies;
import com.marvel.common.core.utils.Convert;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.mybatis.helper.DataPermissionHelper;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.common.security.model.LoginUser;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.api.dto.UserDTO;
import com.marvel.system.api.event.OnlineUserCleanEvent;
import com.marvel.system.domain.SysUser;
import com.marvel.system.domain.SysUserPost;
import com.marvel.system.domain.SysUserRole;
import com.marvel.system.domain.bo.SysPostBo;
import com.marvel.system.domain.bo.SysRoleBo;
import com.marvel.system.domain.bo.SysUserBo;
import com.marvel.system.domain.vo.SysPostVo;
import com.marvel.system.domain.vo.SysRoleVo;
import com.marvel.system.domain.vo.SysUserExportVo;
import com.marvel.system.domain.vo.SysUserInfoVo;
import com.marvel.system.domain.vo.SysUserVo;
import com.marvel.system.domain.vo.UserInfoVo;
import com.marvel.system.mapper.*;
import com.marvel.system.service.SysDeptService;
import com.marvel.system.service.SysPostService;
import com.marvel.system.service.SysRoleService;
import com.marvel.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ArrayUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.*;

/**
 * 用户 业务层处理
 *
 * @author Lion Li
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysUserServiceImpl implements SysUserService {

    private final ApplicationEventPublisher events;

    private final SysDeptService deptService;
    private final SysRoleService roleService;
    private final SysPostService postService;
    private final SessionApi sessionApi;
    private final SysUserMapper userMapper;
    private final SysDeptMapper deptMapper;
    private final SysRoleMapper roleMapper;
    private final SysPostMapper postMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserPostMapper userPostMapper;

    @Override
    public PageResult<SysUserVo> selectPageUserList(SysUserBo user, PageQuery pageQuery) {
        Page<SysUserVo> page = userMapper.selectPageUserList(pageQuery.build(), this.buildQueryWrapper(user));
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<SysUserExportVo> selectUserExportList(SysUserBo user) {
        List<Long> deptIds = user.getDeptId() != null ? deptMapper.selectDeptAndChildById(user.getDeptId()) : null;
        return userMapper.selectUserExportList(user, deptIds);
    }

    /**
     * 构造用户列表查询条件。
     *
     * @param user 用户筛选条件
     * @return 叠加部门、状态、时间区间等条件的查询包装器
     */
    private Wrapper<SysUser> buildQueryWrapper(SysUserBo user) {
        Map<String, Object> params = user.getParams();
        LambdaQueryWrapper<SysUser> wrapper = QueryBuilder.lambda(SysUser.class)
            .eqIfPresent(SysUser::getUserId, user.getUserId())
            .in(StringUtils.isNotBlank(user.getUserIds()), SysUser::getUserId, StringUtils.splitTo(user.getUserIds(), Convert::toLong))
            .likeIfText(SysUser::getUserName, user.getUserName())
            .likeIfText(SysUser::getNickName, user.getNickName())
            .eqIfText(SysUser::getStatus, user.getStatus())
            .likeIfText(SysUser::getPhoneNumber, user.getPhoneNumber())
            .betweenParams(SysUser::getCreateTime, params, "beginTime", "endTime")
            .and(user.getDeptId() != null, w -> {
                List<Long> ids = deptMapper.selectDeptAndChildById(user.getDeptId());
                w.in(SysUser::getDeptId, ids);
            })
            .orderByAsc(SysUser::getUserId)
            .build();
        if (StringUtils.isNotBlank(user.getExcludeUserIds())) {
            wrapper.notIn(SysUser::getUserId, StringUtils.splitTo(user.getExcludeUserIds(), Convert::toLong));
        }
        return wrapper;
    }

    @Override
    public PageResult<SysUserVo> selectAllocatedList(SysUserBo user, PageQuery pageQuery) {
        Page<SysUserVo> page = userMapper.selectAllocatedList(pageQuery.build(), user);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public PageResult<SysUserVo> selectUnallocatedList(SysUserBo user, PageQuery pageQuery) {
        List<Long> userIds = userRoleMapper.selectUserIdsByRoleId(user.getRoleId());
        Page<SysUserVo> page = userMapper.selectUnallocatedList(pageQuery.build(), user, userIds);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public SysUserVo selectUserByUserName(String userName) {
        return userMapper.lambda().eq(SysUser::getUserName, userName).voOne();
    }

    @Override
    public SysUserVo selectUserByPhoneNumber(String phoneNumber) {
        return userMapper.lambda().eq(SysUser::getPhoneNumber, phoneNumber).voOne();
    }

    @Override
    public SysUserVo selectUserById(Long userId) {
        SysUserVo user = userMapper.selectVoById(userId);
        if (user == null) {
            return user;
        }
        user.setRoles(roleMapper.selectRolesByUserId(user.getUserId()));
        return user;
    }

    @Override
    public List<SysUserVo> selectUserByIds(Collection<Long> userIds, Long deptId) {
        return userMapper.selectUserList(userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getUserName, SysUser::getNickName)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .eqIfPresent(SysUser::getDeptId, deptId)
            .inIfNotEmpty(SysUser::getUserId, userIds)
            .build());
    }

    @Override
    public String selectUserRoleGroup(Long userId) {
        List<SysRoleVo> list = roleMapper.selectRolesByUserId(userId);
        if (CollectionUtils.isEmpty(list)) {
            return StringUtils.EMPTY;
        }
        return StreamUtils.join(list, SysRoleVo::getRoleName);
    }

    @Override
    public String selectUserPostGroup(Long userId) {
        List<SysPostVo> list = postMapper.selectPostsByUserId(userId);
        if (CollectionUtils.isEmpty(list)) {
            return StringUtils.EMPTY;
        }
        return StreamUtils.join(list, SysPostVo::getPostName);
    }

    private boolean checkUserNameUnique(SysUserBo user) {
        boolean exist = userMapper.lambda()
            .eq(SysUser::getUserName, user.getUserName())
            .neIfPresent(SysUser::getUserId, user.getUserId())
            .exists();
        return !exist;
    }

    private boolean checkPhoneUnique(SysUserBo user) {
        boolean exist = userMapper.lambda()
            .eq(SysUser::getPhoneNumber, user.getPhoneNumber())
            .neIfPresent(SysUser::getUserId, user.getUserId())
            .exists();
        return !exist;
    }

    private boolean checkEmailUnique(SysUserBo user) {
        boolean exist = userMapper.lambda()
            .eq(SysUser::getEmail, user.getEmail())
            .neIfPresent(SysUser::getUserId, user.getUserId())
            .exists();
        return !exist;
    }

    private void checkUserAllowed(Long userId) {
        if (userId != null && LoginHelper.isSuperAdmin(userId)) {
            throw new ServiceException("不允许操作超级管理员用户");
        }
    }

    private void checkUserDataScope(Long userId) {
        if (userId == null) {
            return;
        }
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        if (userMapper.countUserById(userId) == 0) {
            throw new ServiceException("没有权限访问用户数据！");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int insertUser(SysUserBo user) {
        user.setUserId(null);
        validateUser(user, "新增");
        if (StringUtils.isBlank(user.getPassword())) {
            throw new ServiceException("密码不能为空");
        }
        SysUser sysUser = MapstructUtils.convert(user, SysUser.class);
        sysUser.setPassword(BCrypt.hashpw(user.getPassword(), BCrypt.gensalt()));
        int rows = userMapper.insert(sysUser);
        if (rows < 1) {
            throw new ServiceException("新增用户失败");
        }
        user.setUserId(sysUser.getUserId());
        // 新增用户岗位关联
        insertUserPost(user, false);
        // 新增用户与角色管理
        insertUserRole(user, false);
        return rows;
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = CacheNames.SYS_USER_NAME, key = "#user.userId"),
        @CacheEvict(cacheNames = CacheNames.SYS_NICKNAME, key = "#user.userId")
    })
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateUser(SysUserBo user) {
        checkEditable(user.getUserId());
        validateUser(user, "修改");
        SysUser original = userMapper.selectById(user.getUserId());
        if (original == null) {
            throw new ServiceException("用户不存在");
        }
        if (SystemConstants.DISABLE.equals(user.getStatus())
            || user.getDeptId() != null && !Objects.equals(original.getDeptId(), user.getDeptId())) {
            events.publishEvent(OnlineUserCleanEvent.byUsers(List.of(user.getUserId())));
        }
        // 新增用户与角色管理
        insertUserRole(user, true);
        // 新增用户与岗位管理
        insertUserPost(user, true);
        SysUser sysUser = MapstructUtils.convert(user, SysUser.class);
        // 普通编辑不能覆盖密码
        sysUser.setPassword(null);
        int flag = userMapper.updateById(sysUser);
        if (flag < 1) {
            throw new ServiceException("修改用户{}信息失败", user.getUserName());
        }
        return flag;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void insertUserAuth(Long userId, Long[] roleIds) {
        checkEditable(userId);
        if (ArrayUtils.isEmpty(roleIds)) {
            throw new ServiceException("用户角色不能为空");
        }
        insertUserRole(userId, roleIds, true);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateUserStatus(Long userId, String status) {
        checkEditable(userId);
        int rows = userMapper.lambda()
            .set(SysUser::getStatus, status)
            .eq(SysUser::getUserId, userId)
            .updateCount();
        if (rows > 0 && SystemConstants.DISABLE.equals(status)) {
            events.publishEvent(OnlineUserCleanEvent.byUsers(List.of(userId)));
        }
        return rows;
    }

    @CacheEvict(cacheNames = CacheNames.SYS_NICKNAME, key = "#user.userId")
    @Override
    public int updateUserProfile(SysUserBo user) {
        user.setUserId(LoginHelper.getUserId());
        validateContact(user, "修改", LoginHelper.getUsername());
        int rows = DataPermissionHelper.ignore(() -> userMapper.lambda()
            .setIfPresent(SysUser::getNickName, user.getNickName())
            .setIfPresent(SysUser::getAvatar, user.getAvatar())
            .setIfPresent(SysUser::getPhoneNumber, user.getPhoneNumber())
            .setIfPresent(SysUser::getEmail, user.getEmail())
            .setIfPresent(SysUser::getGender, user.getGender())
            .eq(SysUser::getUserId, user.getUserId())
            .updateCount());
        if (rows < 1) {
            throw new ServiceException("修改个人信息异常，请联系管理员");
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int resetUserPwd(Long userId, String password) {
        checkEditable(userId);
        return savePassword(userId, password);
    }

    /**
     * 新增用户角色信息
     *
     * @param user  用户对象
     * @param clear 清除已存在的关联数据
     */
    private void insertUserRole(SysUserBo user, boolean clear) {
        this.insertUserRole(user.getUserId(), user.getRoleIds(), clear);
    }

    /**
     * 新增用户岗位信息
     *
     * @param user  用户对象
     * @param clear 清除已存在的关联数据
     */
    private void insertUserPost(SysUserBo user, boolean clear) {
        Long[] postIdArr = user.getPostIds();
        // 导入未提供岗位时保留原关联，页面显式传空数组时解除绑定。
        if (postIdArr == null) {
            return;
        }
        List<Long> postIds = Arrays.stream(postIdArr).distinct().toList();

        // 校验是否有权限操作这些岗位（含数据权限控制）
        if (!postIds.isEmpty() && postMapper.selectPostCount(postIds) != postIds.size()) {
            throw new ServiceException("没有权限访问岗位的数据");
        }

        // 是否清除旧的用户岗位绑定
        if (clear) {
            List<Long> previous = userPostMapper.lambda().select(SysUserPost::getPostId)
                .eq(SysUserPost::getUserId, user.getUserId()).objs(Convert::toLong);
            if (previous.size() == postIds.size() && new HashSet<>(previous).containsAll(postIds)) {
                return;
            }
            userPostMapper.lambda().eq(SysUserPost::getUserId, user.getUserId()).delete();
            events.publishEvent(OnlineUserCleanEvent.byUsers(List.of(user.getUserId())));
        }
        if (postIds.isEmpty()) {
            return;
        }

        // 构建用户岗位关联列表并批量插入
        List<SysUserPost> list = StreamUtils.toList(postIds,
            postId -> {
                SysUserPost up = new SysUserPost();
                up.setUserId(user.getUserId());
                up.setPostId(postId);
                return up;
            });
        if (!userPostMapper.insertBatch(list)) {
            throw new ServiceException("保存用户岗位失败");
        }
    }

    /**
     * 新增用户角色信息
     *
     * @param userId  用户ID
     * @param roleIds 角色组
     * @param clear   清除已存在的关联数据
     */
    private void insertUserRole(Long userId, Long[] roleIds, boolean clear) {
        if (roleIds == null) {
            return;
        }
        if (roleIds.length == 0) {
            throw new ServiceException("用户角色不能为空");
        }

        Set<Long> roleList = new LinkedHashSet<>(Arrays.asList(roleIds));

        // 非超级管理员，禁止包含超级管理员角色
        if (!LoginHelper.isSuperAdmin(userId)) {
            roleList.remove(SystemConstants.SUPER_ADMIN_ROLE_ID);
        }

        // 移除超管角色后若无剩余角色，说明仅选了超管角色且不允许分配，显式报错
        if (roleList.isEmpty()) {
            throw new ServiceException("不允许为普通用户分配超级管理员角色，请至少选择一个其他角色");
        }

        // 校验是否有权限访问这些角色（含数据权限控制）
        if (roleMapper.selectRoleCount(roleList) != roleList.size()) {
            throw new ServiceException("没有权限访问角色的数据");
        }

        // 是否清除原有绑定
        if (clear) {
            List<Long> currentRoles = userRoleMapper.lambda()
                .select(SysUserRole::getRoleId)
                .eq(SysUserRole::getUserId, userId)
                .objs(Convert::toLong);
            if (roleList.equals(new HashSet<>(currentRoles))) {
                return;
            }
            userRoleMapper.lambda().eq(SysUserRole::getUserId, userId).delete();
        }

        // 批量插入用户-角色关联
        List<SysUserRole> list = StreamUtils.toList(roleList,
            roleId -> {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(userId);
                ur.setRoleId(roleId);
                return ur;
            });
        if (!userRoleMapper.insertBatch(list)) {
            throw new ServiceException("保存用户角色失败");
        }
        if (clear) {
            events.publishEvent(OnlineUserCleanEvent.byUsers(List.of(userId)));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteUserById(Long userId) {
        return deleteUserByIds(new Long[]{userId});
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteUserByIds(Long[] userIds) {
        if (ArrayUtils.contains(userIds, LoginHelper.getUserId())) {
            throw new ServiceException("当前用户不能删除");
        }
        for (Long userId : userIds) {
            checkUserAllowed(userId);
            checkUserDataScope(userId);
        }
        List<Long> ids = List.of(userIds);
        // 删除用户与角色关联
        userRoleMapper.lambda().in(SysUserRole::getUserId, ids).delete();
        // 删除用户与岗位表
        userPostMapper.lambda().in(SysUserPost::getUserId, ids).delete();
        // 防止更新失败导致的数据删除
        int flag = userMapper.deleteByIds(ids);
        if (flag != ids.size()) {
            throw new ServiceException("删除用户失败!");
        }
        for (Long id : ids) {
            CacheUtils.evict(CacheNames.SYS_USER_NAME, id);
            CacheUtils.evict(CacheNames.SYS_NICKNAME, id);
        }
        events.publishEvent(OnlineUserCleanEvent.byUsers(ids));
        return flag;
    }

    @Override
    public List<SysUserVo> selectUserListByDept(Long deptId) {
        return userMapper.selectUserList(userMapper.lambda()
            .eq(SysUser::getDeptId, deptId)
            .orderByAsc(SysUser::getUserId)
            .build());
    }

    /**
     * 通过用户ID查询用户账户
     *
     * @param userId 用户ID
     * @return 用户账户
     */
    @Cacheable(cacheNames = CacheNames.SYS_USER_NAME, key = "#userId")
    @Override
    public String selectUserNameById(Long userId) {
        SysUser sysUser = userMapper.lambda()
            .select(SysUser::getUserName)
            .eq(SysUser::getUserId, userId)
            .one();
        return ObjectUtils.notNullGetter(sysUser, SysUser::getUserName);
    }

    /**
     * 通过用户ID查询用户昵称
     *
     * @param userId 用户ID
     * @return 用户昵称
     */
    @Override
    @Cacheable(cacheNames = CacheNames.SYS_NICKNAME, key = "#userId")
    public String selectNicknameById(Long userId) {
        SysUser sysUser = userMapper.lambda()
            .select(SysUser::getNickName)
            .eq(SysUser::getUserId, userId)
            .one();
        return ObjectUtils.notNullGetter(sysUser, SysUser::getNickName);
    }

    /**
     * 通过用户ID查询用户昵称
     *
     * @param userIds 用户ID 多个用逗号隔开
     * @return 用户昵称
     */
    @Override
    public String selectNicknameByIds(String userIds) {
        List<String> list = new ArrayList<>();
        for (Long id : StringUtils.splitTo(userIds, Convert::toLong)) {
            String nickname = SpringUtils.getAopProxy(this).selectNicknameById(id);
            if (StringUtils.isNotBlank(nickname)) {
                list.add(nickname);
            }
        }
        return StringUtils.joinComma(list);
    }

    /**
     * 通过用户ID查询用户
     *
     * @param userId 用户id
     * @return 用户列表
     */
    @Override
    public UserDTO selectById(Long userId) {
        SysUserVo vo = userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getDeptId, SysUser::getUserName,
                SysUser::getNickName, SysUser::getUserType, SysUser::getEmail,
                SysUser::getPhoneNumber, SysUser::getGender, SysUser::getStatus,
                SysUser::getCreateTime)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .eq(SysUser::getUserId, userId)
            .voOne();
        return BeanCopies.copy(vo, UserDTO.class);
    }

    /**
     * 通过用户ID查询用户列表
     *
     * @param userIds 用户ids
     * @return 用户列表
     */
    @Override
    public List<UserDTO> selectListByIds(Collection<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return List.of();
        }
        List<SysUserVo> list = userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getDeptId, SysUser::getUserName,
                SysUser::getNickName, SysUser::getUserType, SysUser::getEmail,
                SysUser::getPhoneNumber, SysUser::getGender, SysUser::getStatus,
                SysUser::getCreateTime)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .in(SysUser::getUserId, userIds)
            .voList();
        return BeanCopies.copyList(list, UserDTO.class);
    }

    /**
     * 通过角色ID查询用户ID
     *
     * @param roleIds 角色ids
     * @return 用户ids
     */
    @Override
    public List<Long> selectUserIdsByRoleIds(Collection<Long> roleIds) {
        if (CollectionUtils.isEmpty(roleIds)) {
            return List.of();
        }
        List<SysUserRole> userRoles = userRoleMapper.lambda()
            .select(SysUserRole::getUserId)
            .in(SysUserRole::getRoleId, roleIds)
            .list();
        Set<Long> userIds = StreamUtils.toSet(userRoles, SysUserRole::getUserId);
        return new ArrayList<>(userIds);
    }

    /**
     * 通过部门ID查询用户ID
     *
     * @param deptIds 部门ids
     * @return 用户ids
     */
    @Override
    public List<Long> selectUserIdsByDeptIds(Collection<Long> deptIds) {
        if (CollectionUtils.isEmpty(deptIds)) {
            return List.of();
        }
        List<SysUser> list = userMapper.lambda()
            .select(SysUser::getUserId)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .in(SysUser::getDeptId, deptIds)
            .list();
        return StreamUtils.toList(list, SysUser::getUserId);
    }

    /**
     * 通过岗位ID查询用户ID
     *
     * @param postIds 岗位ids
     * @return 用户ids
     */
    @Override
    public List<Long> selectUserIdsByPostIds(Collection<Long> postIds) {
        if (CollectionUtils.isEmpty(postIds)) {
            return List.of();
        }
        List<SysUserPost> userPosts = userPostMapper.lambda()
            .select(SysUserPost::getUserId)
            .in(SysUserPost::getPostId, postIds)
            .list();
        Set<Long> userIds = StreamUtils.toSet(userPosts, SysUserPost::getUserId);
        return new ArrayList<>(userIds);
    }

    /**
     * 根据用户 ID 列表查询用户昵称映射关系
     *
     * @param userIds 用户 ID 列表
     * @return Map，其中 key 为用户 ID，value 为对应的用户昵称
     */
    @Override
    public Map<Long, String> selectUserNicksByIds(Collection<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Collections.emptyMap();
        }
        List<SysUser> list = userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getNickName)
            .in(SysUser::getUserId, userIds)
            .list();
        return StreamUtils.toMap(list, SysUser::getUserId, SysUser::getNickName);
    }

    @Override
    public UserInfoVo getCurrentUserInfo() {
        UserInfoVo userInfoVo = new UserInfoVo();
        LoginUser loginUser = LoginHelper.getLoginUser();

        SysUserVo user = DataPermissionHelper.ignore(() -> selectUserById(loginUser.getUserId()));
        if (user == null) {
            throw new ServiceException("没有权限访问用户数据!");
        }
        userInfoVo.setUser(user);
        userInfoVo.setPermissions(loginUser.getMenuPermission());
        userInfoVo.setRoles(loginUser.getRolePermission());
        return userInfoVo;
    }

    @Override
    public SysUserInfoVo getUserDetails(Long userId) {
        SysUserInfoVo userInfoVo = new SysUserInfoVo();
        if (userId != null) {
            checkUserDataScope(userId);
            SysUserVo sysUser = selectUserById(userId);
            if (sysUser == null) {
                throw new ServiceException("用户不存在");
            }
            userInfoVo.setUser(sysUser);
            userInfoVo.setRoleIds(roleService.selectRoleListByUserId(userId));
            Long deptId = sysUser.getDeptId();
            if (deptId != null) {
                SysPostBo postBo = new SysPostBo();
                postBo.setDeptId(deptId);
                userInfoVo.setPosts(postService.selectPostList(postBo));
                userInfoVo.setPostIds(postService.selectPostListByUserId(userId));
            }
        }
        SysRoleBo roleBo = new SysRoleBo();
        roleBo.setStatus(SystemConstants.NORMAL);
        List<SysRoleVo> roles = roleService.selectRoleList(roleBo);
        userInfoVo.setRoles(LoginHelper.isSuperAdmin(userId) ? roles : StreamUtils.filter(roles, r -> !r.isSuperAdmin()));
        return userInfoVo;
    }

    @Override
    public SysUserInfoVo getUserRoles(Long userId) {
        checkUserDataScope(userId);
        SysUserVo user = selectUserById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }
        List<SysRoleVo> roles = roleService.selectRolesAuthByUserId(userId);
        SysUserInfoVo userInfoVo = new SysUserInfoVo();
        userInfoVo.setUser(user);
        userInfoVo.setRoles(LoginHelper.isSuperAdmin(userId) ? roles : StreamUtils.filter(roles, r -> !r.isSuperAdmin()));
        return userInfoVo;
    }

    @Override
    public void unlockUser(Long userId) {
        checkUserDataScope(userId);
        SysUserVo user = selectUserById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }
        sessionApi.unlock(user.getUserName());
    }

    private void validateUser(SysUserBo user, String operation) {
        deptService.checkDeptDataScope(user.getDeptId());
        if (!checkUserNameUnique(user)) {
            throw new ServiceException("{}用户'{}'失败，登录账号已存在", operation, user.getUserName());
        }
        validateContact(user, operation, user.getUserName());
    }

    private void validateContact(SysUserBo user, String operation, String username) {
        if (StringUtils.isNotEmpty(user.getPhoneNumber()) && !checkPhoneUnique(user)) {
            throw new ServiceException("{}用户'{}'失败，手机号码已存在", operation, username);
        }
        if (StringUtils.isNotEmpty(user.getEmail()) && !checkEmailUnique(user)) {
            throw new ServiceException("{}用户'{}'失败，邮箱账号已存在", operation, username);
        }
    }

    private void checkEditable(Long userId) {
        if (userId == null) {
            throw new ServiceException("用户ID不能为空");
        }
        checkUserAllowed(userId);
        checkUserDataScope(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeOwnPassword(String oldPassword, String newPassword) {
        Long userId = LoginHelper.getUserId();
        SysUserVo user = selectUserById(userId);
        if (user == null || !BCrypt.checkpw(oldPassword, user.getPassword())) {
            throw new ServiceException("修改密码失败，旧密码错误");
        }
        if (BCrypt.checkpw(newPassword, user.getPassword())) {
            throw new ServiceException("新密码不能与旧密码相同");
        }
        DataPermissionHelper.ignore(() -> savePassword(userId, newPassword));
    }

    private int savePassword(Long userId, String password) {
        if (StringUtils.isBlank(password)) {
            throw new ServiceException("密码不能为空");
        }
        int rows = userMapper.lambda()
            .set(SysUser::getPassword, BCrypt.hashpw(password, BCrypt.gensalt()))
            .eq(SysUser::getUserId, userId)
            .updateCount();
        if (rows < 1) {
            throw new ServiceException("修改密码异常，请联系管理员");
        }
        events.publishEvent(OnlineUserCleanEvent.byUsers(List.of(userId)));
        return rows;
    }
}
