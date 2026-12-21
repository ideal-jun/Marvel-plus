package com.marvel.workflow.event;

import com.marvel.workflow.domain.bo.FlowCopyBo;
import org.dromara.warm.flow.core.entity.Task;
import org.springframework.util.CollectionUtils;

import java.util.List;

/**
 * 工作流抄送事件。
 *
 * @param task         当前任务
 * @param flowCopyList 抄送人列表
 */
public record WorkflowCopyEvent(Task task, List<FlowCopyBo> flowCopyList) {

    public WorkflowCopyEvent {
        if (!CollectionUtils.isEmpty(flowCopyList)) {
            flowCopyList = List.copyOf(flowCopyList);
        }
    }

}
