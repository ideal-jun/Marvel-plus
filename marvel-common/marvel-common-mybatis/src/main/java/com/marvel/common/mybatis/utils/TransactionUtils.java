package com.marvel.common.mybatis.utils;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 外部通知在提交成功后执行。无事务时直接投递，不重试已提交的业务操作。 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TransactionUtils {

    public static void afterCommit(Runnable notification) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            notification.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    notification.run();
                } catch (RuntimeException ex) {
                    log.error("业务已提交，发送通知失败", ex);
                }
            }
        });
    }
}
