package com.marvel.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.marvel.common.mybatis.core.domain.BaseEntity;


/**
 * 通知公告表 sys_notice
 *
 * @author Lion Li
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_notice")
public class SysNotice extends BaseEntity {

    /**
     * 公告ID
     */
    @TableId(value = "notice_id")
    private Long noticeId;

    /**
     * 公告标题
     */
    private String noticeTitle;

    /**
     * 公告类型（1通知 2公告）
     */
    private String noticeType;

    /**
     * 公告内容
     */
    private String noticeContent;

    private NoticeScope noticeScope;

    /** 英文逗号分隔的部门或角色 ID。 */
    private String targetIds;

    /**
     * 发布状态（0已发布 1未发布）
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

}
