package com.marvel.workflow.liteflow.operation;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.extern.slf4j.Slf4j;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.ValidatorUtils;
import com.marvel.common.core.validate.AddGroup;
import com.marvel.common.core.validate.EditGroup;
import com.marvel.common.security.utils.LoginHelper;
import org.dromara.warm.flow.core.workflow.context.OperatorContext;
import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.common.enums.TaskOperationEnum;
import com.marvel.workflow.domain.bo.TaskOperationBo;
import com.marvel.workflow.domain.context.TaskOperationContext;

/**
 * 准备任务操作参数。
 *
 * @author may
 */
@ConditionalOnEnable
@Slf4j
@LiteflowComponent("taskOpPrepare")
public class TaskOpPrepareComponent extends NodeComponent {

    @Override
    public void process() {
        TaskOperationContext context = getContextBean(TaskOperationContext.class);
        TaskOperationEnum op = TaskOperationEnum.getByCode(context.getTaskOperation());
        if (op == null) {
            log.error("Invalid operation type:{} ", context.getTaskOperation());
            throw new ServiceException("Invalid operation type " + context.getTaskOperation());
        }
        context.setOperation(op);

        TaskOperationBo bo = context.getTaskOperationBo();
        switch (op) {
            case DELEGATE_TASK, TRANSFER_TASK -> ValidatorUtils.validate(bo, AddGroup.class);
            case ADD_SIGNATURE, REDUCTION_SIGNATURE -> ValidatorUtils.validate(bo, EditGroup.class);
        }

        OperatorContext operator = new OperatorContext(LoginHelper.getUserIdStr());
        operator.setIgnore(LoginHelper.isSuperAdmin());
        context.setOperator(operator);
        context.setMessage(bo.getMessage());
    }

}
