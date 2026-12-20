package com.marvel.resource.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.resource.domain.AsyncTask;
import com.marvel.resource.mapper.AsyncTaskMapper;
import com.marvel.resource.service.AsyncTaskService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AsyncTaskServiceImpl implements AsyncTaskService {
    private final AsyncTaskMapper mapper;
    private static final int MAX_ATTEMPTS = 5;

    @Override
    public void enqueue(String businessKey, Payload payload) {
        String type = switch (payload) {
            case Mail ignored -> "MAIL";
            case Sms ignored -> "SMS";
            case OssDelete ignored -> "OSS_DELETE";
        };
        AsyncTask task = new AsyncTask();
        task.setTaskId(UUID.randomUUID().toString());
        LoggerFactory.getLogger(AsyncTaskServiceImpl.class).info("登记任务 {} {}", type, task.getTaskId());
        task.setTaskType(type);
        task.setBusinessKey(type + ":" + (businessKey == null ? task.getTaskId() : businessKey));
        task.setPayload(JsonUtils.toJsonString(payload));
        task.setCreateTime(System.currentTimeMillis());
        task.setStatus("WAITING");
        task.setRetryCount(0);
        task.setNextRetryTime(task.getCreateTime());
        task.setLockedUntil(0L);
        mapper.insert(task);
    }

    @Override
    public PageResult<AsyncTask> list(String type, String status, PageQuery page) {
        Page<AsyncTask> result = mapper.selectPage(page.build(), Wrappers.<AsyncTask>lambdaQuery()
            .eq(type != null && !type.isBlank(), AsyncTask::getTaskType, type)
            .eq(status != null && !status.isBlank(), AsyncTask::getStatus, status)
            .orderByDesc(AsyncTask::getCreateTime, AsyncTask::getTaskId));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<AsyncTask> candidates() {
        long now = System.currentTimeMillis();
        return mapper.selectPage(new Page<AsyncTask>(1, 20, false), Wrappers.<AsyncTask>lambdaQuery()
            .and(q -> q.eq(AsyncTask::getStatus, "WAITING").le(AsyncTask::getNextRetryTime, now))
            .or(q -> q.eq(AsyncTask::getStatus, "RUNNING").lt(AsyncTask::getLockedUntil, now))
            .orderByAsc(AsyncTask::getNextRetryTime, AsyncTask::getTaskId)).getRecords();
    }

    @Override
    public boolean claim(AsyncTask task) {
        long now = System.currentTimeMillis();
        if ("WAITING".equals(task.getStatus()) ? task.getNextRetryTime() > now
            : !"RUNNING".equals(task.getStatus()) || task.getLockedUntil() >= now) {
            return false;
        }
        long until = now + 300_000;
        int changed = mapper.update(null, Wrappers.<AsyncTask>lambdaUpdate()
            .eq(AsyncTask::getTaskId, task.getTaskId()).eq(AsyncTask::getStatus, task.getStatus())
            .eq(AsyncTask::getLockedUntil, task.getLockedUntil())
            .eq(AsyncTask::getNextRetryTime, task.getNextRetryTime())
            .set(AsyncTask::getStatus, "RUNNING").set(AsyncTask::getLockedUntil, until));
        if (changed == 1) {
            task.setLockedUntil(until);
        }
        return changed == 1;
    }

    @Override
    public void finish(AsyncTask task, String error) {
        long now = System.currentTimeMillis();
        int count = task.getRetryCount() + (error == null ? 0 : 1);
        // 外部通知超时可能已送达，交由人工核实后重试。
        boolean retryable = "OSS_DELETE".equals(task.getTaskType()) && count < MAX_ATTEMPTS;
        String state = error == null ? "SUCCESS" : retryable ? "WAITING" : "FAILED";
        int changed = mapper.update(null, Wrappers.<AsyncTask>lambdaUpdate()
            .eq(AsyncTask::getTaskId, task.getTaskId()).eq(AsyncTask::getStatus, "RUNNING")
            .eq(AsyncTask::getLockedUntil, task.getLockedUntil())
            .set(AsyncTask::getStatus, state).set(AsyncTask::getRetryCount, count)
            .set(AsyncTask::getErrorMessage, error).set(AsyncTask::getLockedUntil, 0L)
            .set(AsyncTask::getNextRetryTime, now + (5000L << count))
            .set(error == null, AsyncTask::getPayload, null)
            .set(!"WAITING".equals(state), AsyncTask::getFinishTime, now));
        if (changed != 1) {
            throw new ServiceException("任务执行权已变更，无法更新结果");
        }
    }

    @Override
    public void retry(String id) {
        int changed = mapper.update(null, Wrappers.<AsyncTask>lambdaUpdate()
            .eq(AsyncTask::getTaskId, id).eq(AsyncTask::getStatus, "FAILED")
            .set(AsyncTask::getStatus, "WAITING").set(AsyncTask::getRetryCount, 0)
            .set(AsyncTask::getFinishTime, null).set(AsyncTask::getErrorMessage, null)
            .set(AsyncTask::getNextRetryTime, System.currentTimeMillis()));
        if (changed == 0) {
            throw new ServiceException("只能重试失败的任务");
        }
    }

    @Override
    public int clean(long before) {
        return mapper.delete(Wrappers.<AsyncTask>lambdaQuery()
            .eq(AsyncTask::getStatus, "SUCCESS").lt(AsyncTask::getFinishTime, before));
    }

    @Override
    public long count(String status) {
        return mapper.selectCount(Wrappers.<AsyncTask>lambdaQuery().eq(AsyncTask::getStatus, status));
    }
}
