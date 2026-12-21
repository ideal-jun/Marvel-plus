package com.marvel.workflow.config;

import org.dromara.warm.flow.orm.dao.WarmDaoImpl;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.WarmMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class WarmMapperCompatibilityTest {

    @Test
    @SuppressWarnings("unchecked")
    void engineBatchDeleteUsesCurrentMybatisPlusMethod() {
        WarmMapper<FlowTask> mapper = mock(WarmMapper.class, CALLS_REAL_METHODS);
        var ids = List.of(11L, 12L);
        doReturn(2).when(mapper).deleteByIds(ids);
        WarmDaoImpl<FlowTask> dao = mock(WarmDaoImpl.class, CALLS_REAL_METHODS);
        doReturn(mapper).when(dao).getMapper();
        assertEquals(2, dao.deleteByIds(ids));
    }
}
