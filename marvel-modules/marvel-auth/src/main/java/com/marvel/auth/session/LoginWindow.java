package com.marvel.auth.session;

import java.util.List;
import java.util.ArrayList;
import org.springframework.stereotype.Component;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/** 单实例登录窗口。仅在分配时间戳和权限事务提交时互斥，不在校验密码时持锁。 */
@Component
public class LoginWindow {
    private final ReentrantLock boundary = new ReentrantLock();
    private final Set<Attempt> active = new HashSet<>();
    private long lastCommit;

    public Attempt begin() {
        boundary.lock();
        try {
            Attempt attempt = new Attempt(Math.max(System.currentTimeMillis(), lastCommit + 1));
            active.add(attempt);
            return attempt;
        } finally {
            boundary.unlock();
        }
    }

    long beforeCommit() {
        boundary.lock();
        return Math.max(System.currentTimeMillis(), lastCommit + 1);
    }

    void completed(Set<Long> users, long cutoff, boolean committed) {
        try {
            if (committed) {
                lastCommit = cutoff;
                active.forEach(attempt -> attempt.changed.add(users));
            }
        } finally {
            boundary.unlock();
        }
    }

    public final class Attempt implements AutoCloseable {
        private final long start;
        private final List<Set<Long>> changed = new ArrayList<>();

        private Attempt(long start) {
            this.start = start;
        }

        public long start() {
            return start;
        }

        @Override
        public void close() {
            boundary.lock();
            try {
                active.remove(this);
            } finally {
                boundary.unlock();
            }
        }

        public boolean invalidated(Long userId) {
            close();
            return changed.stream().anyMatch(users -> users.contains(userId));
        }
    }
}
