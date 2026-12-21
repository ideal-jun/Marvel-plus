package com.marvel.resource.api;

import com.marvel.resource.api.dto.PushPayloadDTO;

import java.util.List;

/**
 * 通用 消息服务
 *
 * @author Lion Li
 */
public interface MessageApi {

    /**
     * 批量发布消息给指定用户列表
     *
     * @param userIds 用户ID集合
     * @param payload 消息推送体
     */
    void publishMessage(List<Long> userIds, PushPayloadDTO payload);

    /**
     * 发布全局广播自定义消息体
     *
     * @param payload 消息推送体
     */
    void publishAll(PushPayloadDTO payload);

    /** 撤下公告广播，保留历史消息及阅读记录。 */
    void withdrawNotice(Long noticeId);

}
