package com.marvel.system.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.marvel.common.translation.annotation.Translation;
import com.marvel.common.translation.constant.TransConstant;
import com.marvel.system.domain.SysNotice;
import com.marvel.system.domain.NoticeScope;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;


/**
 * 通知公告视图对象 sys_notice
 *
 * @author Michelle.Chung
 */
@Data
@AutoMapper(target = SysNotice.class)
public class SysNoticeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 公告ID
     */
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

    /**
     * 创建者
     */
    private Long createBy;

    /**
     * 创建人名称
     */
    @Translation(type = TransConstant.USER_ID_TO_NAME, mapper = "createBy")
    private String createByName;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

}
