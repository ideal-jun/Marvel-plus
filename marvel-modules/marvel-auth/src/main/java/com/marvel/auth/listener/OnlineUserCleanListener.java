package com.marvel.auth.listener;

import com.marvel.auth.service.SessionService;
import com.marvel.system.api.event.OnlineUserCleanEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class OnlineUserCleanListener {

    private final SessionService sessions;
    private final JdbcTemplate jdbc;

    @EventListener
    public void record(OnlineUserCleanEvent event) {
        if (event.userIds().isEmpty()) {
            return;
        }
        jdbc.batchUpdate("insert into sys_session_revocation(event_id,user_id,cutoff_ms) values (?,?,?)",
            event.userIds(), 200, (statement, id) -> {
                statement.setString(1, UUID.randomUUID().toString());
                statement.setLong(2, id);
                statement.setLong(3, event.cutoff());
            });
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void afterCommit(OnlineUserCleanEvent event) {
        try {
            sessions.logoutByUsers(event.userIds(), event.cutoff());
        } catch (RuntimeException ex) {
            log.error("会话清理未完成，后台将重试", ex);
        }
    }

    // 延迟复查覆盖权限变更时仍在登录中的请求。仅在清理成功后删除记录。
    @Scheduled(fixedDelay = 15000)
    public void retry() {
        var rows = jdbc.query("select event_id,user_id,cutoff_ms from sys_session_revocation where cutoff_ms < ?",
            (rs, index) -> new Pending(rs.getString(1), rs.getLong(2), rs.getLong(3)),
            System.currentTimeMillis() - 30000);
        for (Pending row : rows) {
            try {
                sessions.logoutByUsers(List.of(row.userId()), row.cutoff());
                jdbc.update("delete from sys_session_revocation where event_id=?", row.id());
            } catch (RuntimeException ex) {
                log.error("会话清理待重试，事件 {}", row.id(), ex);
            }
        }
    }

    private record Pending(String id, long userId, long cutoff) {}
}
