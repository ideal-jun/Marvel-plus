package com.marvel.workflow.service.impl;

import org.springframework.transaction.annotation.Transactional;
import com.marvel.workflow.domain.dto.StartMessageEventDTO;
import com.marvel.workflow.domain.dto.StartTimerEventDTO;
import com.marvel.workflow.domain.dto.TriggerMessageEventDTO;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.domain.bo.FlowEventWaitBo;
import com.marvel.workflow.domain.bo.FlowTimerTriggerBo;
import com.marvel.workflow.domain.vo.FlowEventWaitVo;
import com.marvel.workflow.service.FlwEventWaitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.constant.EventCons;
import org.dromara.warm.flow.core.dto.EventWaitQuery;
import org.dromara.warm.flow.core.entity.EventWait;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.enums.EventType;
import org.dromara.warm.flow.core.exception.FlowException;
import org.dromara.warm.flow.core.utils.page.Page;
import org.dromara.warm.flow.core.workflow.command.ReviveEventCommand;
import org.dromara.warm.flow.core.workflow.context.WorkflowContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 定时任务（事件等待记录）服务实现。
 * <p>条件解析与合法性校验由引擎 {@link EventWaitQuery} 与门面层完成，本类只负责参数透传、
 * 引擎实体到视图对象的装配（流程名 / 业务主键）与状态文案。手动补发复用引擎
 * {@code InsService#startByTimer}，不读写等待记录，定时任务下次触发时间不受影响。</p>
 *
 * @author may
 * @since 2026/10/21
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@Slf4j
@Service
public class FlwEventWaitServiceImpl implements FlwEventWaitService {

    /**
     * 事件类型持久化值 → 页面文案。
     */
    private static final Map<String, String> EVENT_TYPE_NAMES = new LinkedHashMap<>();

    /**
     * 等待状态持久化值 → 页面文案。
     */
    private static final Map<String, String> STATUS_NAMES = new LinkedHashMap<>();

    static {
        EVENT_TYPE_NAMES.put(EventType.MESSAGE_START.getValue(), "消息启动");
        EVENT_TYPE_NAMES.put(EventType.TIMER_START.getValue(), "定时启动");
        EVENT_TYPE_NAMES.put(EventType.TIMER_CATCH.getValue(), "定时捕获");
        EVENT_TYPE_NAMES.put(EventType.MESSAGE_CATCH.getValue(), "消息捕获");
        EVENT_TYPE_NAMES.put(EventType.MESSAGE_THROW.getValue(), "消息抛出");
        EVENT_TYPE_NAMES.put(EventType.TIMER_BOUNDARY.getValue(), "定时边界");
        EVENT_TYPE_NAMES.put(EventType.MESSAGE_BOUNDARY.getValue(), "消息边界");
        EVENT_TYPE_NAMES.put(EventType.TERMINATE_END.getValue(), "终止结束");
        EVENT_TYPE_NAMES.put(EventType.MESSAGE_END.getValue(), "消息结束");
        EVENT_TYPE_NAMES.put(EventType.ERROR_CATCH.getValue(), "错误捕获");
        EVENT_TYPE_NAMES.put(EventType.ERROR_BOUNDARY.getValue(), "错误边界");

        STATUS_NAMES.put(EventCons.STATUS_WAITING, "待触发");
        STATUS_NAMES.put(EventCons.STATUS_RETRY, "重试中");
        STATUS_NAMES.put(EventCons.STATUS_RUNNING, "执行中");
        STATUS_NAMES.put(EventCons.STATUS_CANCELLED, "已取消");
        STATUS_NAMES.put(EventCons.STATUS_DEAD, "已死");
        STATUS_NAMES.put(EventCons.STATUS_SUCCESS, "成功");
    }

    @Override
    public PageResult<FlowEventWaitVo> queryPageList(FlowEventWaitBo bo) {
        Page<EventWait> page = FlowEngine.workflow().pageEventWaits(bo.toQuery());
        List<EventWait> items = page.getList() == null ? List.of() : page.getList();
        boolean timerEnabled = FlowEngine.getFlowConfig().isTimerEnabled();
        List<FlowEventWaitVo> rows = new ArrayList<>(items.size());
        for (EventWait wait : items) {
            FlowEventWaitVo vo = toVo(wait);
            vo.setTimerEnabled(timerEnabled);
            rows.add(vo);
        }
        return PageResult.build(rows, page.getTotal());
    }

    @Override
    public Map<String, Long> summary(FlowEventWaitBo bo) {
        Map<String, Long> summary = new LinkedHashMap<>();
        summary.put("waiting", countByStatus(bo, EventCons.STATUS_WAITING));
        summary.put("retry", countByStatus(bo, EventCons.STATUS_RETRY));
        summary.put("running", countByStatus(bo, EventCons.STATUS_RUNNING));
        summary.put("dead", countByStatus(bo, EventCons.STATUS_DEAD));
        summary.put("cancelled", countByStatus(bo, EventCons.STATUS_CANCELLED));
        return summary;
    }

    @Override
    public FlowEventWaitVo queryById(Long id) {
        EventWait wait = FlowEngine.eventWaitService().getById(id);
        if (wait == null) {
            return null;
        }
        FlowEventWaitVo vo = toVo(wait);
        vo.setTimerEnabled(FlowEngine.getFlowConfig().isTimerEnabled());
        return vo;
    }

    @Lock4j(keys = {"#bo.waitId"})
    @Override
    public Long manualTrigger(FlowTimerTriggerBo bo) {
        if (bo == null || bo.getWaitId() == null) {
            throw new ServiceException("事件等待记录主键不能为空");
        }
        EventWait wait = FlowEngine.eventWaitService().getById(bo.getWaitId());
        if (wait == null) {
            throw new ServiceException("事件等待记录不存在: " + bo.getWaitId());
        }
        if (!EventType.TIMER_START.getValue().equals(wait.getEventType())) {
            throw new ServiceException("只有定时启动任务支持手动触发，当前事件类型为 " + wait.getEventType());
        }
        String finalBusinessId = StringUtils.isNotBlank(bo.getBusinessId())
            ? bo.getBusinessId().trim()
            : String.valueOf(IdWorker.getId());
        WorkflowContext context = WorkflowContext.create(LoginHelper.getUserIdStr());
        try {
            Instance instance = FlowEngine.insService().startByTimer(finalBusinessId, wait.getDefinitionId()
                , wait.getNodeCode(), bo.getVariables(), context);
            return instance.getId();
        } catch (FlowException e) {
            log.warn("定时启动任务手动补发失败 waitId={} 原因={}", bo.getWaitId(), e.getMessage());
            throw new ServiceException(e.getMessage());
        }
    }

    @Override
    public void revive(Long id) {
        ReviveEventCommand command = new ReviveEventCommand();
        command.setEventWaitId(id);
        try {
            FlowEngine.workflow().reviveEvent(command);
        } catch (FlowException e) {
            log.warn("事件等待记录复活失败 waitId={} 原因={}", id, e.getMessage());
            throw new ServiceException(e.getMessage());
        }
    }

    /**
     * 统计某一状态下的等待记录数量。
     *
     * @param bo     查询参数（其中状态条件被覆盖）
     * @param status 等待状态
     * @return 记录数量
     */
    private long countByStatus(FlowEventWaitBo bo, String status) {
        EventWaitQuery query = bo.toQuery();
        query.setStatuses(List.of(status));
        return FlowEngine.workflow().countEventWaits(query);
    }

    /**
     * 引擎等待记录 → 视图对象。
     *
     * @param wait 引擎等待记录
     * @return 视图对象
     */
    private FlowEventWaitVo toVo(EventWait wait) {
        FlowEventWaitVo vo = new FlowEventWaitVo();
        vo.setId(wait.getId());
        vo.setDefinitionId(wait.getDefinitionId());
        vo.setInstanceId(wait.getInstanceId());
        vo.setNodeCode(wait.getNodeCode());
        vo.setEventType(wait.getEventType());
        vo.setEventName(wait.getEventName());
        vo.setAttachedTaskId(wait.getAttachedTaskId());
        vo.setTriggerType(wait.getTriggerType());
        vo.setTriggerInterval(wait.getTriggerInterval());
        vo.setNextTriggerAt(wait.getNextTriggerAt());
        vo.setTimezone(wait.getTimezone());
        vo.setRepeatCount(wait.getRepeatCount());
        vo.setMaxRepeatCount(wait.getMaxRepeatCount());
        vo.setStatus(wait.getStatus());
        vo.setRetryCount(wait.getRetryCount());
        vo.setMaxRetryCount(wait.getMaxRetryCount());
        vo.setRetryAt(wait.getRetryAt());
        vo.setPayload(wait.getPayload());
        vo.setLastError(wait.getLastError());
        vo.setCreateTime(wait.getCreateTime());
        vo.setUpdateTime(wait.getUpdateTime());
        vo.setEventTypeName(EVENT_TYPE_NAMES.getOrDefault(wait.getEventType(), wait.getEventType()));
        vo.setStatusName(STATUS_NAMES.getOrDefault(wait.getStatus(), wait.getStatus()));
        if (wait.getDefinitionId() != null) {
            var definition = FlowEngine.defService().getById(wait.getDefinitionId());
            vo.setFlowName(definition == null ? null : definition.getFlowName());
        }
        if (wait.getInstanceId() != null) {
            var instance = FlowEngine.insService().getById(wait.getInstanceId());
            vo.setBusinessId(instance == null ? null : instance.getBusinessId());
        }
        return vo;
    }

    /**
     * 外部消息按流程编码和事件名称启动新实例。
     *
     * @param request 消息启动参数，业务 ID 由调用方提供
     * @return 新建流程实例 ID
     */
    @Transactional(rollbackFor = Exception.class)
    Long startByMessageEvent(StartMessageEventDTO request) {
        if (request == null) {
            throw new ServiceException("消息启动参数不能为空");
        }
        return FlowEngine.insService().startByMessage(request.getBusinessId(), request.getFlowCode(),
            request.getEventName(), request.getPayload(), WorkflowContext.create(request.getHandler())).getId();
    }

    /**
     * 触发实例中等待的消息捕获或消息边界事件。重复投递时引擎保持实例不变。
     *
     * @param request 消息事件参数
     * @return 流程实例 ID
     */
    @Transactional(rollbackFor = Exception.class)
    Long triggerMessageEvent(TriggerMessageEventDTO request) {
        if (request == null) {
            throw new ServiceException("消息事件参数不能为空");
        }
        return FlowEngine.insService().triggerMessage(request.getInstanceId(), request.getEventName(),
            request.getPayload(), WorkflowContext.create(request.getHandler())).getId();
    }

    /**
     * 手动发起定时启动事件，不改变等待记录及下一次自动触发时间。
     *
     * @param request 定时启动参数，业务 ID 留空时生成数字雪花 ID
     * @return 新建流程实例 ID
     */
    @Transactional(rollbackFor = Exception.class)
    Long startByTimerEvent(StartTimerEventDTO request) {
        if (request == null) {
            throw new ServiceException("定时启动参数不能为空");
        }
        String businessId = StringUtils.isNotBlank(request.getBusinessId())
            ? request.getBusinessId().trim() : String.valueOf(IdWorker.getId());
        return FlowEngine.insService().startByTimer(businessId, request.getDefinitionId(),
            request.getNodeCode(), request.getPayload(), WorkflowContext.create(request.getHandler())).getId();
    }

    /**
     * 从实例级错误捕获节点处理外部错误。
     *
     * @param instanceId   流程实例 ID
     * @param errorCode    错误码，精确匹配优先于通配
     * @param errorMessage 错误描述
     * @return 错误事件已被处理时返回 true
     */
    @Transactional(rollbackFor = Exception.class)
    boolean throwInstanceErrorEvent(Long instanceId, String errorCode, String errorMessage) {
        return FlowEngine.insService().throwError(instanceId, errorCode, errorMessage);
    }

    /**
     * 从当前待办的错误边界节点处理外部错误。
     *
     * @param taskId       当前待办任务 ID
     * @param errorCode    错误码，精确匹配优先于通配
     * @param errorMessage 错误描述
     * @return 错误事件已被处理时返回 true
     */
    @Transactional(rollbackFor = Exception.class)
    boolean throwTaskErrorEvent(Long taskId, String errorCode, String errorMessage) {
        return FlowEngine.taskService().throwError(taskId, errorCode, errorMessage);
    }

}
