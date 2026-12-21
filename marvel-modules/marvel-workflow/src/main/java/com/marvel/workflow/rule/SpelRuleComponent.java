package com.marvel.workflow.rule;

import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.system.api.DeptApi;
import com.marvel.workflow.common.ConditionalOnEnable;
import org.dromara.warm.plugin.modes.sb.annotation.FlowExpressionBean;
import org.springframework.stereotype.Component;

/**
 * spel表达式规则组件
 * <p>
 * 通过该组件统一管理流程定义中的spel表达式
 * </p>
 *
 * @author Michelle.Chung
 */
@ConditionalOnEnable
@Slf4j
@Component
@RequiredArgsConstructor
public class SpelRuleComponent {

    private final DeptApi deptApi;

    /**
     * 通过发起人部门 ID 获取部门负责人。
     *
     * @param initiatorDeptId 发起人部门 ID
     * @return 部门负责人用户 ID
     */
    @FlowExpressionBean
    public Long selectDeptLeaderById(Long initiatorDeptId) {
        Long leaderId = deptApi.selectDeptLeaderById(initiatorDeptId);
        if (ObjectUtil.isNull(leaderId)) {
            throw new ServiceException("当前部门未设置负责人，请联系管理员操作。");
        }
        return leaderId;
    }

}
