package com.marvel.workflow.service;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.workflow.mapper.FlwCategoryMapper;
import com.marvel.workflow.mapper.FlwInstanceMapper;
import com.marvel.workflow.service.impl.FlwInstanceServiceImpl;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowInstanceMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FlwInstanceProgressTest {

    @Test
    void instanceIdAloneLoadsProgress() {
        FlowInstanceMapper instanceMapper = mock(FlowInstanceMapper.class);
        FlowHisTaskMapper historyMapper = mock(FlowHisTaskMapper.class);
        FlwTaskService taskService = mock(FlwTaskService.class);
        FlwInstanceService service = service(instanceMapper, historyMapper, taskService);
        FlowInstance instance = mock(FlowInstance.class);
        when(instance.getId()).thenReturn(12L);
        when(instanceMapper.selectById(12L)).thenReturn(instance);
        when(taskService.selectByInstId(12L)).thenReturn(List.of());
        when(historyMapper.selectList(any())).thenReturn(List.of());

        assertEquals(12L, service.flowHisTaskList(12L, null).get("instanceId"));
        verify(instanceMapper).selectById(12L);
    }

    @Test
    void rejectsMismatchedIdsBeforeLoadingTasks() {
        FlowInstanceMapper instanceMapper = mock(FlowInstanceMapper.class);
        FlowHisTaskMapper historyMapper = mock(FlowHisTaskMapper.class);
        FlwTaskService taskService = mock(FlwTaskService.class);
        FlwInstanceService service = service(instanceMapper, historyMapper, taskService);
        FlowInstance instance = mock(FlowInstance.class);
        when(instance.getBusinessId()).thenReturn("business-1");
        when(instanceMapper.selectById(12L)).thenReturn(instance);

        assertThrows(ServiceException.class, () -> service.flowHisTaskList(12L, "business-2"));
        verifyNoInteractions(taskService, historyMapper);
    }

    @Test
    void matchingIdsLoadSameInstance() {
        FlowInstanceMapper instanceMapper = mock(FlowInstanceMapper.class);
        FlowHisTaskMapper historyMapper = mock(FlowHisTaskMapper.class);
        FlwTaskService taskService = mock(FlwTaskService.class);
        FlwInstanceService service = service(instanceMapper, historyMapper, taskService);
        FlowInstance instance = mock(FlowInstance.class);
        when(instance.getId()).thenReturn(12L);
        when(instance.getBusinessId()).thenReturn("business-1");
        when(instanceMapper.selectById(12L)).thenReturn(instance);
        when(taskService.selectByInstId(12L)).thenReturn(List.of());
        when(historyMapper.selectList(any())).thenReturn(List.of());

        assertEquals(12L, service.flowHisTaskList(12L, "business-1").get("instanceId"));
        verify(instanceMapper).selectById(12L);
    }

    private FlwInstanceService service(FlowInstanceMapper instanceMapper,
                                           FlowHisTaskMapper historyMapper, FlwTaskService taskService) {
        return new FlwInstanceServiceImpl(mock(InsService.class), mock(DefService.class),
            mock(TaskService.class), historyMapper, instanceMapper, taskService,
            mock(FlwInstanceMapper.class), mock(FlwCategoryMapper.class));
    }
}
