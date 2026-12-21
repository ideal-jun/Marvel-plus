package com.marvel.resource.domain.vo;

import com.marvel.common.translation.annotation.Translation;
import com.marvel.common.translation.constant.TransConstant;
import com.marvel.resource.domain.SysOss;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.apache.commons.io.FilenameUtils;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文件列表仅返回展示信息，不包含存储路径和访问地址。
 *
 * @author Lion Li
 */
@Data
@AutoMapper(target = SysOss.class)
public class SysOssListVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 对象存储主键
     */
    private Long ossId;

    /**
     * 原名
     */
    private String originalName;

    /**
     * 文件后缀名
     */
    private String fileSuffix;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 上传人
     */
    private Long createBy;

    /**
     * 上传人名称
     */
    @Translation(type = TransConstant.USER_ID_TO_NAME, mapper = "createBy")
    private String createByName;

    /**
     * 服务商
     */
    private String service;

    public void setOriginalName(String originalName) {
        this.originalName = FilenameUtils.getName(originalName);
    }
}
