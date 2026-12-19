package com.marvel.auth.listener;

import cn.hutool.core.collection.CollUtil;
import com.marvel.auth.service.SessionService;
import com.marvel.system.api.event.OnlineUserCleanEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 在线用户清理监听器。
 *
 * @author Lion Li
 */
@Component
@RequiredArgsConstructor
public class OnlineUserCleanListener {

    private final SessionService sessionService;

    /**
     * 权限或用户角色关系变化后清理受影响的在线用户。
     *
     * @param event 在线用户清理事件
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void cleanOnlineUser(OnlineUserCleanEvent event) {
        if (event.roleId() != null) {
            sessionService.logoutByRole(event.roleId());
        }
        if (CollUtil.isNotEmpty(event.userIds())) {
            sessionService.logoutByUsers(event.userIds());
        }
    }

}
