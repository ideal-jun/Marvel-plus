package com.marvel.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.enums.PushSourceEnum;
import com.marvel.common.core.enums.PushTypeEnum;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.service.DictService;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.ObjectUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.LambdaQueryBuilder;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.resource.api.MessageApi;
import com.marvel.resource.api.dto.PushPayloadDTO;
import com.marvel.system.domain.NoticeScope;
import com.marvel.system.domain.SysNotice;
import com.marvel.system.domain.SysUser;
import com.marvel.system.domain.SysUserRole;
import com.marvel.system.domain.bo.SysNoticeBo;
import com.marvel.system.domain.vo.SysNoticeVo;
import com.marvel.system.domain.vo.SysUserVo;
import com.marvel.system.mapper.SysNoticeMapper;
import com.marvel.system.mapper.SysUserMapper;
import com.marvel.system.mapper.SysUserRoleMapper;
import com.marvel.system.service.SysDeptService;
import com.marvel.system.service.SysNoticeService;
import com.marvel.system.service.SysRoleService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.ListUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * 公告 服务层实现
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysNoticeServiceImpl implements SysNoticeService {

    private static final String DRAFT = "1";
    private static final String PUBLISHED = "0";

    private final DictService dictService;
    private final MessageApi messageApi;
    private final SysNoticeMapper noticeMapper;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysDeptService departments;
    private final SysRoleService roles;

    @Override
    public PageResult<SysNoticeVo> selectPageNoticeList(SysNoticeBo notice, PageQuery pageQuery) {
        LambdaQueryWrapper<SysNotice> lqw = buildQueryWrapper(notice);
        Page<SysNoticeVo> page = noticeMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public SysNoticeVo selectNoticeById(Long noticeId) {
        return noticeMapper.selectVoById(noticeId);
    }

    @Override
    public List<SysNoticeVo> selectNoticeList(SysNoticeBo notice) {
        LambdaQueryWrapper<SysNotice> lqw = buildQueryWrapper(notice);
        return noticeMapper.selectVoList(lqw);
    }

    /**
     * 构造公告列表查询条件。
     *
     * @param bo 公告筛选条件
     * @return 包含标题、类型、创建人和排序条件的查询包装器
     */
    private LambdaQueryWrapper<SysNotice> buildQueryWrapper(SysNoticeBo bo) {
        LambdaQueryBuilder<SysNotice> builder = QueryBuilder.lambda(SysNotice.class)
            .likeIfText(SysNotice::getNoticeTitle, bo.getNoticeTitle())
            .eqIfText(SysNotice::getNoticeType, bo.getNoticeType());
        if (StringUtils.isNotBlank(bo.getCreateByName())) {
            SysUserVo sysUser = userMapper.lambda().eq(SysUser::getUserName, bo.getCreateByName()).voOne();
            builder.eq(SysNotice::getCreateBy, ObjectUtils.notNullGetter(sysUser, SysUserVo::getUserId));
        }
        return builder.orderByAsc(SysNotice::getNoticeId).build();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int insertNotice(SysNoticeBo bo) {
        SysNotice notice = MapstructUtils.convert(bo, SysNotice.class);
        prepareDraft(notice);
        int rows = noticeMapper.insert(notice);
        if (rows < 1) {
            throw new ServiceException("新增公告失败");
        }
        bo.setNoticeId(notice.getNoticeId());
        bo.setStatus(DRAFT);
        return rows;
    }

    @Override
    public int updateNotice(SysNoticeBo bo) {
        SysNotice notice = MapstructUtils.convert(bo, SysNotice.class);
        prepareDraft(notice);
        int rows = noticeMapper.update(notice, Wrappers.<SysNotice>lambdaUpdate()
            .eq(SysNotice::getNoticeId, bo.getNoticeId()).eq(SysNotice::getStatus, DRAFT));
        if (rows == 0) {
            throw new ServiceException("公告不存在或已发布，请先取消发布");
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteNoticeById(Long noticeId) {
        return deleteNoticeByIds(new Long[]{noticeId});
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteNoticeByIds(Long[] noticeIds) {
        int rows = noticeMapper.delete(Wrappers.<SysNotice>lambdaQuery()
            .in(SysNotice::getNoticeId, Arrays.asList(noticeIds)).eq(SysNotice::getStatus, DRAFT));
        if (rows != noticeIds.length) {
            throw new ServiceException("公告不存在或已发布，请先取消发布");
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unpublish(Long noticeId) {
        changeStatus(noticeId, PUBLISHED, DRAFT);
        messageApi.withdrawNotice(noticeId);
    }

    private void changeStatus(Long noticeId, String from, String to) {
        int rows = noticeMapper.update(null, Wrappers.<SysNotice>lambdaUpdate()
            .eq(SysNotice::getNoticeId, noticeId).eq(SysNotice::getStatus, from)
            .set(SysNotice::getStatus, to));
        if (rows != 1) {
            throw new ServiceException("公告不存在或发布状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long noticeId) {
        changeStatus(noticeId, DRAFT, PUBLISHED);
        SysNotice notice = noticeMapper.selectById(noticeId);
        if (StringUtils.isBlank(notice.getNoticeContent())) {
            throw new ServiceException("公告内容不能为空");
        }
        messageApi.withdrawNotice(noticeId);
        String type = dictService.getDictLabel("sys_notice_type", notice.getNoticeType());
        Map<String, Object> data = new HashMap<>(4);
        data.put("noticeType", notice.getNoticeType());
        data.put("noticeTypeLabel", type);
        data.put("noticeTitle", notice.getNoticeTitle());
        data.put("noticeId", notice.getNoticeId());
        data.put("noticeContent", notice.getNoticeContent());
        data.put("status", notice.getStatus());
        if (notice.getNoticeScope() == NoticeScope.ALL) {
            messageApi.publishAll(payload(notice, type, data));
            return;
        }
        // 每批最多 100 个正整数长 ID，含分隔符不超过消息表 2000 字符的限制。
        for (List<Long> batch : ListUtils.partition(recipients(notice), 100)) {
            messageApi.publishMessage(batch, payload(notice, type, data));
        }
    }

    private void prepareDraft(SysNotice notice) {
        notice.setStatus(DRAFT);
        if (notice.getNoticeScope() == null) {
            throw new ServiceException("请选择发布范围");
        }
        if (notice.getNoticeScope() == NoticeScope.ALL) {
            if (StringUtils.isNotBlank(notice.getTargetIds())) {
                throw new ServiceException("全部用户范围不能指定接收对象");
            }
            notice.setTargetIds("");
        } else {
            // 保存时校验对象及数据权限，发布时按当时的有效成员重新解析。
            recipients(notice);
        }
    }

    private List<Long> recipients(SysNotice notice) {
        if (StringUtils.isBlank(notice.getTargetIds())) {
            throw new ServiceException("请选择发布对象");
        }
        List<Long> ids;
        try {
            ids = Arrays.stream(notice.getTargetIds().split(",", -1)).map(Long::valueOf).distinct().toList();
        } catch (NumberFormatException e) {
            throw new ServiceException("发布对象格式无效");
        }
        if (ids.stream().anyMatch(id -> id <= 0)) {
            throw new ServiceException("请选择有效的发布对象");
        }
        notice.setTargetIds(StringUtils.joinComma(ids));
        var query = Wrappers.<SysUser>lambdaQuery().select(SysUser::getUserId)
            .eq(SysUser::getStatus, SystemConstants.NORMAL);
        switch (notice.getNoticeScope()) {
            case DEPT -> {
                // 仅保存所选节点，发布时在当前可见的有效部门中展开全部下级。
                var available = departments.selectDeptByIds(null);
                var roots = new HashSet<>(ids);
                var included = new HashSet<Long>();
                for (var dept : available) {
                    if (roots.contains(dept.getDeptId()) || StringUtils.splitList(dept.getAncestors())
                        .stream().map(Long::valueOf).anyMatch(roots::contains)) {
                        included.add(dept.getDeptId());
                    }
                }
                if (!included.containsAll(roots)) {
                    throw new ServiceException("所选部门已失效或无权访问");
                }
                query.in(SysUser::getDeptId, included);
            }
            case ROLE -> {
                if (roles.selectRoleByIds(ids).size() != ids.size()) {
                    throw new ServiceException("所选角色已失效或无权访问");
                }
                var members = userRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery()
                    .select(SysUserRole::getUserId).in(SysUserRole::getRoleId, ids))
                    .stream().map(SysUserRole::getUserId).distinct().toList();
                if (members.isEmpty()) {
                    throw new ServiceException("所选角色没有可接收的用户");
                }
                query.in(SysUser::getUserId, members);
            }
            default -> throw new ServiceException("发布范围无效");
        }
        List<Long> users = userMapper.selectUserList(query).stream().map(SysUserVo::getUserId).distinct().toList();
        if (users.isEmpty() || users.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new ServiceException("所选范围没有可接收的用户");
        }
        return users;
    }

    private PushPayloadDTO payload(SysNotice notice, String type, Map<String, Object> data) {
        return PushPayloadDTO.of(
            PushTypeEnum.NOTICE,
            PushSourceEnum.NOTICE,
            "[" + type + "] " + notice.getNoticeTitle(),
            data,
            "/system/notice?noticeId=" + notice.getNoticeId()
        );
    }
}
