package com.marvel.resource.task;

import com.marvel.resource.mapper.SysOssConfigMapper;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.resource.domain.AsyncTask;
import com.marvel.resource.infrastructure.oss.factory.OssFactory;
import com.marvel.resource.service.AsyncTaskService;
import com.marvel.resource.service.MailService;
import com.marvel.resource.service.SmsService;
import java.time.Duration;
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

    private final SysOssConfigMapper configs;

    @Scheduled(fixedDelay = 5000)
    public void poll() {
        for (AsyncTask task : tasks.candidates()) {
            try (var ignored = MDC.putCloseable("traceId", task.getTaskId())) {
                if (tasks.claim(task)) {
                    tasks.finish(task, execute(task));
                }
            } catch (RuntimeException ex) {
                log.error("任务 {} 状态更新失败", task.getTaskId(), ex);
            }
        }
    }

    private String execute(AsyncTask task) {
        if ("RUNNING".equals(task.getStatus()) && !"OSS_DELETE".equals(task.getTaskType())) {
            return "投递结果未知，请核实后重试";
        }
        try {
            String json = task.getPayload();
            switch (task.getTaskType()) {
                case "MAIL" -> {
                    var data = JsonUtils.parseObject(json, AsyncTaskService.Mail.class);
                    mail.deliver(data.destination(), data.subject(), data.body());
                }
                case "SMS" -> {
                    var data = JsonUtils.parseObject(json, AsyncTaskService.Sms.class);
                    sms.deliver(data.destination(), data.body());
                }
                case "OSS_DELETE" -> {
                    var data = JsonUtils.parseObject(json, AsyncTaskService.OssDelete.class);
                    var config = configs.requireByKey(data.destination());
                    if (!AsyncTaskService.Target.of(config).equals(data.target())) {
                        return "存储目标不匹配，请核实原始配置";
                    }
                    OssFactory.forDeletion(config).delete(data.body());
                }
                default -> throw new IllegalArgumentException("未知任务类型");
            }
            return null;
        } catch (RuntimeException ex) {
            String error = ex.getClass().getSimpleName();
            log.warn("任务 {} 执行失败 {}", task.getTaskId(), error);
            return error;
        }
    }

    @Scheduled(cron = "0 20 3 * * *")
    public void purge() {
        tasks.clean(System.currentTimeMillis() - Duration.ofDays(30).toMillis());
    }
}
