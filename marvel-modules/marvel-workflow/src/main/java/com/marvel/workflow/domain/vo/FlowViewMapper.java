package com.marvel.workflow.domain.vo;

import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/** 流程引擎使用 Date，展示时间按应用本地时区转换。关联字段由各查询服务补齐。 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface FlowViewMapper {
    FlowViewMapper INSTANCE = Mappers.getMapper(FlowViewMapper.class);

    List<FlowDefinitionVo> definitions(List<FlowDefinition> definitions);
    FlowInstanceVo instance(FlowInstance instance);
    FlowTaskVo task(Task task);
    List<FlowHisTaskVo> running(List<FlowTask> tasks);
    List<FlowHisTaskVo> history(List<FlowHisTask> tasks);

    default LocalDateTime localTime(Date date) {
        return date == null ? null : LocalDateTime.ofInstant(Instant.ofEpochMilli(date.getTime()), ZoneId.systemDefault());
    }
}
