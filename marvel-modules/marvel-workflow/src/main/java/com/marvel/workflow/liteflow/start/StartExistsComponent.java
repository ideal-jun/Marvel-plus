package com.marvel.workflow.liteflow.start;

import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.domain.context.StartProcessContext;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;

/**
 * 判断启动流程时是否走已有实例续提交分支。
 *
 * @author may
 */
@ConditionalOnEnable
@LiteflowComponent("startExists")
public class StartExistsComponent extends NodeBooleanComponent {

    @Override
    public boolean processBoolean() {
        StartProcessContext context = getContextBean(StartProcessContext.class);
        return context.getExistingInstance() != null;
    }

}
