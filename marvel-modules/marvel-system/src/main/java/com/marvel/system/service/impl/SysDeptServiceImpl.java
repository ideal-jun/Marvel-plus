package com.marvel.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.HttpStatus;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.*;
import com.marvel.common.core.utils.BeanCopies;
import com.marvel.common.core.utils.Convert;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.core.utils.TreeNode;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.LambdaQueryBuilder;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.api.dto.DeptDTO;
import com.marvel.system.api.event.OnlineUserCleanEvent;
import com.marvel.system.domain.SysDept;
import com.marvel.system.domain.SysRole;
import com.marvel.system.domain.SysUser;
import com.marvel.system.domain.bo.SysDeptBo;
import com.marvel.system.domain.vo.SysDeptVo;
import com.marvel.system.mapper.SysDeptMapper;
import com.marvel.system.mapper.SysRoleMapper;
import com.marvel.system.mapper.SysUserMapper;
import com.marvel.system.service.SysDeptService;
import com.marvel.system.service.SysPostService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.*;

/**
 * 部门管理 服务实现
 *
 * @author junge
 */
@RequiredArgsConstructor
@Service
public class SysDeptServiceImpl implements SysDeptService {

    private final SysPostService postService;
    private final SysDeptMapper deptMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserMapper userMapper;
    private final ApplicationEventPublisher events;

    @Override
    public PageResult<SysDeptVo> selectPageDeptList(SysDeptBo dept, PageQuery pageQuery) {
        Page<SysDeptVo> page = deptMapper.selectPageDeptList(pageQuery.build(), buildQueryWrapper(dept));
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<SysDeptVo> selectDeptList(SysDeptBo dept) {
        LambdaQueryWrapper<SysDept> lqw = buildQueryWrapper(dept);
        return deptMapper.selectDeptList(lqw);
    }

    @Override
    public List<TreeNode<Long>> selectDeptTreeList(SysDeptBo bo) {
        LambdaQueryWrapper<SysDept> lqw = buildQueryWrapper(bo);
        List<SysDeptVo> depts = deptMapper.selectDeptList(lqw);
        return buildDeptTreeSelect(depts);
    }

    /**
     * 构造部门列表查询条件。
     *
     * @param bo 部门筛选条件
     * @return 包含树级过滤、状态、分类和时间区间的查询包装器
     */
    private LambdaQueryWrapper<SysDept> buildQueryWrapper(SysDeptBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryBuilder<SysDept> builder = QueryBuilder.lambda(SysDept.class)
            .eqIfPresent(SysDept::getDeptId, bo.getDeptId())
            .eqIfPresent(SysDept::getParentId, bo.getParentId())
            .likeIfText(SysDept::getDeptName, bo.getDeptName())
            .likeIfText(SysDept::getDeptCategory, bo.getDeptCategory())
            .eqIfText(SysDept::getStatus, bo.getStatus())
            .betweenParams(SysDept::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(SysDept::getAncestors, SysDept::getParentId, SysDept::getOrderNum, SysDept::getDeptId);
        if (bo.getBelongDeptId() != null) {
            //部门树搜索
            builder.and(x -> {
                List<Long> deptIds = deptMapper.selectDeptAndChildById(bo.getBelongDeptId());
                x.in(SysDept::getDeptId, deptIds);
            });
        }
        return builder.build();
    }

    @Override
    public List<TreeNode<Long>> buildDeptTreeSelect(List<SysDeptVo> depts) {
        if (CollectionUtils.isEmpty(depts)) {
            return new ArrayList<>();
        }
        return TreeBuildUtils.buildMultiRoot(
            depts,
            SysDeptVo::getDeptId,
            SysDeptVo::getParentId,
            (node, treeNode) -> treeNode
                .setName(node.getDeptName())
                .setWeight(node.getOrderNum())
                .putExtra("disabled", SystemConstants.DISABLE.equals(node.getStatus()))
        );
    }

    @Override
    public List<Long> selectDeptListByRoleId(Long roleId) {
        SysRole role = roleMapper.selectById(roleId);
        return deptMapper.selectDeptListByRoleId(roleId, role.getDeptCheckStrictly());
    }

    @Cacheable(cacheNames = CacheNames.SYS_DEPT, key = "#deptId")
    @Override
    public SysDeptVo selectDeptById(Long deptId) {
        SysDeptVo dept = deptMapper.selectVoById(deptId);
        if (dept == null) {
            return null;
        }
        SysDeptVo parentDept = deptMapper.lambda()
            .select(SysDept::getDeptName)
            .eq(SysDept::getDeptId, dept.getParentId())
            .voOne();
        dept.setParentName(ObjectUtils.notNullGetter(parentDept, SysDeptVo::getDeptName));
        return dept;
    }

    @Override
    public List<SysDeptVo> selectDeptByIds(Collection<Long> deptIds) {
        return deptMapper.selectDeptList(deptMapper.lambda()
            .select(SysDept::getDeptId, SysDept::getDeptName, SysDept::getLeader,
                SysDept::getDeptCategory, SysDept::getParentId, SysDept::getAncestors)
            .eq(SysDept::getStatus, SystemConstants.NORMAL)
            .in(!CollectionUtils.isEmpty(deptIds), SysDept::getDeptId, deptIds)
            .orderByAsc(SysDept::getAncestors, SysDept::getParentId, SysDept::getOrderNum, SysDept::getDeptId)
            .build());
    }

    /**
     * 通过部门ID查询部门名称
     *
     * @param deptIds 部门ID串逗号分隔
     * @return 部门名称串逗号分隔
     */
    @Override
    public String selectDeptNameByIds(String deptIds) {
        List<String> list = new ArrayList<>();
        for (Long id : StringUtils.splitTo(deptIds, Convert::toLong)) {
            SysDeptVo vo = SpringUtils.getAopProxy(this).selectDeptById(id);
            if (vo != null) {
                list.add(vo.getDeptName());
            }
        }
        return StringUtils.joinComma(list);
    }

    /**
     * 根据部门ID查询部门负责人
     *
     * @param deptId 部门ID，用于指定需要查询的部门
     * @return 返回该部门的负责人ID
     */
    @Override
    public Long selectDeptLeaderById(Long deptId) {
        SysDeptVo vo = SpringUtils.getAopProxy(this).selectDeptById(deptId);
        return vo == null ? null : vo.getLeader();
    }

    /**
     * 查询部门
     *
     * @return 部门列表
     */
    @Override
    public List<DeptDTO> selectDeptsByList() {
        List<SysDeptVo> list = deptMapper.selectDeptList(deptMapper.lambda()
            .select(SysDept::getDeptId, SysDept::getDeptName, SysDept::getParentId)
            .eq(SysDept::getStatus, SystemConstants.NORMAL)
            .build());
        return BeanCopies.copyList(list, DeptDTO.class);
    }

    @Override
    public long selectNormalChildrenDeptById(Long deptId) {
        return deptMapper.lambda()
            .eq(SysDept::getStatus, SystemConstants.NORMAL)
            .findInSet(deptId, SysDept::getAncestors)
            .count();
    }

    @Override
    public boolean hasChildByDeptId(Long deptId) {
        return deptMapper.lambda().eq(SysDept::getParentId, deptId).exists();
    }

    private boolean checkDeptExistUser(Long deptId) {
        return userMapper.lambda().eq(SysUser::getDeptId, deptId).exists();
    }

    private boolean checkDeptNameUnique(SysDeptBo dept) {
        boolean exist = deptMapper.lambda()
            .eq(SysDept::getDeptName, dept.getDeptName())
            .eq(SysDept::getParentId, dept.getParentId())
            .neIfPresent(SysDept::getDeptId, dept.getDeptId())
            .exists();
        return !exist;
    }

    @Override
    public void checkDeptDataScope(Long deptId) {
        if (deptId == null) {
            return;
        }
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        if (deptMapper.countDeptById(deptId) == 0) {
            throw new ServiceException("没有权限访问部门数据！");
        }
    }

    @CacheEvict(cacheNames = CacheNames.SYS_DEPT_AND_CHILD, allEntries = true)
    @Override
    public int insertDept(SysDeptBo bo) {
        checkDeptDataScope(bo.getParentId());
        validateDept(bo, "新增");
        SysDept info = deptMapper.selectById(bo.getParentId());
        // 如果父节点不存在或不为正常状态,则不允许新增子节点
        if (info == null) {
            throw new ServiceException("父部门不存在");
        }
        if (!SystemConstants.NORMAL.equals(info.getStatus())) {
            throw new ServiceException("部门停用，不允许新增");
        }
        SysDept dept = MapstructUtils.convert(bo, SysDept.class);
        dept.setAncestors(info.getAncestors() + StringUtils.SEPARATOR + dept.getParentId());
        return deptMapper.insert(dept);
    }

    /**
     * 修改保存部门信息
     *
     * @param bo 部门信息
     * @return 结果
     */
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT, key = "#bo.deptId"),
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT_AND_CHILD, allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateDept(SysDeptBo bo) {
        checkDeptDataScope(bo.getDeptId());
        validateDept(bo, "修改");
        if (bo.getParentId() == null) {
            throw new ServiceException("请选择上级部门");
        }
        if (bo.getParentId().equals(bo.getDeptId())) {
            throw new ServiceException("修改部门'" + bo.getDeptName() + "'失败，上级部门不能是自己");
        } else if (StringUtils.equals(SystemConstants.DISABLE, bo.getStatus())) {
            if (selectNormalChildrenDeptById(bo.getDeptId()) > 0) {
                throw new ServiceException("该部门包含未停用的子部门!");
            } else if (checkDeptExistUser(bo.getDeptId())) {
                throw new ServiceException("该部门下存在已分配用户，不能禁用!");
            }
        }
        SysDept dept = MapstructUtils.convert(bo, SysDept.class);
        SysDept oldDept = deptMapper.selectById(dept.getDeptId());
        if (oldDept == null) {
            throw new ServiceException("部门不存在，无法修改");
        }
        if (!oldDept.getParentId().equals(dept.getParentId())) {
            // 如果是新父部门 则校验是否具有新父部门权限 避免越权
            this.checkDeptDataScope(dept.getParentId());
            SysDept newParentDept = deptMapper.selectById(dept.getParentId());
            if (newParentDept == null) {
                throw new ServiceException("父部门不存在");
            }
            if (StringUtils.splitList(newParentDept.getAncestors()).contains(dept.getDeptId().toString())) {
                throw new ServiceException("上级部门不能选择下级部门");
            }
            String newAncestors = newParentDept.getAncestors() + StringUtils.SEPARATOR + newParentDept.getDeptId();
            String oldAncestors = oldDept.getAncestors();
            dept.setAncestors(newAncestors);
            updateDeptChildren(dept.getDeptId(), newAncestors, oldAncestors);
        } else {
            dept.setAncestors(oldDept.getAncestors());
        }
        int result = deptMapper.updateById(dept);
        if (result != 1) {
            throw new ServiceException("更新部门失败");
        }
        if (!Objects.equals(oldDept.getParentId(), dept.getParentId())
            || !Objects.equals(oldDept.getDeptName(), dept.getDeptName())
            || !Objects.equals(oldDept.getDeptCategory(), dept.getDeptCategory())) {
            List<Long> ids = userMapper.lambda().select(SysUser::getUserId)
                .eq(SysUser::getDeptId, dept.getDeptId()).list().stream().map(SysUser::getUserId).toList();
            if (!ids.isEmpty()) {
                events.publishEvent(OnlineUserCleanEvent.byUsers(ids));
            }
        }
        // 如果部门状态为启用，且部门祖级列表不为空，且部门祖级列表不等于根部门祖级列表（如果部门祖级列表不等于根部门祖级列表，则说明存在上级部门）
        if (SystemConstants.NORMAL.equals(dept.getStatus())
            && StringUtils.isNotEmpty(dept.getAncestors())
            && !StringUtils.equals(SystemConstants.ROOT_DEPT_ANCESTORS, dept.getAncestors())) {
            // 如果该部门是启用状态，则启用该部门的所有上级部门
            updateParentDeptStatusNormal(dept);
        }
        return result;
    }

    /**
     * 修改该部门的父级部门状态
     *
     * @param dept 当前部门
     */
    private void updateParentDeptStatusNormal(SysDept dept) {
        String ancestors = dept.getAncestors();
        Long[] deptIds = Convert.toLongArray(ancestors);
        // 无有效祖级 ID 时不构造空 IN 条件，避免误更新其他部门。
        if (deptIds == null || deptIds.length == 0) {
            return;
        }
        deptMapper.lambda()
            .set(SysDept::getStatus, SystemConstants.NORMAL)
            .in(SysDept::getDeptId, Arrays.asList(deptIds))
            .update();
    }

    /**
     * 修改子元素关系
     *
     * @param deptId       被修改的部门ID
     * @param newAncestors 新的父ID集合
     * @param oldAncestors 旧的父ID集合
     */
    private void updateDeptChildren(Long deptId, String newAncestors, String oldAncestors) {
        List<SysDept> children = deptMapper.lambda().findInSet(deptId, SysDept::getAncestors).list();
        List<SysDept> list = new ArrayList<>();
        for (SysDept child : children) {
            SysDept dept = new SysDept();
            dept.setDeptId(child.getDeptId());
            dept.setAncestors(StringUtils.replaceOnce(child.getAncestors(), oldAncestors, newAncestors));
            list.add(dept);
        }
        if (!CollectionUtils.isEmpty(list)) {
            if (!deptMapper.updateBatchById(list)) {
                throw new ServiceException("更新下级部门失败");
            }
            list.forEach(dept -> CacheUtils.evict(CacheNames.SYS_DEPT, dept.getDeptId()));
        }
    }

    /**
     * 删除部门管理信息
     *
     * @param deptId 部门ID
     * @return 结果
     */
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT, key = "#deptId"),
        @CacheEvict(cacheNames = CacheNames.SYS_DEPT_AND_CHILD, allEntries = true)
    })
    @Override
    public int deleteDeptById(Long deptId) {
        checkDeptDataScope(deptId);
        if (SystemConstants.DEFAULT_DEPT_ID.equals(deptId)) {
            throw new ServiceException("默认部门,不允许删除", HttpStatus.WARN);
        }
        if (hasChildByDeptId(deptId)) {
            throw new ServiceException("存在下级部门,不允许删除", HttpStatus.WARN);
        }
        if (checkDeptExistUser(deptId)) {
            throw new ServiceException("部门存在用户,不允许删除", HttpStatus.WARN);
        }
        if (postService.countPostByDeptId(deptId) > 0) {
            throw new ServiceException("部门存在岗位,不允许删除", HttpStatus.WARN);
        }
        return deptMapper.deleteById(deptId);
    }

    /**
     * 根据部门 ID 列表查询部门名称映射关系
     *
     * @param deptIds 部门 ID 列表
     * @return Map，其中 key 为部门 ID，value 为对应的部门名称
     */
    @Override
    public Map<Long, String> selectDeptNamesByIds(Collection<Long> deptIds) {
        if (CollectionUtils.isEmpty(deptIds)) {
            return Collections.emptyMap();
        }
        List<SysDept> list = deptMapper.lambda()
            .select(SysDept::getDeptId, SysDept::getDeptName)
            .in(SysDept::getDeptId, deptIds)
            .list();
        return StreamUtils.toMap(list, SysDept::getDeptId, SysDept::getDeptName);
    }

    private void validateDept(SysDeptBo dept, String operation) {
        if (!checkDeptNameUnique(dept)) {
            throw new ServiceException(operation + "部门'" + dept.getDeptName() + "'失败，部门名称已存在");
        }
    }
}
