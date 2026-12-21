package com.marvel.workflow.listener;

import com.marvel.common.core.enums.BusinessStatusEnum;
import com.marvel.common.core.utils.Convert;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.system.api.UserApi;
import com.marvel.system.api.dto.UserDTO;
import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.common.enums.MessageTypeEnum;
import com.marvel.workflow.event.WorkflowCopyEvent;
import com.marvel.workflow.event.WorkflowResultMessageEvent;
import com.marvel.workflow.event.WorkflowTaskMessageEvent;
import com.marvel.workflow.service.FlwCommonService;
import com.marvel.workflow.service.FlwTaskService;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;

import static com.marvel.workflow.common.constant.FlowConstant.PATH_TASK_WAITING;

/**
 * 工作流副作用事件监听器。
 *
 * @author may
 */
@ConditionalOnEnable
@Component
@RequiredArgsConstructor
public class WorkflowSideEffectListener {

    private final FlwTaskService flwTaskService;
    private final FlwCommonService flwCommonService;
    private final UserApi userApi;

    /**
     * 保存工作流抄送记录。
     *
     * @param event 工作流抄送事件
     */
    @EventListener
    public void handleCopy(WorkflowCopyEvent event) {
        flwTaskService.setCopy(event.task(), event.flowCopyList());
    }

    /**
     * 发送工作流待办消息。
     *
     * @param event 工作流待办消息事件
     */
    @EventListener
    public void handleTaskMessage(WorkflowTaskMessageEvent event) {
        List<String> messageType = event.messageType();
        String message = event.notice();
        if (CollectionUtils.isEmpty(messageType)) {
            return;
        }
        List<FlowTask> list = flwTaskService.selectByInstId(event.instanceId());
        if (CollectionUtils.isEmpty(list)) {
            return;
        }
        if (StringUtils.isBlank(message)) {
            message = "有新的【" + event.flowName() + "】单据已经提交至您，请您及时处理。";
        }
        List<UserDTO> userList = flwTaskService.currentTaskAllUser(StreamUtils.toList(list, FlowTask::getId));
        if (CollectionUtils.isEmpty(userList)) {
            return;
        }
        // 发给当前处理人的工作流消息统一进入“我的待办”。
        flwCommonService.sendMessage(messageType, message, "单据审批提醒", userList, PATH_TASK_WAITING);
    }

    /**
     * 发送工作流结果消息。
     *
     * @param event 工作流结果消息事件
     */
    @EventListener
    public void handleResultMessage(WorkflowResultMessageEvent event) {
        if (!StringUtils.equalsAny(event.status(), BusinessStatusEnum.FINISH.getStatus(), BusinessStatusEnum.BACK.getStatus())) {
            return;
        }
        Long createBy = Convert.toLong(event.createBy(), null);
        if (createBy == null) {
            return;
        }
        BusinessStatusEnum status = BusinessStatusEnum.getByStatus(event.status());
        if (status == null) {
            return;
        }
        UserDTO initiator = userApi.selectById(createBy);
        if (initiator == null || initiator.getUserId() == null) {
            return;
        }
        List<String> messageType = !CollectionUtils.isEmpty(event.messageType())
            ? event.messageType()
            : Collections.singletonList(MessageTypeEnum.SYSTEM_MESSAGE.getCode());
        flwCommonService.sendResultMessage(event.flowName(), status, messageType, Collections.singletonList(initiator));
    }

}
