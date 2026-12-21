package com.marvel.resource.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.enums.PushSourceEnum;
import com.marvel.common.core.enums.PushTypeEnum;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.Convert;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.common.mybatis.helper.DataBaseHelper;
import com.marvel.common.mybatis.utils.IdGeneratorUtil;
import com.marvel.common.mybatis.utils.TransactionUtils;
import com.marvel.resource.api.dto.PushPayloadDTO;
import com.marvel.resource.domain.SysMessage;
import com.marvel.resource.domain.vo.SysMessageBoxVo;
import com.marvel.resource.domain.vo.SysMessageCountVo;
import com.marvel.resource.domain.vo.SysMessageVo;
import com.marvel.resource.mapper.SysMessageMapper;
import com.marvel.resource.service.SysMessageService;
import com.marvel.resource.sse.SseEmitterSessionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 消息记录服务实现
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysMessageServiceImpl implements SysMessageService {

    /**
     * 全局广播用户标识（所有用户可见）
     */
    private static final String GLOBAL_USER_IDS = "0";

    /**
     * 消息分类：系统消息
     */
    private static final String CATEGORY_SYSTEM = "system";

    /**
     * 消息分类：通知公告
     */
    private static final String CATEGORY_NOTICE = "notice";

    /**
     * 消息分类：工作流
     */
    private static final String CATEGORY_WORKFLOW = "workflow";

    /**
     * 消息盒子每页展示最大条数
     */
    private static final int BOX_LIMIT = 100;

    /**
     * 消息盒子展示消息天数（仅展示30天内）
     */
    private static final long BOX_DAYS = 30L;

    private final SysMessageMapper messageMapper;
    private final Optional<SseEmitterSessionManager> sse;

    @Override
    public SysMessageBoxVo queryMessageBox(Long userId) {
        SysMessageBoxVo box = new SysMessageBoxVo();
        box.setSystemList(selectMessageList(CATEGORY_SYSTEM, userId));
        box.setNoticeList(selectMessageList(CATEGORY_NOTICE, userId));
        box.setWorkflowList(selectMessageList(CATEGORY_WORKFLOW, userId));
        return box;
    }

    /**
     * 发送指定用户文本消息
     *
     * @param userId  目标用户ID
     * @param message 文本消息内容
     */
    @Override
    public void publishMessage(List<Long> userIds, PushPayloadDTO payload) {
        if (CollectionUtils.isEmpty(userIds)) {
            return;
        }
        List<Long> recipients = userIds.stream().distinct().toList();
        storeMessage(recipients, payload);
        sse.ifPresent(manager -> TransactionUtils.afterCommit(() ->
            recipients.forEach(id -> manager.sendMessage(id, payload))));
    }

    /**
     * 发布全局广播文本消息
     *
     * @param message 文本消息内容
     */
    @Override
    public void publishAll(PushPayloadDTO payload) {
        storeMessage(null, payload);
        sse.ifPresent(manager -> TransactionUtils.afterCommit(() -> manager.sendMessage(payload)));
    }

    @Override
    public void withdrawNotice(Long noticeId) {
        int withdrawn = messageMapper.update(null, Wrappers.<SysMessage>lambdaUpdate()
            .eq(SysMessage::getCategory, CATEGORY_NOTICE)
            .eq(SysMessage::getSource, PushSourceEnum.NOTICE.getSource())
            .eq(SysMessage::getPath, "/system/notice?noticeId=" + noticeId)
            .ne(SysMessage::getSendUserIds, "-1")
            .set(SysMessage::getSendUserIds, "-1"));
        // 无有效收件人，历史消息不再命中收件箱查询。只通知在线客户端刷新，不新增消息。
        if (withdrawn > 0) {
            sse.ifPresent(manager -> TransactionUtils.afterCommit(() -> manager.sendMessage(
                PushPayloadDTO.of(PushTypeEnum.NOTICE, PushSourceEnum.NOTICE, null, null))));
        }
    }

    /**
     * 统一消息存储逻辑
     * 判断是否需要存入消息盒子，需要则插入数据库
     *
     * @param userIds 用户ID集合（为null则全局广播）
     * @param payload 消息推送体
     * @return 回填消息ID后的消息体
     */
    private void storeMessage(List<Long> userIds, PushPayloadDTO payload) {
        if (!supportsMessageBox(payload)) {
            return;
        }
        SysMessage message = buildMessage(userIds, payload);
        if (messageMapper.insert(message) != 1) {
            throw new ServiceException("消息保存失败");
        }
        payload.setMessageId(message.getMessageId());
    }

    /**
     * 根据分类和用户ID查询消息列表
     * 仅查询30天内、最多100条、按时间倒序
     *
     * @param category 消息分类
     * @param userId   用户ID
     * @return 消息VO列表
     */
    private List<SysMessageVo> selectMessageList(String category, Long userId) {
        return List.copyOf(inbox(userId, category, "all", 1, BOX_LIMIT).getRows());
    }

    private static final String STATE = "select 1 from sys_message_state s "
        + "where s.message_id=sys_message.message_id and s.user_id={0}";

    private LambdaQueryWrapper<SysMessage> visible(Long userId) {
        return Wrappers.<SysMessage>lambdaQuery()
            .ge(SysMessage::getCreateTime, LocalDateTime.now().minusDays(BOX_DAYS))
            .and(q -> q.eq(SysMessage::getSendUserIds, GLOBAL_USER_IDS).or()
                .apply(DataBaseHelper.findInSet(userId, "send_user_ids")))
            .notExists(STATE + " and s.hidden=1", userId);
    }

    private LambdaQueryWrapper<SysMessage> visible(Long userId, String category) {
        if (category != null && !StringUtils.equalsAny(category, CATEGORY_SYSTEM, CATEGORY_NOTICE, CATEGORY_WORKFLOW)) {
            throw new ServiceException("消息分类无效");
        }
        return visible(userId).eq(category != null, SysMessage::getCategory, category);
    }

    @Override
    public PageResult<SysMessageVo> inbox(Long userId, String category, String filter, int page) {
        // 兼容旧客户端直接用 filter 指定分类。
        if (category == null && StringUtils.equalsAny(filter, CATEGORY_SYSTEM, CATEGORY_NOTICE, CATEGORY_WORKFLOW)) {
            return inbox(userId, filter, "all", Math.max(1, page), 10);
        }
        return inbox(userId, category, filter, Math.max(1, page), 10);
    }

    private LambdaQueryWrapper<SysMessage> filtered(Long userId, String category, String filter) {
        var query = visible(userId, category);
        switch (filter) {
            case "unread" -> query.notExists(STATE, userId);
            case "read" -> query.exists(STATE, userId);
            case "all" -> { }
            default -> throw new ServiceException("消息阅读状态无效");
        }
        return query;
    }

    private PageResult<SysMessageVo> inbox(Long userId, String category, String filter, int page, int size) {
        var query = filtered(userId, category, filter);
        var result = messageMapper.selectPage(new Page<SysMessage>(page, size, size != BOX_LIMIT),
            query.orderByDesc(SysMessage::getCreateTime, SysMessage::getMessageId));
        List<SysMessageVo> rows = result.getRecords().stream().map(this::buildVo).toList();
        if (!rows.isEmpty()) {
            var ids = messageMapper.readIds(userId, rows.stream().map(SysMessageVo::getMessageId).toList());
            rows.forEach(row -> row.setViewed(ids.contains(row.getMessageId())));
        }
        return PageResult.build(rows, result.getTotal());
    }

    @Override
    public long unread(Long userId) {
        return messageMapper.selectCount(visible(userId).notExists(STATE, userId));
    }

    @Override
    public Map<String, Long> unreadByCategory(Long userId) {
        var counts = new HashMap<>(Map.of(CATEGORY_SYSTEM, 0L, CATEGORY_NOTICE, 0L, CATEGORY_WORKFLOW, 0L));
        var query = visible(userId).notExists(STATE, userId);
        for (var row : messageMapper.countUnreadByCategory(query)) {
            counts.put(row.category(), row.amount());
        }
        return counts;
    }

    @Override
    public void mark(Long userId, Long messageId, boolean hide) {
        if (messageMapper.selectCount(visible(userId).eq(SysMessage::getMessageId, messageId)) == 0) {
            throw new ServiceException("消息不存在或已不可见");
        }
        if (hide ? messageMapper.hide(userId, messageId) > 0
            : messageMapper.readIds(userId, List.of(messageId)).contains(messageId)) {
            return;
        }
        saveState(userId, messageId, hide);
    }

    private void saveState(Long userId, Long messageId, boolean hide) {
        try {
            messageMapper.mark(userId, messageId, hide ? 1 : 0);
        } catch (DuplicateKeyException alreadyRead) {
            if (hide) {
                messageMapper.hide(userId, messageId);
            }
        }
    }

    @Override
    public List<SysMessageCountVo> summary(Long userId) {
        return messageMapper.summary(userId, visible(userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clear(Long userId, String scope, String filter, long lastId, long total, long unread) {
        if (scope == null || lastId <= 0 || total <= 0 || unread < 0 || unread > total
            || !StringUtils.equalsAny(filter, "all", "read", "unread")
            || ("read".equals(filter) && unread != 0) || ("unread".equals(filter) && unread != total)) {
            throw new ServiceException("清空消息参数无效");
        }
        String category = "all".equals(scope) ? null : scope;
        // 只处理确认时可见的消息。并发已读或隐藏导致计数变化时回滚整次操作。
        Long cursor = null;
        long processed = 0;
        long unviewed = 0;
        while (true) {
            var query = filtered(userId, category, filter).select(SysMessage::getMessageId)
                .le(SysMessage::getMessageId, lastId).lt(cursor != null, SysMessage::getMessageId, cursor)
                .orderByDesc(SysMessage::getMessageId);
            var rows = messageMapper.selectPage(new Page<SysMessage>(1, 100, false), query).getRecords();
            if (rows.isEmpty()) {
                break;
            }
            var ids = rows.stream().map(SysMessage::getMessageId).toList();
            var viewed = messageMapper.readIds(userId, ids);
            processed += ids.size();
            unviewed += ids.size() - viewed.size();
            for (Long id : ids) {
                if (viewed.contains(id)) {
                    messageMapper.hide(userId, id);
                } else {
                    saveState(userId, id, true);
                }
            }
            cursor = ids.getLast();
        }
        if (processed != total || unviewed != unread) {
            throw new ServiceException("消息状态已变化，请重新确认清空范围");
        }
    }

    @Override
    public void readAll(Long userId, String category) {
        Long cursor = null;
        while (true) {
            var query = visible(userId, category).select(SysMessage::getMessageId).notExists(STATE, userId)
                .lt(cursor != null, SysMessage::getMessageId, cursor).orderByDesc(SysMessage::getMessageId);
            var rows = messageMapper.selectPage(new Page<SysMessage>(1, 100, false), query).getRecords();
            if (rows.isEmpty()) {
                return;
            }
            for (SysMessage row : rows) {
                saveState(userId, row.getMessageId(), false);
                cursor = row.getMessageId();
            }
        }
    }

    /**
     * 构建消息实体（用于数据库存储）
     *
     * @param userIds 接收用户ID集合
     * @param payload 消息推送体
     * @return 系统消息实体
     */
    private SysMessage buildMessage(List<Long> userIds, PushPayloadDTO payload) {
        SysMessage message = new SysMessage();
        // 设置消息ID（无则自动生成）
        message.setMessageId(payload.getMessageId() == null ? IdGeneratorUtil.nextLongId() : payload.getMessageId());
        message.setCategory(resolveCategory(payload));
        message.setType(payload.getType());
        message.setSource(payload.getSource());
        message.setTitle(resolveTitle(payload));
        message.setMessage(payload.getMessage());
        message.setContent(resolveContent(payload));
        message.setDataJson(JsonUtils.toJsonString(payload.getData()));
        message.setPath(payload.getPath());
        // 设置接收人（无则为全局广播）
        String recipients = CollectionUtils.isEmpty(userIds) ? GLOBAL_USER_IDS : StringUtils.joinComma(userIds);
        if (recipients.length() > 2000) {
            throw new ServiceException("消息接收人超出存储长度限制，请减少接收人");
        }
        message.setSendUserIds(recipients);
        return message;
    }

    /**
     * 消息实体转换为展示VO
     *
     * @param entity 消息实体
     * @return 消息展示VO
     */
    private SysMessageVo buildVo(SysMessage entity) {
        SysMessageVo vo = MapstructUtils.convert(entity, SysMessageVo.class);
        vo.setData(parseData(entity.getDataJson()));
        return vo;
    }

    /**
     * 判断消息是否需要存入消息盒子
     * 仅系统消息、通知消息需要存入
     *
     * @param payload 消息推送体
     * @return 是否支持存入消息盒子
     */
    private boolean supportsMessageBox(PushPayloadDTO payload) {
        if (payload == null) {
            return false;
        }
        // 仅消息/通知类型需要存入
        return StringUtils.equalsAny(payload.getType(), PushTypeEnum.MESSAGE.getType(), PushTypeEnum.NOTICE.getType());
    }

    /**
     * 根据消息类型/来源自动解析消息分类
     *
     * @param payload 消息推送体
     * @return 消息分类（system/notice/workflow）
     */
    private String resolveCategory(PushPayloadDTO payload) {
        if (StringUtils.equalsAny(payload.getType(), PushTypeEnum.NOTICE.getType())
            || StringUtils.equalsAny(payload.getSource(), PushSourceEnum.NOTICE.getSource())) {
            return CATEGORY_NOTICE;
        }
        if (StringUtils.equalsAny(payload.getSource(), PushSourceEnum.WORKFLOW.getSource())) {
            return CATEGORY_WORKFLOW;
        }
        return CATEGORY_SYSTEM;
    }

    /**
     * 根据消息分类自动生成消息标题
     *
     * @param payload 消息推送体
     * @return 消息标题
     */
    private String resolveTitle(PushPayloadDTO payload) {
        return switch (resolveCategory(payload)) {
            case CATEGORY_NOTICE -> "通知公告消息";
            case CATEGORY_WORKFLOW -> "工作流消息";
            default -> "系统消息";
        };
    }

    /**
     * 解析消息内容（从data中提取noticeContent）
     *
     * @param payload 消息推送体
     * @return 消息内容
     */
    private String resolveContent(PushPayloadDTO payload) {
        Object data = payload.getData();
        if (data instanceof Map<?, ?> map) {
            return Convert.toStr(map.get("noticeContent"));
        }
        return null;
    }

    /**
     * 解析JSON数据字符串为对象
     *
     * @param dataJson JSON字符串
     * @return 解析后对象
     */
    private Object parseData(String dataJson) {
        if (StringUtils.isBlank(dataJson)) {
            return null;
        }
        return JsonUtils.parseObject(dataJson, Object.class);
    }
}
