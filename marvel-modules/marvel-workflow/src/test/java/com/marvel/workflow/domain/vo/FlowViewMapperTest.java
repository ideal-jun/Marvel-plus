package com.marvel.workflow.domain.vo;

import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FlowViewMapperTest {
    @Test
    void preservesLocalTimeAndCalculatesDuration() {
        LocalDateTime start = LocalDateTime.of(2026, 5, 11, 12, 30);
        FlowHisTask task = new FlowHisTask();
        task.setCreateTime(Date.from(start.atZone(ZoneId.systemDefault()).toInstant()));
        task.setUpdateTime(new Date(task.getCreateTime().getTime() + 61_000));
        var view = FlowViewMapper.INSTANCE.history(List.of(task)).getFirst();
        assertEquals(start, view.getCreateTime());
        assertEquals(start.plusSeconds(61), view.getUpdateTime());
        assertEquals("1分1秒", view.getRunDuration());
    }
}
