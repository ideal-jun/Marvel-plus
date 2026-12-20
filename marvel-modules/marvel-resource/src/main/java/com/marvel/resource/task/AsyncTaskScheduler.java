package com.marvel.resource.task;

import com.marvel.common.json.utils.JsonUtils;
import com.marvel.resource.domain.AsyncTask;
import com.marvel.resource.infrastructure.oss.factory.OssFactory;
import com.marvel.resource.service.AsyncTaskService;
import com.marvel.resource.service.MailService;
import com.marvel.resource.service.SmsService;
import java.time.Duration;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AsyncTaskScheduler {
    private final AsyncTaskService tasks;
    private final MailService mail;
    private final SmsService sms;

    @Scheduled(fixedDelay = 5000)
    public void poll() {
        for (AsyncTask task : tasks.candidates()) {
            if (!tasks.claim(task)) {
                continue;
            }
            String error = null;
            try (var ignored = MDC.putCloseable("traceId", task.getTaskId())) {
                var data = JsonUtils.parseObject(task.getPayload(), AsyncTaskService.Payload.class);
                switch (task.getTaskType()) {
                    case "MAIL" -> mail.deliver(Set.of(data.destination()), data.subject(), data.body());
                    case "SMS" -> sms.deliver(Set.of(data.destination()), data.body());
                    case "OSS_DELETE" -> OssFactory.instance(data.destination()).delete(data.body());
                    default -> throw new IllegalArgumentException("未知任务类型");
                }
            } catch (RuntimeException ex) {
                error = ex.getClass().getSimpleName();
                log.warn("任务 {} 执行失败 {}", task.getTaskId(), error);
            }
            tasks.finish(task, error);
        }
    }

    @Scheduled(cron = "0 20 3 * * *")
    public void purge() {
        tasks.clean(System.currentTimeMillis() - Duration.ofDays(30).toMillis());
    }
}
