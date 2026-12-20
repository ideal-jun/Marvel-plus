package com.marvel.workflow.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.system.api.dto.UserDTO;
import com.marvel.workflow.domain.dto.StartProcessReturnDTO;
import com.marvel.workflow.domain.bo.BackProcessBo;
import com.marvel.workflow.domain.bo.CompleteTaskBo;
import com.marvel.workflow.domain.bo.FlowCopyBo;
import com.marvel.workflow.domain.bo.FlowNextNodeBo;
import com.marvel.workflow.domain.bo.FlowTaskBo;
import com.marvel.workflow.domain.bo.FlowTerminationBo;
import com.marvel.workflow.domain.bo.FlowUrgeTaskBo;
import com.marvel.workflow.domain.bo.StartProcessBo;
import com.marvel.workflow.domain.bo.TaskOperationBo;
import com.marvel.workflow.domain.vo.FlowHisTaskVo;
import com.marvel.workflow.domain.vo.FlowTaskVo;
import org.dromara.warm.flow.core.entity.Node;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;

import java.util.Collection;
import java.util.List;

/** 流程任务服务。 */
public interface FlwTaskService {

    /**
     * 启动任务
     *
     * @param startProcessBo 启动流程参数
     * @return 启动后的流程实例标识与首个任务标识
     */
    StartProcessReturnDTO startWorkFlow(StartProcessBo startProcessBo);

    /**
     * 办理任务
     *
     * @param completeTaskBo 办理任务参数
     * @return 办理成功返回 {@code true}
     */
    boolean completeTask(CompleteTaskBo completeTaskBo);

    /**
     * 添加抄送人
     *
     * @param task         任务信息
     * @param flowCopyList 抄送人
     */
    void setCopy(Task task, List<FlowCopyBo> flowCopyList);

    /**
     * 查询当前用户的待办任务
     *
     * @param flowTaskBo 参数
     * @param pageQuery  分页
     * @return 当前登录人的待办任务分页结果
     */
    PageResult<FlowTaskVo> pageByTaskWait(FlowTaskBo flowTaskBo, PageQuery pageQuery);

    /**
     * 查询当前用户的已办任务
     *
     * @param flowTaskBo 参数
     * @param pageQuery  分页
     * @return 当前登录人的已办任务分页结果
     */
    PageResult<FlowHisTaskVo> pageByTaskFinish(FlowTaskBo flowTaskBo, PageQuery pageQuery);

    /**
     * 查询待办任务
     *
     * @param flowTaskBo 参数
     * @param pageQuery  分页
     * @return 全部待办任务分页结果
     */
    PageResult<FlowTaskVo> pageByAllTaskWait(FlowTaskBo flowTaskBo, PageQuery pageQuery);

    /**
     * 查询已办任务
     *
     * @param flowTaskBo 参数
     * @param pageQuery  分页
     * @return 全部已办任务分页结果
     */
    PageResult<FlowHisTaskVo> pageByAllTaskFinish(FlowTaskBo flowTaskBo, PageQuery pageQuery);

    /**
     * 查询当前用户的抄送
     *
     * @param flowTaskBo 参数
     * @param pageQuery  分页
     * @return 当前登录人收到的抄送分页结果
     */
    PageResult<FlowTaskVo> pageByTaskCopy(FlowTaskBo flowTaskBo, PageQuery pageQuery);

    /**
     * 驳回任务
     *
     * @param bo 参数
     * @return 驳回成功返回 {@code true}
     */
    boolean backProcess(BackProcessBo bo);

    /**
     * 获取可驳回的前置节点
     *
     * @param taskId      任务id
     * @param nowNodeCode 当前节点
     * @return 当前任务允许驳回的节点列表
     */
    List<Node> getBackTaskNode(Long taskId, String nowNodeCode);

    /**
     * 终止任务
     *
     * @param bo 参数
     * @return 终止成功返回 {@code true}
     */
    boolean terminationTask(FlowTerminationBo bo);

    /**
     * 按照任务id查询任务
     *
     * @param taskIdList 任务id
     * @return 任务列表
     */
    List<FlowTask> selectByIdList(Collection<Long> taskIdList);

    /**
     * 按照任务id查询任务
     *
     * @param taskId 任务id
     * @return 任务详情视图，不存在时返回 {@code null}
     */
    FlowTaskVo selectById(Long taskId);

    /**
     * 获取下一节点信息
     *
     * @param bo 参数
     * @return 当前任务在给定变量下可流转到的下一审批节点列表
     */
    List<FlowNode> getNextNodeList(FlowNextNodeBo bo);

    /**
     * 按照任务id查询任务
     *
     * @param taskId 任务id
     * @return 结果
     */
    FlowHisTask selectHisTaskById(Long taskId);

    /**
     * 按照实例id查询任务
     *
     * @param instanceId 流程实例id
     * @return 运行中的任务列表
     */
    List<FlowTask> selectByInstId(Long instanceId);

    /**
     * 按照实例id查询任务
     *
     * @param instanceIds 流程实例id
     * @return 运行中的任务列表
     */
    List<FlowTask> selectByInstIds(Collection<Long> instanceIds);

    /**
     * 判断流程是否已结束（即该流程实例下是否还有未完成的任务）
     *
     * @param instanceId 流程实例ID
     * @return true 表示任务已全部结束；false 表示仍有任务存在
     */
    boolean isTaskEnd(Long instanceId);

    /**
     * 任务操作
     *
     * @param bo            参数
     * @param taskOperation 操作类型，委派 delegateTask、转办 transferTask、加签 addSignature、减签 reductionSignature
     * @return 操作成功返回 {@code true}
     */
    boolean taskOperation(TaskOperationBo bo, String taskOperation);

    /**
     * 修改任务办理人（此方法将会批量修改所有任务的办理人）
     *
     * @param taskIdList 任务id
     * @param userId     用户id
     */
    boolean updateAssignee(Collection<Long> taskIdList, String userId);

    /**
     * 获取当前任务的所有办理人
     *
     * @param taskIds 任务id
     */
    List<UserDTO> currentTaskAllUser(List<Long> taskIds);

    /**
     * 按照节点编码查询节点
     *
     * @param nodeCode     节点编码
     * @param definitionId 流程定义id
     */
    FlowNode getByNodeCode(String nodeCode, Long definitionId);

    /**
     * 催办任务
     *
     * @param bo 参数
     */
    boolean urgeTask(FlowUrgeTaskBo bo);
}
