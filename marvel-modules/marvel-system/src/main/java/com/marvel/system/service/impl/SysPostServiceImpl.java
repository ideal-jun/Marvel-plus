package com.marvel.system.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.system.domain.SysPost;
import com.marvel.system.domain.SysUserPost;
import com.marvel.system.domain.bo.SysPostBo;
import com.marvel.system.domain.vo.SysPostVo;
import com.marvel.system.mapper.SysDeptMapper;
import com.marvel.system.mapper.SysPostMapper;
import com.marvel.system.mapper.SysUserPostMapper;
import com.marvel.system.service.SysPostService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 岗位信息 服务层处理
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysPostServiceImpl implements SysPostService {

    private final SysPostMapper postMapper;
    private final SysDeptMapper deptMapper;
    private final SysUserPostMapper userPostMapper;

    @Override
    public PageResult<SysPostVo> selectPagePostList(SysPostBo post, PageQuery pageQuery) {
        Page<SysPostVo> page = postMapper.selectPagePostList(pageQuery.build(), buildQueryWrapper(post));
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<SysPostVo> selectPostList(SysPostBo post) {
        return postMapper.selectVoList(buildQueryWrapper(post));
    }

    @Override
    public List<SysPostVo> selectPostsByUserId(Long userId) {
        return postMapper.selectPostsByUserId(userId);
    }

    /**
     * 根据查询条件构建查询包装器
     *
     * @param bo 查询条件对象
     * @return 构建好的查询包装器
     */
    private Wrapper<SysPost> buildQueryWrapper(SysPostBo bo) {
        Map<String, Object> params = bo.getParams();
        var wrapper = postMapper.lambda()
            .likeIfText(SysPost::getPostCode, bo.getPostCode())
            .likeIfText(SysPost::getPostCategory, bo.getPostCategory())
            .likeIfText(SysPost::getPostName, bo.getPostName())
            .eqIfText(SysPost::getStatus, bo.getStatus())
            .betweenParams(SysPost::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(SysPost::getPostSort);
        if (ObjectUtil.isNotNull(bo.getDeptId())) {
            //优先单部门搜索
            wrapper.eq(SysPost::getDeptId, bo.getDeptId());
        } else if (ObjectUtil.isNotNull(bo.getBelongDeptId())) {
            //部门树搜索
            wrapper.and(x -> {
                List<Long> deptIds = deptMapper.selectDeptAndChildById(bo.getBelongDeptId());
                x.in(SysPost::getDeptId, deptIds);
            });
        }
        return wrapper;
    }

    @Override
    public List<SysPostVo> selectPostAll() {
        return postMapper.lambda().voList();
    }

    @Override
    public SysPostVo selectPostById(Long postId) {
        return postMapper.selectVoById(postId);
    }

    @Override
    public List<Long> selectPostListByUserId(Long userId) {
        List<SysPostVo> list = postMapper.selectPostsByUserId(userId);
        return StreamUtils.toList(list, SysPostVo::getPostId);
    }

    @Override
    public List<SysPostVo> selectPostByIds(Collection<Long> postIds) {
        return postMapper.lambda()
            .select(SysPost::getPostId, SysPost::getPostName, SysPost::getPostCode)
            .eq(SysPost::getStatus, SystemConstants.NORMAL)
            .in(CollUtil.isNotEmpty(postIds), SysPost::getPostId, postIds)
            .voList();
    }

    private boolean checkPostNameUnique(SysPostBo post) {
        boolean exist = postMapper.lambda()
            .eq(SysPost::getPostName, post.getPostName())
            .eq(SysPost::getDeptId, post.getDeptId())
            .neIfPresent(SysPost::getPostId, post.getPostId())
            .exists();
        return !exist;
    }

    private boolean checkPostCodeUnique(SysPostBo post) {
        boolean exist = postMapper.lambda()
            .eq(SysPost::getPostCode, post.getPostCode())
            .neIfPresent(SysPost::getPostId, post.getPostId())
            .exists();
        return !exist;
    }

    @Override
    public long countUserPostById(Long postId) {
        return userPostMapper.lambda().eq(SysUserPost::getPostId, postId).count();
    }

    @Override
    public long countPostByDeptId(Long deptId) {
        return postMapper.lambda().eq(SysPost::getDeptId, deptId).count();
    }

    @Override
    public int deletePostById(Long postId) {
        return postMapper.deleteById(postId);
    }

    @Override
    public int deletePostByIds(Collection<Long> postIds) {
        List<SysPost> list = postMapper.selectByIds(postIds);
        for (SysPost post : list) {
            if (this.countUserPostById(post.getPostId()) > 0) {
                throw new ServiceException("{}已分配，不能删除!", post.getPostName());
            }
        }
        return postMapper.deleteByIds(postIds);
    }

    @Override
    public int insertPost(SysPostBo bo) {
        validatePost(bo, "新增");
        SysPost post = MapstructUtils.convert(bo, SysPost.class);
        return postMapper.insert(post);
    }

    @Override
    public int updatePost(SysPostBo bo) {
        validatePost(bo, "修改");
        if (SystemConstants.DISABLE.equals(bo.getStatus())
            && countUserPostById(bo.getPostId()) > 0) {
            throw new ServiceException("该岗位下存在已分配用户，不能禁用!");
        }
        SysPost post = MapstructUtils.convert(bo, SysPost.class);
        return postMapper.updateById(post);
    }

    /**
     * 根据岗位 ID 列表查询岗位名称映射关系
     *
     * @param postIds 岗位 ID 列表
     * @return Map，其中 key 为岗位 ID，value 为对应的岗位名称
     */
    @Override
    public Map<Long, String> selectPostNamesByIds(Collection<Long> postIds) {
        if (CollUtil.isEmpty(postIds)) {
            return Collections.emptyMap();
        }
        List<SysPost> list = postMapper.lambda()
            .select(SysPost::getPostId, SysPost::getPostName)
            .in(SysPost::getPostId, postIds)
            .list();
        return StreamUtils.toMap(list, SysPost::getPostId, SysPost::getPostName);
    }

    private void validatePost(SysPostBo post, String operation) {
        if (!checkPostNameUnique(post)) {
            throw new ServiceException(operation + "岗位'" + post.getPostName() + "'失败，岗位名称已存在");
        } else if (!checkPostCodeUnique(post)) {
            throw new ServiceException(operation + "岗位'" + post.getPostName() + "'失败，岗位编码已存在");
        }
    }
}
