package com.marvel.resource.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

@Data
@TableName("sys_async_task")
public class AsyncTask {
    @TableId
    private String taskId;
    private String taskType;
    @JsonIgnore
    private String businessKey;
    @JsonIgnore
    private String payload;
    private String status;
    private Integer retryCount;
    private Long nextRetryTime;
    private Long lockedUntil;
    private String errorMessage;
    private Long createTime;
    private Long finishTime;
}
