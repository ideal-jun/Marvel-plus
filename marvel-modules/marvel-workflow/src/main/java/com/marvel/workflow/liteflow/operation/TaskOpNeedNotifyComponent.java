package com.marvel.workflow.liteflow.operation;

import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.domain.context.TaskOperationContext;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;
import org.springframework.util.CollectionUtils;

/**
 * 判断任务操作后是否进入消息通知分支。
 *
 * @author may
 */
@ConditionalOnEnable
@LiteflowComponent("taskOpNeedNotify")
public class TaskOpNeedNotifyComponent extends NodeBooleanComponent {

    @Override
    public boolean processBoolean() {
        TaskOperationContext context = getContextBean(TaskOperationContext.class);
        return context.isResult() && !CollectionUtils.isEmpty(context.getTaskOperationBo().getMessageType());
    }

}
