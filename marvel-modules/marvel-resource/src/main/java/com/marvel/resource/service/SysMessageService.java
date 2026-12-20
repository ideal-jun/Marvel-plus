package com.marvel.resource.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.resource.api.MessageApi;
import com.marvel.resource.domain.vo.SysMessageBoxVo;
import com.marvel.resource.domain.vo.SysMessageCountVo;
import com.marvel.resource.domain.vo.SysMessageVo;
import java.util.List;
import java.util.Map;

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

    PageResult<SysMessageVo> inbox(Long userId, String category, String filter, int page);
    long unread(Long userId);
    Map<String, Long> unreadByCategory(Long userId);
    void mark(Long userId, Long messageId, boolean hide);
    List<SysMessageCountVo> summary(Long userId);
    void clear(Long userId, String scope, String filter, long lastId, long total, long unread);
    void readAll(Long userId, String category);
}
