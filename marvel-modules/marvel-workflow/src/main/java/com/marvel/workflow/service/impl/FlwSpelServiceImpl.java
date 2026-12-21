package com.marvel.workflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.system.api.dto.TaskAssigneeDTO;
import com.marvel.system.api.dto.TaskAssigneeQueryDTO;
import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.domain.FlowSpel;
import com.marvel.workflow.domain.bo.FlowSpelBo;
import com.marvel.workflow.domain.vo.FlowSpelVo;
import com.marvel.workflow.mapper.FlwSpelMapper;
import com.marvel.workflow.service.FlwSpelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 流程spel表达式定义Service业务层处理
 *
 * @author Michelle.Chung
 * @date 2025-07-04
 */
@ConditionalOnEnable
@Slf4j
@RequiredArgsConstructor
@Service
public class FlwSpelServiceImpl implements FlwSpelService {

    private final FlwSpelMapper spelMapper;

    @Override
    public FlowSpelVo queryById(Long id) {
        return spelMapper.selectVoById(id);
    }

    @Override
    public PageResult<FlowSpelVo> queryPageList(FlowSpelBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<FlowSpel> lqw = buildQueryWrapper(bo);
        Page<FlowSpelVo> result = spelMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<FlowSpelVo> queryList(FlowSpelBo bo) {
        LambdaQueryWrapper<FlowSpel> lqw = buildQueryWrapper(bo);
        return spelMapper.selectVoList(lqw);
    }

    /**
     * 组装 SpEL 表达式列表查询条件。
     *
     * @param bo 页面筛选参数
     * @return 包含排序和筛选条件的查询包装器
     */
    private LambdaQueryWrapper<FlowSpel> buildQueryWrapper(FlowSpelBo bo) {
        LambdaQueryWrapper<FlowSpel> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(FlowSpel::getId);
        lqw.like(StringUtils.isNotBlank(bo.getComponentName()), FlowSpel::getComponentName, bo.getComponentName());
        lqw.like(StringUtils.isNotBlank(bo.getMethodName()), FlowSpel::getMethodName, bo.getMethodName());
        lqw.eq(StringUtils.isNotBlank(bo.getMethodParams()), FlowSpel::getMethodParams, bo.getMethodParams());
        lqw.eq(StringUtils.isNotBlank(bo.getViewSpel()), FlowSpel::getViewSpel, bo.getViewSpel());
        lqw.eq(StringUtils.isNotBlank(bo.getStatus()), FlowSpel::getStatus, bo.getStatus());
        lqw.like(StringUtils.isNotBlank(bo.getRemark()), FlowSpel::getRemark, bo.getRemark());
        return lqw;
    }

    @Override
    public Boolean insertByBo(FlowSpelBo bo) {
        FlowSpel add = MapstructUtils.convert(bo, FlowSpel.class);
        validEntityBeforeSave(add);
        boolean flag = spelMapper.insert(add) > 0;
        if (flag) {
            bo.setId(add.getId());
        }
        return flag;
    }

    @Override
    public Boolean updateByBo(FlowSpelBo bo) {
        FlowSpel update = MapstructUtils.convert(bo, FlowSpel.class);
        validEntityBeforeSave(update);
        return spelMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     *
     * @param entity 待保存的 SpEL 表达式实体
     */
    private void validEntityBeforeSave(FlowSpel entity) {
        if (StringUtils.isNotBlank(entity.getViewSpel())) {
            boolean exists = spelMapper.lambda()
                .eq(FlowSpel::getViewSpel, entity.getViewSpel())
                .neIfPresent(FlowSpel::getId, entity.getId())
                .exists();
            if (exists) {
                throw new ServiceException("SpEL表达式已存在，请勿重复添加");
            }
        }
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            //TODO 做一些业务上的校验,判断是否需要校验
        }
        return spelMapper.deleteByIds(ids) > 0;
    }

    @Override
    public TaskAssigneeDTO selectSpelByTaskAssigneeList(TaskAssigneeQueryDTO taskQuery) {
        PageQuery pageQuery = new PageQuery(taskQuery.getPageSize(), taskQuery.getPageNum());
        FlowSpelBo bo = new FlowSpelBo();
        bo.setViewSpel(taskQuery.getHandlerCode());
        bo.setRemark(taskQuery.getHandlerName());
        bo.setStatus(SystemConstants.NORMAL);
        Map<String, Object> params = bo.getParams();
        params.put("beginTime", taskQuery.getBeginTime());
        params.put("endTime", taskQuery.getEndTime());
        PageResult<FlowSpelVo> page = this.queryPageList(bo, pageQuery);
        // 使用封装的字段映射方法进行转换
        List<TaskAssigneeDTO.TaskHandler> handlers = TaskAssigneeDTO.convertToHandlerList(page.getRows(),
            FlowSpelVo::getViewSpel, item -> "", FlowSpelVo::getRemark, item -> "", FlowSpelVo::getCreateTime);
        return new TaskAssigneeDTO(page.getTotal(), handlers);
    }

    @Override
    public Map<String, String> selectRemarksBySpels(List<String> viewSpels) {
        if (CollectionUtils.isEmpty(viewSpels)) {
            return Collections.emptyMap();
        }
        List<FlowSpel> list = spelMapper.lambda()
            .select(FlowSpel::getViewSpel, FlowSpel::getRemark)
            .in(FlowSpel::getViewSpel, viewSpels)
            .list();
        return StreamUtils.toMap(list, FlowSpel::getViewSpel, x ->
            StringUtils.isEmpty(x.getRemark()) ? "" : x.getRemark()
        );
    }

}
