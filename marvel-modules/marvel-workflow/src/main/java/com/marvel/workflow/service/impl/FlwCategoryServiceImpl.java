package com.marvel.workflow.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.*;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.common.constant.FlowConstant;
import com.marvel.workflow.domain.FlowCategory;
import com.marvel.workflow.domain.bo.FlowCategoryBo;
import com.marvel.workflow.domain.vo.FlowCategoryVo;
import com.marvel.workflow.mapper.FlwCategoryMapper;
import com.marvel.workflow.service.FlwCategoryService;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 流程分类Service业务层处理
 *
 * @author may
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@Service
public class FlwCategoryServiceImpl implements FlwCategoryService {

    private final DefService defService;
    private final FlwCategoryMapper categoryMapper;

    @Override
    public FlowCategoryVo queryById(Long categoryId) {
        return categoryMapper.selectVoById(categoryId);
    }

    @Cacheable(cacheNames = FlowConstant.FLOW_CATEGORY_NAME, key = "#categoryId")
    @Override
    public String selectCategoryNameById(Long categoryId) {
        if (ObjectUtil.isNull(categoryId)) {
            return null;
        }
        FlowCategory category = categoryMapper.lambda()
            .select(FlowCategory::getCategoryName)
            .eq(FlowCategory::getCategoryId, categoryId)
            .one();
        return ObjectUtils.notNullGetter(category, FlowCategory::getCategoryName);
    }

    @Override
    public Map<Long, String> selectCategoryNameByIds(Set<Long> categoryIds) {
        if (CollUtil.isEmpty(categoryIds)) {
            return Collections.emptyMap();
        }
        List<FlowCategory> list = categoryMapper.lambda()
            .select(FlowCategory::getCategoryId, FlowCategory::getCategoryName)
            .in(FlowCategory::getCategoryId, categoryIds)
            .list();
        return StreamUtils.toMap(list, FlowCategory::getCategoryId, FlowCategory::getCategoryName);
    }

    @Override
    public List<FlowCategoryVo> queryList(FlowCategoryBo bo) {
        LambdaQueryWrapper<FlowCategory> lqw = buildQueryWrapper(bo);
        return categoryMapper.selectVoList(lqw);
    }

    @Override
    public List<Tree<String>> selectCategoryTreeList(FlowCategoryBo category) {
        List<FlowCategoryVo> categoryList = this.queryList(category);
        if (CollUtil.isEmpty(categoryList)) {
            return CollUtil.newArrayList();
        }
        return TreeBuildUtils.buildMultiRoot(
            categoryList,
            node -> Convert.toStr(node.getCategoryId()),
            node -> Convert.toStr(node.getParentId()),
            (node, treeNode) -> treeNode
                .setId(Convert.toStr(node.getCategoryId()))
                .setParentId(Convert.toStr(node.getParentId()))
                .setName(node.getCategoryName())
                .setWeight(node.getOrderNum())
        );
    }

    /**
     * 工作流查询分类
     *
     * @return 分类树结构列表
     */
    @Override
    public List<org.dromara.warm.flow.core.dto.Tree> queryCategory() {
        List<FlowCategoryVo> list = this.queryList(new FlowCategoryBo());
        return StreamUtils.toList(list, category -> new org.dromara.warm.flow.core.dto.Tree()
            .setId(Convert.toStr(category.getCategoryId()))
            .setName(category.getCategoryName())
            .setParentId(Convert.toStr(category.getParentId()))
        );
    }

    @Override
    public boolean checkCategoryNameUnique(FlowCategoryBo category) {
        boolean exist = categoryMapper.lambda()
            .eq(FlowCategory::getCategoryName, category.getCategoryName())
            .eq(FlowCategory::getParentId, category.getParentId())
            .neIfPresent(FlowCategory::getCategoryId, category.getCategoryId())
            .exists();
        return !exist;
    }

    @Override
    public boolean checkCategoryExistDefinition(Long categoryId) {
        FlowDefinition definition = new FlowDefinition();
        definition.setCategory(categoryId.toString());
        return defService.exists(definition);
    }

    @Override
    public boolean hasChildByCategoryId(Long categoryId) {
        return categoryMapper.lambda().eq(FlowCategory::getParentId, categoryId).exists();
    }

    /**
     * 构建流程分类查询条件。
     *
     * @param bo 查询条件
     * @return 查询条件包装器
     */
    private LambdaQueryWrapper<FlowCategory> buildQueryWrapper(FlowCategoryBo bo) {
        return QueryBuilder.lambda(FlowCategory.class)
            .eqIfPresent(FlowCategory::getCategoryId, bo.getCategoryId())
            .eqIfPresent(FlowCategory::getParentId, bo.getParentId())
            .likeIfText(FlowCategory::getCategoryName, bo.getCategoryName())
            .orderByAsc(FlowCategory::getAncestors, FlowCategory::getParentId, FlowCategory::getOrderNum, FlowCategory::getCategoryId)
            .build();
    }

    @Override
    public int insertByBo(FlowCategoryBo bo) {
        FlowCategory info = categoryMapper.selectById(bo.getParentId());
        if (ObjectUtil.isNull(info)) {
            throw new ServiceException("父级流程分类不存在!");
        }
        FlowCategory category = MapstructUtils.convert(bo, FlowCategory.class);
        category.setAncestors(info.getAncestors() + StringUtils.SEPARATOR + category.getParentId());
        return categoryMapper.insert(category);
    }

    @CacheEvict(cacheNames = FlowConstant.FLOW_CATEGORY_NAME, key = "#bo.categoryId")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateByBo(FlowCategoryBo bo) {
        FlowCategory category = MapstructUtils.convert(bo, FlowCategory.class);
        FlowCategory oldCategory = categoryMapper.selectById(category.getCategoryId());
        if (ObjectUtil.isNull(oldCategory)) {
            throw new ServiceException("流程分类不存在，无法修改");
        }
        if (oldCategory.getParentId() == 0L && category.getParentId() != 0L) {
            throw new ServiceException("不允许修改顶级分类的父级节点");
        }
        if (!oldCategory.getParentId().equals(category.getParentId())) {
            FlowCategory newParentCategory = categoryMapper.selectById(category.getParentId());
            if (ObjectUtil.isNotNull(newParentCategory)) {
                String newAncestors = newParentCategory.getAncestors() + StringUtils.SEPARATOR + newParentCategory.getCategoryId();
                String oldAncestors = oldCategory.getAncestors();
                category.setAncestors(newAncestors);
                updateCategoryChildren(category.getCategoryId(), newAncestors, oldAncestors);
            } else {
                throw new ServiceException("父级流程分类不存在!");
            }
        } else {
            category.setAncestors(oldCategory.getAncestors());
        }
        return categoryMapper.updateById(category);
    }

    /**
     * 修改子元素关系
     *
     * @param categoryId   被修改的流程分类ID
     * @param newAncestors 新的父ID集合
     * @param oldAncestors 旧的父ID集合
     */
    private void updateCategoryChildren(Long categoryId, String newAncestors, String oldAncestors) {
        List<FlowCategory> children = categoryMapper.lambda()
            .findInSet(categoryId, FlowCategory::getAncestors)
            .list();
        List<FlowCategory> list = new ArrayList<>();
        for (FlowCategory child : children) {
            FlowCategory category = new FlowCategory();
            category.setCategoryId(child.getCategoryId());
            category.setAncestors(child.getAncestors().replaceFirst(oldAncestors, newAncestors));
            list.add(category);
        }
        if (CollUtil.isNotEmpty(list)) {
            categoryMapper.updateBatchById(list);
        }
    }

    @CacheEvict(cacheNames = FlowConstant.FLOW_CATEGORY_NAME, key = "#categoryId")
    @Override
    public int deleteWithValidById(Long categoryId) {
        return categoryMapper.deleteById(categoryId);
    }
}
