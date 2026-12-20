package com.marvel.workflow.service.impl;

import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.enums.BusinessStatusEnum;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.api.UserApi;
import com.marvel.system.api.dto.UserDTO;
import com.marvel.workflow.domain.dto.StartProcessReturnDTO;
import com.marvel.workflow.common.ConditionalOnEnable;
import com.marvel.workflow.common.enums.TaskAssigneeType;
import com.marvel.workflow.domain.bo.*;
import com.marvel.workflow.domain.context.CompleteTaskContext;
import com.marvel.workflow.domain.context.StartProcessContext;
import com.marvel.workflow.domain.context.TaskOperationContext;
import com.marvel.workflow.domain.vo.FlowCopyVo;
import com.marvel.workflow.domain.vo.FlowHisTaskVo;
import com.marvel.workflow.domain.vo.FlowTaskVo;
import com.marvel.workflow.domain.vo.NodeExtVo;
import com.marvel.workflow.liteflow.utils.LiteFlowUtils;
import com.marvel.workflow.mapper.FlwCategoryMapper;
import com.marvel.workflow.mapper.FlwHisTaskMapper;
import com.marvel.workflow.mapper.FlwTaskMapper;
import com.marvel.workflow.service.FlwCommonService;
import com.marvel.workflow.service.FlwNodeExtService;
import com.marvel.workflow.service.FlwTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.constant.ExceptionCons;
import org.dromara.warm.flow.core.dto.FlowCombine;
import org.dromara.warm.flow.core.entity.*;
import org.dromara.warm.flow.core.enums.FlowStatus;
import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.core.enums.SkipType;
import org.dromara.warm.flow.core.enums.TaskStatus;
import org.dromara.warm.flow.core.enums.UserType;
import org.dromara.warm.flow.core.exception.FlowException;
import org.dromara.warm.flow.core.service.*;
import org.dromara.warm.flow.core.service.copy.CopyConfig;
import org.dromara.warm.flow.core.spi.PermissionHandler;
import org.dromara.warm.flow.core.utils.ExpressionUtil;
import org.dromara.warm.flow.core.utils.MapUtil;
import org.dromara.warm.flow.core.workflow.command.RejectCommand;
import org.dromara.warm.flow.core.workflow.command.TerminateCommand;
import org.dromara.warm.flow.core.workflow.context.OperatorContext;
import org.dromara.warm.flow.core.workflow.context.WorkflowContext;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.entity.FlowUser;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.marvel.workflow.common.constant.FlowConstant.*;

/**
 * 任务 服务层实现
 *
 * @author may
 */
@ConditionalOnEnable
@Slf4j
@RequiredArgsConstructor
@Service
public class FlwTaskServiceImpl implements FlwTaskService {

    private static final String START_PROCESS_CHAIN = "startProcessChain";
    private static final String COMPLETE_TASK_CHAIN = "completeTaskChain";
    private static final String TASK_OPERATION_CHAIN = "taskOperationChain";
    private static final Set<String> TASK_READ_ASSIGNEE_TYPES = Set.of(
        TaskAssigneeType.APPROVER.getCode(),
        TaskAssigneeType.TRANSFER.getCode(),
        TaskAssigneeType.DELEGATE.getCode(),
        TaskAssigneeType.COPY.getCode()
    );

    private final TaskService taskService;
    private final InsService insService;
    private final DefService defService;
    private final HisTaskService hisTaskService;
    private final NodeService nodeService;
    private final FlowTaskMapper flowTaskMapper;
    private final FlowHisTaskMapper flowHisTaskMapper;
    private final UserApi userApi;
    private final FlwTaskMapper flwTaskMapper;
    private final FlwHisTaskMapper flwHisTaskMapper;
    private final FlwCategoryMapper flwCategoryMapper;
    private final FlowNodeMapper flowNodeMapper;
    private final FlwCommonService flwCommonService;
    private final FlwNodeExtService flwNodeExtService;

    @Transactional(rollbackFor = Exception.class)
    @Lock4j(keys = {"#startProcessBo.flowCode + #startProcessBo.businessId"})
    @Override
    public StartProcessReturnDTO startWorkFlow(StartProcessBo startProcessBo) {
        StartProcessContext context = new StartProcessContext(startProcessBo);
        LiteFlowUtils.execute(START_PROCESS_CHAIN, context);
        return context.getStartProcessReturn();
    }

    @Transactional(rollbackFor = Exception.class)
    @Lock4j(keys = {"#completeTaskBo.taskId"})
    @Override
    public boolean completeTask(CompleteTaskBo completeTaskBo) {
        // 办理任务的业务编排交给 LiteFlow 链路，当前方法只保留事务、锁和异常透传边界。
        LiteFlowUtils.execute(COMPLETE_TASK_CHAIN, new CompleteTaskContext(completeTaskBo));
        return true;
    }

    @Override
    public void setCopy(Task task, List<FlowCopyBo> flowCopyList) {
        if (CollUtil.isEmpty(flowCopyList)) {
            return;
        }
        WorkflowContext context = WorkflowContext.create(LoginHelper.getUserIdStr());
        context.setMessage("【抄送给】" + StreamUtils.join(flowCopyList, FlowCopyBo::getNickName));
        // 抄送留痕交给引擎：按「同一待办 + 同一人」幂等，抄送人挂在抄送历史主键上，办结后仍可补抄送。
        HisTask copyHis = taskService.copy(task.getId()
            , StreamUtils.toList(flowCopyList, x -> Convert.toStr(x.getUserId())), context);
        if (ObjectUtil.isNull(copyHis)) {
            return;
        }
        // 抄送消息进入“我的抄送”，不和待办列表混用；只提醒本次真正新增的人。
        flwCommonService.sendMessage(
            List.of(com.marvel.workflow.common.enums.MessageTypeEnum.SYSTEM_MESSAGE.getCode()),
            "您收到一条新的流程抄送，请及时查看。",
            "单据抄送提醒",
            userApi.selectListByIds(StreamUtils.toList(
                StringUtils.str2List(copyHis.getCollaborator(), StringUtils.SEPARATOR, true, true), Convert::toLong)),
            PATH_TASK_COPY
        );
    }

    @Override
    public PageResult<FlowTaskVo> pageByTaskWait(FlowTaskBo flowTaskBo, PageQuery pageQuery) {
        Page<FlowTaskVo> page = flwTaskMapper.getListRunTask(pageQuery.build(), flowTaskBo, categoryIds(flowTaskBo), LoginHelper.getUserIdStr());
        this.wrapAssigneeInfo(page.getRecords());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public PageResult<FlowHisTaskVo> pageByTaskFinish(FlowTaskBo flowTaskBo, PageQuery pageQuery) {
        Page<FlowHisTaskVo> page = flwHisTaskMapper.getListFinishTask(pageQuery.build(), flowTaskBo, categoryIds(flowTaskBo), LoginHelper.getUserIdStr());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public PageResult<FlowTaskVo> pageByAllTaskWait(FlowTaskBo flowTaskBo, PageQuery pageQuery) {
        Page<FlowTaskVo> page = flwTaskMapper.getListRunTask(pageQuery.build(), flowTaskBo, categoryIds(flowTaskBo), null);
        this.wrapAssigneeInfo(page.getRecords());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 为流程任务列表封装处理人 ID（assigneeIds）
     *
     * @param taskList 流程任务列表
     */
    private void wrapAssigneeInfo(List<FlowTaskVo> taskList) {
        if (CollUtil.isEmpty(taskList)) {
            return;
        }
        List<User> associatedUsers = FlowEngine.userService().getByAssociateds(StreamUtils.toList(taskList, FlowTaskVo::getId));
        Map<Long, List<User>> taskUserMap = StreamUtils.groupByKey(associatedUsers, User::getAssociated);
        // 组装用户数据回任务列表
        for (FlowTaskVo task : taskList) {
            List<User> users = taskUserMap.get(task.getId());
            task.setAssigneeIds(StreamUtils.join(users, User::getProcessedBy));
        }
    }

    @Override
    public PageResult<FlowHisTaskVo> pageByAllTaskFinish(FlowTaskBo flowTaskBo, PageQuery pageQuery) {
        Page<FlowHisTaskVo> page = flwHisTaskMapper.getListFinishTask(pageQuery.build(), flowTaskBo, categoryIds(flowTaskBo), null);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public PageResult<FlowTaskVo> pageByTaskCopy(FlowTaskBo flowTaskBo, PageQuery pageQuery) {
        Page<FlowTaskVo> page = flwTaskMapper.getTaskCopyByPage(pageQuery.build(), flowTaskBo, categoryIds(flowTaskBo), LoginHelper.getUserIdStr());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 解析查询条件中的分类及其子分类编码集合。
     *
     * @param flowTaskBo 任务筛选条件
     * @return 分类 id 字符串集合，未指定分类时返回 {@code null}
     */
    private List<String> categoryIds(FlowTaskBo flowTaskBo) {
        if (StringUtils.isNotBlank(flowTaskBo.getCategory())) {
            List<Long> categoryIds = flwCategoryMapper.selectCategoryIdsByParentId(Convert.toLong(flowTaskBo.getCategory()));
            return StreamUtils.toList(categoryIds, Convert::toStr);
        }
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean backProcess(BackProcessBo bo) {
        Long taskId = bo.getTaskId();
        String notice = bo.getNotice();
        List<String> messageType = bo.getMessageType();
        String message = bo.getMessage();
        FlowTask task = flowTaskMapper.selectById(taskId);
        if (ObjectUtil.isNull(task)) {
            throw new ServiceException("任务不存在！");
        }
        Instance inst = insService.getById(task.getInstanceId());
        if (ObjectUtil.isNull(inst)) {
            throw new ServiceException("流程实例不存在");
        }
        BusinessStatusEnum.checkBackStatus(inst.getFlowStatus());
        Long definitionId = task.getDefinitionId();
        String applyNodeCode = flwCommonService.applyNodeCode(definitionId);

        Map<String, Object> variable = new HashMap<>();
        variable.put(MESSAGE_TYPE, messageType);
        variable.put(MESSAGE_NOTICE, notice);

        RejectCommand command = new RejectCommand();
        command.setOperator(new OperatorContext(LoginHelper.getUserIdStr()));
        command.setTaskId(task.getId());
        command.setTargetNodeCode(bo.getNodeCode());
        command.setVariables(variable);
        command.setMessage(message);
        command.setExt(bo.getFileId());
        command.setFlowStatus(applyNodeCode.equals(bo.getNodeCode()) ? FlowStatus.BACK.getKey() : FlowStatus.WAITING.getKey());
        command.setTaskStatus(TaskStatus.BACK.getKey());
        FlowEngine.workflow().reject(command);
        return true;
    }

    @Override
    public List<Node> getBackTaskNode(Long taskId, String nowNodeCode) {
        FlowTask task = flowTaskMapper.selectById(taskId);
        if (ObjectUtil.isNull(task)) {
            throw new ServiceException("任务不存在！");
        }
        List<Node> nodeCodes = nodeService.getByNodeCodes(Collections.singletonList(nowNodeCode), task.getDefinitionId());
        if (!CollUtil.isNotEmpty(nodeCodes)) {
            return nodeCodes;
        }
        List<User> userList = FlowEngine.userService()
            .getByAssociateds(Collections.singletonList(task.getId()), UserType.DEPUTE.getKey());
        if (CollUtil.isNotEmpty(userList)) {
            return nodeCodes;
        }
        //判断是否配置了固定驳回节点
        Node node = nodeCodes.getFirst();
        if (StringUtils.isNotBlank(node.getAnyNodeSkip())) {
            return nodeService.getByNodeCodes(Collections.singletonList(node.getAnyNodeSkip()), task.getDefinitionId());
        }
        //获取可驳回的前置节点
        Long definitionId = task.getDefinitionId();
        FlowCombine flowCombine = defService.getFlowCombineNoDef(definitionId);
        Map<String, Node> nodeMap = getPreviousNodeMap(nowNodeCode, flowCombine);
        List<HisTask> hisTaskList = hisTaskService.getByInsId(task.getInstanceId());

        Set<String> reachableNodeCodes = new HashSet<>();
        if (CollUtil.isNotEmpty(hisTaskList)) {
            Instance instance = insService.getById(task.getInstanceId());
            if (ObjectUtil.isNull(instance)) {
                throw new ServiceException("流程实例不存在");
            }
            collectReachableNodeCodes(reachableNodeCodes, instance, flowCombine);
            if (!reachableNodeCodes.contains(nowNodeCode)) {
                reachableNodeCodes.clear();
            }
        }

        Set<String> added = new HashSet<>();
        List<Node> backNodeList = new ArrayList<>();
        for (HisTask hisTask : hisTaskList) {
            Node nodeValue = nodeMap.get(hisTask.getNodeCode());
            if (nodeValue != null
                && NodeType.BETWEEN.getKey().equals(nodeValue.getNodeType())
                && (CollUtil.isEmpty(reachableNodeCodes) || reachableNodeCodes.contains(nodeValue.getNodeCode()))
                && added.add(nodeValue.getNodeCode())) {
                backNodeList.add(nodeValue);
            }
        }
        if (CollUtil.isNotEmpty(backNodeList)) {
            Collections.reverse(backNodeList);
            return backNodeList;
        }
        if (CollUtil.isNotEmpty(hisTaskList)) {
            return Collections.emptyList();
        }
        return StreamUtils.filter(nodeMap.values(), e -> NodeType.BETWEEN.getKey().equals(e.getNodeType()));
    }

    private Map<String, Node> getPreviousNodeMap(String nodeCode, FlowCombine flowCombine) {
        if (ObjectUtil.isNull(flowCombine) || CollUtil.isEmpty(flowCombine.getAllNodes()) || CollUtil.isEmpty(flowCombine.getAllSkips())) {
            return Collections.emptyMap();
        }
        Map<String, Node> allNodeMap = StreamUtils.toIdentityMap(flowCombine.getAllNodes(), Node::getNodeCode);
        Map<String, List<Skip>> previousSkipMap = new HashMap<>();
        for (Skip skip : flowCombine.getAllSkips()) {
            previousSkipMap.computeIfAbsent(skip.getNextNodeCode(), k -> new ArrayList<>()).add(skip);
        }

        Map<String, Node> previousNodeMap = new LinkedHashMap<>();
        Set<String> visitedNodeCodes = new HashSet<>();
        Deque<String> nodeQueue = new ArrayDeque<>();
        visitedNodeCodes.add(nodeCode);
        nodeQueue.add(nodeCode);
        while (CollUtil.isNotEmpty(nodeQueue)) {
            String currentNodeCode = nodeQueue.poll();
            List<Skip> previousSkips = previousSkipMap.get(currentNodeCode);
            if (CollUtil.isEmpty(previousSkips)) {
                continue;
            }
            for (Skip previousSkip : previousSkips) {
                String previousNodeCode = previousSkip.getNowNodeCode();
                if (!visitedNodeCodes.add(previousNodeCode)) {
                    continue;
                }
                Node previousNode = allNodeMap.get(previousNodeCode);
                if (ObjectUtil.isNull(previousNode)) {
                    continue;
                }
                previousNodeMap.put(previousNodeCode, previousNode);
                nodeQueue.add(previousNodeCode);
            }
        }
        return previousNodeMap;
    }

    private void collectReachableNodeCodes(Set<String> nodeCodes, Instance instance, FlowCombine flowCombine) {
        if (ObjectUtil.isNull(flowCombine) || CollUtil.isEmpty(flowCombine.getAllNodes())) {
            return;
        }
        Deque<Node> nodeQueue = new ArrayDeque<>();
        flowCombine.getAllNodes().stream()
            .filter(e -> NodeType.START.getKey().equals(e.getNodeType()))
            .findFirst()
            .ifPresent(nodeQueue::add);

        while (CollUtil.isNotEmpty(nodeQueue)) {
            Node currentNode = nodeQueue.poll();
            if (ObjectUtil.isNull(currentNode) || !nodeCodes.add(currentNode.getNodeCode())) {
                continue;
            }

            try {
                List<Node> nextNodes = nodeService.getNextNodeList(currentNode, null, SkipType.PASS.getKey(),
                    instance.getVariableMap(), null, flowCombine);
                if (CollUtil.isNotEmpty(nextNodes)) {
                    nodeQueue.addAll(nextNodes);
                }
            } catch (FlowException e) {
                // 条件变量缺失时跳过当前分支，其他引擎异常继续抛出。
                if (!StringUtils.containsAny(e.getMessage(), ExceptionCons.NULL_CONDITION_VALUE, ExceptionCons.NULL_SKIP_TYPE)) {
                    throw e;
                }
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean terminationTask(FlowTerminationBo bo) {
        Long taskId = bo.taskId();
        Task task = taskService.getById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在！");
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (ObjectUtil.isNotNull(instance)) {
            BusinessStatusEnum.checkInvalidStatus(instance.getFlowStatus());
        }
        TerminateCommand command = new TerminateCommand();
        command.setOperator(new OperatorContext(LoginHelper.getUserIdStr()));
        command.setTaskId(taskId);
        command.setMessage(bo.comment());
        FlowEngine.workflow().terminate(command);
        return true;
    }

    @Override
    public List<FlowTask> selectByIdList(Collection<Long> taskIdList) {
        return flowTaskMapper.selectList(QueryBuilder.lambda(FlowTask.class)
            .in(FlowTask::getId, taskIdList)
            .build());
    }

    @Override
    public FlowTaskVo selectById(Long taskId) {
        Task task = taskService.getById(taskId);
        if (ObjectUtil.isNull(task)) {
            return null;
        }
        checkTaskReadAccess(task);
        FlowTaskVo flowTaskVo = BeanUtil.toBean(task, FlowTaskVo.class);
        Instance instance = insService.getById(task.getInstanceId());
        if (ObjectUtil.isNull(instance)) {
            throw new ServiceException("流程实例不存在");
        }
        Definition definition = defService.getById(task.getDefinitionId());
        if (ObjectUtil.isNull(definition)) {
            throw new ServiceException("流程定义不存在");
        }
        flowTaskVo.setFlowStatus(instance.getFlowStatus());
        flowTaskVo.setVersion(definition.getVersion());
        flowTaskVo.setFlowCode(definition.getFlowCode());
        flowTaskVo.setFlowName(definition.getFlowName());
        flowTaskVo.setBusinessId(instance.getBusinessId());
        FlowNode flowNode = this.getByNodeCode(flowTaskVo.getNodeCode(), instance.getDefinitionId());
        if (ObjectUtil.isNull(flowNode)) {
            throw new NullPointerException("当前【" + flowTaskVo.getNodeCode() + "】节点编码不存在");
        }
        NodeExtVo nodeExtVo = flwNodeExtService.parseNodeExt(flowNode.getExt(), instance.getVariableMap());
        //设置按钮权限
        if (CollUtil.isNotEmpty(nodeExtVo.getButtonPermissions())) {
            flowTaskVo.setButtonList(nodeExtVo.getButtonPermissions());
        } else {
            flowTaskVo.setButtonList(new ArrayList<>());
        }
        // 抄送人读引擎节点配置 node_config.copy，展开规则与流转时一致（resolveCopyHandlers）。
        List<String> copyHandlers = CopyConfig.parse(flowNode.getNodeConfig()).getHandlers();
        PermissionHandler permissionHandler = FlowEngine.permissionHandler();
        if (CollUtil.isNotEmpty(copyHandlers) && ObjectUtil.isNotNull(permissionHandler)) {
            copyHandlers = permissionHandler.resolveCopyHandlers(copyHandlers);
        }
        flowTaskVo.setCopyList(StreamUtils.toList(copyHandlers, x -> new FlowCopyVo(Convert.toLong(x))));
        if (CollUtil.isNotEmpty(nodeExtVo.getVariables())) {
            flowTaskVo.setVarList(nodeExtVo.getVariables());
        } else {
            flowTaskVo.setVarList(new HashMap<>());
        }
        flowTaskVo.setNodeRatio(flowNode.getNodeRatio());
        flowTaskVo.setApplyNode(flowNode.getNodeCode().equals(flwCommonService.applyNodeCode(task.getDefinitionId())));
        return flowTaskVo;
    }

    @Override
    public List<FlowNode> getNextNodeList(FlowNextNodeBo bo) {
        Long taskId = bo.getTaskId();
        Map<String, Object> variables = bo.getVariables();
        Task task = taskService.getById(taskId);
        if (ObjectUtil.isNull(task)) {
            throw new ServiceException("任务不存在！");
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (ObjectUtil.isNull(instance)) {
            throw new ServiceException("流程实例不存在");
        }
        Definition definition = defService.getById(task.getDefinitionId());
        if (ObjectUtil.isNull(definition)) {
            throw new ServiceException("流程定义不存在");
        }
        Map<String, Object> mergeVariable = MapUtil.mergeAll(instance.getVariableMap(), variables);
        // 获取下一节点列表
        List<Node> nextNodeList = nodeService.getNextNodeList(task.getDefinitionId(), task.getNodeCode(), null, SkipType.PASS.getKey(), mergeVariable);
        if (CollUtil.isEmpty(nextNodeList)) {
            return new ArrayList<>();
        }
        // 只获取中间节点
        nextNodeList = StreamUtils.filter(nextNodeList, node -> NodeType.BETWEEN.getKey().equals(node.getNodeType()));
        if (CollUtil.isEmpty(nextNodeList)) {
            return new ArrayList<>();
        }
        List<FlowNode> nextFlowNodes = BeanUtil.copyToList(nextNodeList, FlowNode.class);
        //构建以下节点数据
        List<Task> buildNextTaskList = StreamUtils.toList(nextNodeList, node -> taskService.addTask(node, instance
            , definition, WorkflowContext.create(), SkipType.PASS.getKey()));
        //办理人变量替换
        ExpressionUtil.evalVariable(buildNextTaskList, mergeVariable, null, false);
        Map<String, List<String>> map = StreamUtils.toMap(buildNextTaskList, Task::getNodeCode, Task::getPermissionList);
        for (FlowNode node : nextFlowNodes) {
            node.setPermissionFlag(StringUtils.joinComma(map.get(node.getNodeCode())));
        }
        return nextFlowNodes;
    }

    @Override
    public FlowHisTask selectHisTaskById(Long taskId) {
        return flowHisTaskMapper.selectOne(QueryBuilder.lambda(FlowHisTask.class)
            .eq(FlowHisTask::getId, taskId)
            .build());
    }

    @Override
    public List<FlowTask> selectByInstId(Long instanceId) {
        return flowTaskMapper.selectList(QueryBuilder.lambda(FlowTask.class)
            .eq(FlowTask::getInstanceId, instanceId)
            .build());
    }

    @Override
    public List<FlowTask> selectByInstIds(Collection<Long> instanceIds) {
        return flowTaskMapper.selectList(QueryBuilder.lambda(FlowTask.class)
            .in(FlowTask::getInstanceId, instanceIds)
            .build());
    }

    @Override
    public boolean isTaskEnd(Long instanceId) {
        boolean exists = flowTaskMapper.exists(QueryBuilder.lambda(FlowTask.class)
            .eq(FlowTask::getInstanceId, instanceId)
            .build());
        return !exists;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean taskOperation(TaskOperationBo bo, String taskOperation) {
        TaskOperationContext context = new TaskOperationContext(bo, taskOperation);
        LiteFlowUtils.execute(TASK_OPERATION_CHAIN, context);
        return context.isResult();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean updateAssignee(Collection<Long> taskIdList, String userId) {
        if (CollUtil.isEmpty(taskIdList)) {
            return false;
        }
        List<FlowTask> flowTasks = this.selectByIdList(taskIdList);
        // 批量删除现有任务的办理人记录
        if (CollUtil.isNotEmpty(flowTasks)) {
            FlowEngine.userService().deleteByTaskIds(StreamUtils.toList(flowTasks, FlowTask::getId));
            List<User> userList = StreamUtils.toList(flowTasks, flowTask ->
                new FlowUser()
                    .setType(TaskAssigneeType.APPROVER.getCode())
                    .setProcessedBy(userId)
                    .setAssociated(flowTask.getId()));
            if (CollUtil.isNotEmpty(userList)) {
                FlowEngine.userService().saveBatch(userList);
            }
        }
        return true;
    }

    @Override
    public List<UserDTO> currentTaskAllUser(List<Long> taskIds) {
        if (CollUtil.isEmpty(taskIds)) {
            return Collections.emptyList();
        }
        List<Long> validTaskIds = new ArrayList<>();
        for (Long taskId : taskIds) {
            if (ObjectUtil.isNull(taskId)) {
                continue;
            }
            Task task = taskService.getById(taskId);
            if (ObjectUtil.isNotNull(task)) {
                checkTaskReadAccess(task);
                validTaskIds.add(taskId);
            }
        }
        if (CollUtil.isEmpty(validTaskIds)) {
            return Collections.emptyList();
        }
        // 获取与当前任务关联的用户列表
        List<User> userList = FlowEngine.userService().getByAssociateds(validTaskIds);
        if (CollUtil.isEmpty(userList)) {
            return Collections.emptyList();
        }
        return userApi.selectListByIds(StreamUtils.toSet(userList, e -> Convert.toLong(e.getProcessedBy())));
    }

    /**
     * 校验当前登录用户是否可以读取任务信息。
     *
     * <p>任务读取接口同时服务于普通审批和流程监控，不能只依赖管理菜单权限。
     * 普通用户必须是任务办理关系人、流程发起人或抄送接收人；监控/管理角色
     * 通过任务列表或编辑权限进入管理读取范围。</p>
     *
     * @param task 当前任务
     */
    private void checkTaskReadAccess(Task task) {
        if (LoginHelper.isSuperAdmin()
            || StpUtil.hasPermission("workflow:task:list")
            || StpUtil.hasPermission("workflow:task:edit")) {
            return;
        }
        String userId = LoginHelper.getUserIdStr();
        List<User> associatedUsers = FlowEngine.userService().getByAssociateds(List.of(task.getId()));
        boolean taskAssignee = CollUtil.isNotEmpty(associatedUsers)
            && associatedUsers.stream()
            .anyMatch(user -> Objects.equals(userId, user.getProcessedBy())
                && TASK_READ_ASSIGNEE_TYPES.contains(Convert.toStr(user.getType())));
        if (taskAssignee) {
            return;
        }
        // 抄送人挂在抄送历史主键上（引擎 CopyAdvancer），不挂在待办 id 下，
        // 所以要先按待办找到抄送历史，再按历史主键查抄送接收人。
        List<HisTask> copyHisList = FlowEngine.hisTaskService()
            .list(FlowEngine.newHisTask().setTaskId(task.getId()).setFlowStatus(TaskStatus.COPY.getKey()));
        List<Long> copyHisIds = StreamUtils.toList(copyHisList, HisTask::getId);
        if (CollUtil.isNotEmpty(copyHisIds)) {
            boolean copyReceiver = FlowEngine.userService().getByAssociateds(copyHisIds).stream()
                .anyMatch(user -> Objects.equals(userId, user.getProcessedBy())
                    && UserType.COPY.getKey().equals(Convert.toStr(user.getType())));
            if (copyReceiver) {
                return;
            }
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (ObjectUtil.isNotNull(instance) && Objects.equals(instance.getCreateBy(), userId)) {
            return;
        }
        throw new NotPermissionException("无权访问该流程任务");
    }

    @Override
    public FlowNode getByNodeCode(String nodeCode, Long definitionId) {
        return flowNodeMapper.selectOne(QueryBuilder.lambda(FlowNode.class)
            .eq(FlowNode::getNodeCode, nodeCode)
            .eq(FlowNode::getDefinitionId, definitionId)
            .build());
    }

    @Override
    public boolean urgeTask(FlowUrgeTaskBo bo) {
        if (CollUtil.isEmpty(bo.getTaskIdList())) {
            return false;
        }
        List<UserDTO> userList = this.currentTaskAllUser(bo.getTaskIdList());
        if (CollUtil.isEmpty(userList)) {
            return false;
        }
        List<String> messageType = bo.getMessageType();
        String message = bo.getMessage();
        flwCommonService.sendMessage(messageType, message, "单据审批提醒", userList, PATH_TASK_WAITING);
        return true;
    }
}
