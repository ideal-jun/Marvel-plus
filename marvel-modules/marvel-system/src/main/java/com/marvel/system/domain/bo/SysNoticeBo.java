package com.marvel.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import jakarta.validation.constraints.NotNull;
import com.marvel.common.core.xss.Xss;
import com.marvel.system.domain.SysNotice;
import com.marvel.system.domain.NoticeScope;

import java.io.Serial;
import java.io.Serializable;

/**
 * 通知公告业务对象 sys_notice
 *
 * @author Michelle.Chung
 */

@Data
@AutoMapper(target = SysNotice.class, reverseConvertGenerate = false)
public class SysNoticeBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 公告ID
     */
    private Long noticeId;

    /**
     * 公告标题
     */
    @Xss(message = "公告标题不能包含脚本字符")
    @NotBlank(message = "公告标题不能为空")
    @Size(min = 0, max = 50, message = "公告标题不能超过{max}个字符")
    private String noticeTitle;

    /**
     * 公告类型（1通知 2公告）
     */
    private String noticeType;

    /**
     * 公告内容
     */
    private String noticeContent;

    @NotNull(message = "请选择发布范围")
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
     * 创建人名称
     */
    private String createByName;

}
