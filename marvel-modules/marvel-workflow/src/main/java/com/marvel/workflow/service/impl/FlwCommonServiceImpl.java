package com.marvel.workflow.service.impl;

import com.marvel.common.core.enums.BusinessStatusEnum;
import com.marvel.common.core.enums.PushSourceEnum;
import com.marvel.common.core.enums.PushTypeEnum;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.resource.api.MailApi;
import com.marvel.resource.api.MessageApi;
import com.marvel.resource.api.SmsApi;
import com.marvel.resource.api.dto.PushPayloadDTO;
import com.marvel.system.api.dto.UserDTO;
import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.common.enums.MessageTypeEnum;
import com.marvel.workflow.service.FlwCommonService;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.entity.Node;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;

import static com.marvel.workflow.common.constant.FlowConstant.PATH_MY_DOCUMENT;

/**
 * 工作流工具
 *
 * @author LionLi
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@Service
public class FlwCommonServiceImpl implements FlwCommonService {

    private static final String DEFAULT_SUBJECT = "单据审批提醒";
    private final MessageApi messageApi;
    private final MailApi mailApi;
    private final SmsApi smsApi;

    @Override
    public void sendMessage(List<String> messageType, String message, String subject, List<UserDTO> userList) {
        sendMessage(messageType, message, subject, userList, null);
    }

    @Override
    public void sendResultMessage(String flowName, BusinessStatusEnum status, List<String> messageType, List<UserDTO> userList) {
        if (status == null || CollectionUtils.isEmpty(messageType) || CollectionUtils.isEmpty(userList)) {
            return;
        }
        // 审批结果类消息面向发起人查看，统一跳转到“我发起的”。
        String message = "您发起的【" + flowName + "】单据审批已" + status.getDesc() + "。";
        sendMessage(messageType, message, DEFAULT_SUBJECT, userList, PATH_MY_DOCUMENT);
    }

    @Override
    public void sendMessage(List<String> messageType, String message, String subject, List<UserDTO> userList, String path) {
        if (CollectionUtils.isEmpty(messageType) || CollectionUtils.isEmpty(userList)) {
            return;
        }
        List<Long> userIds = new ArrayList<>(StreamUtils.toSet(userList, UserDTO::getUserId));
        Set<String> emails = StreamUtils.toSet(userList, UserDTO::getEmail);
        emails.removeIf(StringUtils::isBlank);
        Set<String> phones = StreamUtils.toSet(userList, UserDTO::getPhoneNumber);
        phones.removeIf(StringUtils::isBlank);

        // 站内信与审批写入共享事务。投递任务与业务一起提交。
        if (messageType.contains(MessageTypeEnum.SYSTEM_MESSAGE.getCode())) {
            messageApi.publishMessage(userIds, PushPayloadDTO.of(
                PushTypeEnum.MESSAGE, PushSourceEnum.WORKFLOW, message, null, path));
        }
        if (!emails.isEmpty() && messageType.contains(MessageTypeEnum.EMAIL_MESSAGE.getCode())) {
            mailApi.send(emails, subject, message);
        }
        if (!phones.isEmpty() && messageType.contains(MessageTypeEnum.SMS_MESSAGE.getCode())) {
            smsApi.send(phones, message);
        }
    }

    @Override
    public String applyNodeCode(Long definitionId) {
        List<Node> firstBetweenNode = FlowEngine.nodeService().getFirstBetweenNode(definitionId, new HashMap<>());
        if (CollectionUtils.isEmpty(firstBetweenNode)) {
            throw new ServiceException("流程定义缺少申请人节点，请检查流程定义配置");
        }
        return firstBetweenNode.getFirst().getNodeCode();
    }
}
