package com.marvel.workflow.liteflow.instance;

import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.domain.context.InstanceDeleteContext;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;
import org.springframework.util.CollectionUtils;

/**
 * 判断删除流程实例时是否存在可执行删除的数据。
 *
 * @author may
 */
@ConditionalOnEnable
@LiteflowComponent("instanceDeleteExists")
public class InstanceDeleteExistsComponent extends NodeBooleanComponent {

    @Override
    public boolean processBoolean() {
        InstanceDeleteContext context = getContextBean(InstanceDeleteContext.class);
        return !CollectionUtils.isEmpty(context.getFlowInstances());
    }

}
