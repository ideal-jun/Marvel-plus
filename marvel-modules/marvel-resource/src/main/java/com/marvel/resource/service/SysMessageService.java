package com.marvel.resource.service;

import com.marvel.resource.api.MessageApi;
import com.marvel.resource.domain.vo.SysMessageBoxVo;

/** 消息中心服务。 */
public interface SysMessageService extends MessageApi {

    /**
     * 查询当前用户消息盒子数据
     * 按系统消息、通知公告、工作流消息分类返回
     *
     * @param userId 用户ID
     * @return 分类消息盒子数据
     */
    SysMessageBoxVo queryMessageBox(Long userId);
}
