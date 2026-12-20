package com.marvel.resource.service;

import com.marvel.resource.domain.SysOssConfig;
import java.util.Objects;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.resource.domain.AsyncTask;
import java.util.List;

public interface AsyncTaskService {
    sealed interface Payload permits Mail, Sms, OssDelete {}
    record Mail(String destination, String subject, String body) implements Payload {}
    record Sms(String destination, String body) implements Payload {}
    record OssDelete(String destination, String body, Target target) implements Payload {}
    record Target(String endpoint, String bucket, String region, String https) {
        public static Target of(SysOssConfig config) {
            return new Target(config.getEndpoint(), config.getBucketName(),
                Objects.toString(config.getRegion(), ""), config.getIsHttps());
        }
    }

    void enqueue(String businessKey, Payload payload);
    PageResult<AsyncTask> list(String type, String status, PageQuery page);
    List<AsyncTask> candidates();
    boolean claim(AsyncTask task);
    void finish(AsyncTask task, String error);
    void retry(String id);
    int clean(long before);
    long count(String status);
}
