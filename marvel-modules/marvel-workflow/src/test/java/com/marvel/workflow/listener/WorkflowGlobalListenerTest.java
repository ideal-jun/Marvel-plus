package com.marvel.workflow.listener;

import com.marvel.workflow.handler.FlowProcessEventHandler;
import com.marvel.workflow.service.FlwTaskService;
import org.dromara.warm.flow.core.entity.Node;
import org.dromara.warm.flow.core.enums.EventType;
import org.dromara.warm.flow.core.spi.ListenerVariable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WorkflowGlobalListenerTest {

    @Test
    void registeringCatchBeforeStartIsNotTaskCompletion() {
        var tasks = mock(FlwTaskService.class);
        var handler = mock(FlowProcessEventHandler.class);
        var listener = new WorkflowGlobalListener(null, tasks, null, handler, null, null);
        var context = mock(ListenerVariable.class);
        var node = mock(Node.class);
        when(context.getNode()).thenReturn(node);
        when(context.getNextTasks()).thenReturn(List.of());
        for (var type : List.of(EventType.TIMER_CATCH, EventType.MESSAGE_CATCH)) {
            when(node.getEventType()).thenReturn(type.getValue());
            listener.finish(context);
        }
        verifyNoInteractions(tasks, handler);
    }
}
