package com.marvel.workflow.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.workflow.domain.bo.FlowEventWaitBo;
import com.marvel.workflow.domain.bo.FlowTimerTriggerBo;
import com.marvel.workflow.domain.vo.FlowEventWaitVo;

import java.util.Map;

/** 流程事件等待记录服务。 */
public interface FlwEventWaitService {

    /**
     * 分页查询事件等待记录。
     *
     * @param bo 查询条件
     * @return 分页等待记录
     */
    PageResult<FlowEventWaitVo> queryPageList(FlowEventWaitBo bo);

    /**
     * 按同一组筛选条件统计各状态等待记录数量。
     *
     * @param bo 查询条件
     * @return 各状态计数
     */
    Map<String, Long> summary(FlowEventWaitBo bo);

    /**
     * 查询单条等待记录详情。
     *
     * @param id 事件等待记录主键
     * @return 等待记录详情，不存在时返回 null
     */
    FlowEventWaitVo queryById(Long id);

    /**
     * 手动补发一次定时启动任务（运维应急）。
     * <p>
     * 只做「按定义 + 事件节点直接发起」，<b>不读写等待记录</b>：定时任务的下次触发时间保持原样，
     * 提前补发不会吞掉当天的正常触发。业务主键优先取调用方传入值，留空时用雪花 long 型 id
     * （与宿主其它业务表主键同型，便于下游按 long 解析），天然不会与定时触发的
     * {@code T{waitId}_{计划时间}} 撞号。加分布式锁防止同机/多机双击连发。
     *
     * @param bo 补发参数
     * @return 新建实例主键
     */
    Long manualTrigger(FlowTimerTriggerBo bo);

    /**
     * 复活已死的事件等待记录，复用引擎的状态校验、排期重算与乐观锁更新。
     *
     * @param id 事件等待记录主键
     */
    void revive(Long id);
}
