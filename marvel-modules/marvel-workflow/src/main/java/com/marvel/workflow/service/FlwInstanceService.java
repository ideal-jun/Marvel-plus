package com.marvel.workflow.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.workflow.domain.bo.FlowCancelBo;
import com.marvel.workflow.domain.bo.FlowInstanceBo;
import com.marvel.workflow.domain.bo.FlowInvalidBo;
import com.marvel.workflow.domain.bo.FlowVariableBo;
import com.marvel.workflow.domain.vo.FlowInstanceVo;
import org.dromara.warm.flow.orm.entity.FlowInstance;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** 流程实例服务。 */
public interface FlwInstanceService {

    /**
     * 分页查询正在运行的流程实例
     *
     * @param flowInstanceBo 流程实例
     * @param pageQuery      分页
     * @return 当前符合条件的运行中流程实例分页结果
     */
    PageResult<FlowInstanceVo> selectRunningInstanceList(FlowInstanceBo flowInstanceBo, PageQuery pageQuery);

    /**
     * 分页查询已结束的流程实例
     *
     * @param flowInstanceBo 流程实例
     * @param pageQuery      分页
     * @return 当前符合条件的已结束流程实例分页结果
     */
    PageResult<FlowInstanceVo> selectFinishInstanceList(FlowInstanceBo flowInstanceBo, PageQuery pageQuery);

    /**
     * 根据业务id查询流程实例详细信息
     *
     * @param businessId 业务id
     * @return 结果
     */
    FlowInstanceVo queryByBusinessId(Long businessId);

    /**
     * 根据业务id查询流程实例
     *
     * @param businessId 业务id
     * @return 对应的流程实例，不存在时返回 {@code null}
     */
    FlowInstance selectInstByBusinessId(String businessId);

    /**
     * 按照实例id查询流程实例
     *
     * @param instanceId 实例id
     * @return 实例详情，不存在时返回 {@code null}
     */
    FlowInstance selectInstById(Long instanceId);

    /**
     * 按照实例id查询流程实例
     *
     * @param instanceIds 实例id
     * @return 实例列表
     */
    List<FlowInstance> selectInstListByIdList(Collection<Long> instanceIds);

    /**
     * 按照业务id删除流程实例
     *
     * @param businessIds 业务id
     * @return 删除成功返回 {@code true}，未找到实例时返回 {@code false}
     */
    boolean deleteByBusinessIds(List<String> businessIds);

    /**
     * 按照实例id删除流程实例
     *
     * @param instanceIds 实例id
     * @return 删除成功返回 {@code true}，未找到实例时返回 {@code false}
     */
    boolean deleteByInstanceIds(Collection<Long> instanceIds);

    /**
     * 按照实例id删除已完成的流程实例
     *
     * @param instanceIds 实例id
     * @return 删除成功返回 {@code true}，未找到实例时返回 {@code false}
     */
    boolean deleteHisByInstanceIds(Collection<Long> instanceIds);

    /**
     * 撤销流程
     *
     * @param bo 参数
     * @return 撤销成功返回 {@code true}
     */
    boolean cancelProcessApply(FlowCancelBo bo);

    /**
     * 获取当前登陆人发起的流程实例
     *
     * @param instanceBo 流程实例
     * @param pageQuery  分页
     * @return 当前登录人发起的流程实例分页结果
     */
    PageResult<FlowInstanceVo> selectCurrentInstanceList(FlowInstanceBo instanceBo, PageQuery pageQuery);

    /**
     * 获取流程图,流程记录
     *
     * @param businessId 业务id
     * @return 包含流程记录列表和实例 id 的结果集
     */
    Map<String, Object> flowHisTaskList(String businessId);

    /**
     * 按实例 ID、业务 ID 查询流程图及历史办理记录；同时提供时须指向同一实例。
     *
     * @param instanceId 流程实例 ID，可为空
     * @param businessId 业务 ID，可为空
     * @return 流程图与办理记录
     */
    Map<String, Object> flowHisTaskList(Long instanceId, String businessId);

    /** 当前申请人的审批记录及可重新提交的申请任务。 */
    Map<String, Object> myHistory(Long instanceId);

    /**
     * 按照实例id更新状态
     *
     * @param instanceId 实例id
     * @param status     状态
     */
    void updateStatus(Long instanceId, String status);

    /**
     * 获取流程变量
     *
     * @param instanceId 实例id
     * @return 变量明细列表及原始变量字符串
     */
    Map<String, Object> instanceVariable(Long instanceId);

    /**
     * 设置流程变量
     *
     * @param bo 参数
     * @return 更新成功返回 {@code true}
     */
    boolean updateVariable(FlowVariableBo bo);

    /**
     * 设置流程变量
     *
     * @param instanceId 实例id
     * @param variable   流程变量
     */
    void setVariable(Long instanceId, Map<String, Object> variable);

    /**
     * 按任务id查询实例
     *
     * @param taskId 任务id
     * @return 任务关联的流程实例，运行中任务不存在时回退查询历史任务
     */
    FlowInstance selectByTaskId(Long taskId);

    /**
     * 作废流程
     *
     * @param bo 参数
     * @return 作废成功返回 {@code true}
     */
    boolean processInvalid(FlowInvalidBo bo);
}
