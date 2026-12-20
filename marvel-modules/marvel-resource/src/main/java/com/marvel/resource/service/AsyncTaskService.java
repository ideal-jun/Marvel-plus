package com.marvel.resource.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.resource.domain.AsyncTask;
import java.util.List;

public interface AsyncTaskService {
    record Payload(String destination, String subject, String body) {}

    void enqueue(String type, String businessKey, Payload payload);
    PageResult<AsyncTask> list(String type, String status, PageQuery page);
    List<AsyncTask> candidates();
    boolean claim(AsyncTask task);
    void finish(AsyncTask task, String error);
    void retry(String id);
    int clean(long before);
    long count(String status);
}
