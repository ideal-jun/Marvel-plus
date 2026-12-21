package com.marvel.system.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.utils.TreeNode;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.system.api.DeptApi;
import com.marvel.system.domain.bo.SysDeptBo;
import com.marvel.system.domain.vo.SysDeptVo;

import java.util.Collection;
import java.util.List;

/** 部门管理服务。 */
public interface SysDeptService extends DeptApi {

    /**
     * 分页查询部门管理数据
     *
     * @param dept      部门信息
     * @param pageQuery 分页对象
     * @return 部门信息集合
     */
    PageResult<SysDeptVo> selectPageDeptList(SysDeptBo dept, PageQuery pageQuery);

    /**
     * 查询部门管理数据
     *
     * @param dept 部门信息
     * @return 部门信息集合
     */
    List<SysDeptVo> selectDeptList(SysDeptBo dept);

    /**
     * 查询部门树结构信息
     *
     * @param bo 部门信息
     * @return 部门树信息集合
     */
    List<TreeNode<Long>> selectDeptTreeList(SysDeptBo bo);

    /**
     * 构建前端所需要下拉树结构
     *
     * @param depts 部门列表
     * @return 下拉树结构列表
     */
    List<TreeNode<Long>> buildDeptTreeSelect(List<SysDeptVo> depts);

    /**
     * 根据角色ID查询部门树信息
     *
     * @param roleId 角色ID
     * @return 选中部门列表
     */
    List<Long> selectDeptListByRoleId(Long roleId);

    /**
     * 根据部门ID查询信息
     *
     * @param deptId 部门ID
     * @return 部门信息
     */
    SysDeptVo selectDeptById(Long deptId);

    /**
     * 按部门主键集合查询部门基础信息。
     *
     * @param deptIds 部门主键集合
     * @return 部门基础信息列表
     */
    List<SysDeptVo> selectDeptByIds(Collection<Long> deptIds);

    /**
     * 根据ID查询所有子部门数（正常状态）
     *
     * @param deptId 部门ID
     * @return 子部门数
     */
    long selectNormalChildrenDeptById(Long deptId);

    /**
     * 是否存在子节点
     *
     * @param deptId 部门ID
     * @return 结果
     */
    boolean hasChildByDeptId(Long deptId);

    /**
     * 校验部门是否有数据权限
     *
     * @param deptId 部门id
     */
    void checkDeptDataScope(Long deptId);

    /**
     * 新增保存部门信息
     *
     * @param bo 部门信息
     * @return 结果
     */
    int insertDept(SysDeptBo bo);

    int updateDept(SysDeptBo bo);

    int deleteDeptById(Long deptId);
}
