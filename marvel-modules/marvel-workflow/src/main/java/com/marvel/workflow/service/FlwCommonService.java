package com.marvel.workflow.service;

import com.marvel.common.core.enums.BusinessStatusEnum;
import com.marvel.system.api.dto.UserDTO;

import java.util.List;

/** 工作流公共操作服务。 */
public interface FlwCommonService {

    /**
     * 发送消息给指定用户列表
     *
     * @param messageType 消息类型列表
     * @param message     消息内容
     * @param subject     邮件标题
     * @param userList    接收用户列表
     */
    void sendMessage(List<String> messageType, String message, String subject, List<UserDTO> userList);

    /**
     * 发送流程结果通知。
     *
     * @param flowName    流程名称
     * @param status      业务状态
     * @param messageType 消息类型列表
     * @param userList    接收用户列表
     */
    void sendResultMessage(String flowName, BusinessStatusEnum status, List<String> messageType, List<UserDTO> userList);

    /**
     * 发送消息给指定用户列表。
     *
     * @param messageType 消息类型列表
     * @param message     消息内容
     * @param subject     邮件标题
     * @param userList    接收用户列表
     * @param path        前端跳转路径
     */
    void sendMessage(List<String> messageType, String message, String subject, List<UserDTO> userList, String path);

    /**
     * 申请人节点编码
     *
     * @param definitionId 流程定义id
     * @return 申请人节点编码
     */
    String applyNodeCode(Long definitionId);
}
