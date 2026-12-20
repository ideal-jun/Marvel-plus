package com.marvel.auth.session;

import com.marvel.auth.mapper.SessionRevocationMapper;
import com.marvel.auth.service.SessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class SessionRevocations {
    private final SessionRevocationMapper mapper;
    private final SessionService sessions;
    private final LoginWindow window;

    public void register(Collection<Long> users) {
        if (users.isEmpty()) {
            return;
        }
        var batch = TransactionSynchronizationManager.getSynchronizations().stream()
            .filter(Batch.class::isInstance).map(Batch.class::cast).findFirst()
            .orElseGet(() -> {
                Batch created = new Batch();
                TransactionSynchronizationManager.registerSynchronization(created);
                return created;
            });
        batch.users.addAll(users);
    }

    private final class Batch implements TransactionSynchronization {
        private final Set<Long> users = new LinkedHashSet<>();
        private long cutoff;

        @Override
        public void beforeCommit(boolean readOnly) {
            cutoff = window.beforeCommit();
            mapper.save(users, cutoff);
        }

        @Override
        public void afterCompletion(int status) {
            if (cutoff == 0) {
                return;
            }
            window.completed(users, cutoff, status == STATUS_COMMITTED);
            if (status == STATUS_COMMITTED) {
                revoke(users, cutoff);
            }
        }
    }

    private void revoke(Collection<Long> users, long cutoff) {
        try {
            sessions.logoutByUsers(users, cutoff);
            mapper.complete(users, cutoff);
        } catch (RuntimeException ex) {
            log.error("会话清理待重试，用户数 {}", users.size(), ex);
        }
    }

    @Scheduled(fixedDelay = 15000)
    public void retry() {
        var pending = new HashMap<Long, Long>();
        for (var row : mapper.pending(System.currentTimeMillis() - 30000)) {
            pending.merge(row.userId(), row.cutoff(), Math::max);
        }
        pending.forEach((user, cutoff) -> revoke(List.of(user), cutoff));
    }
}
