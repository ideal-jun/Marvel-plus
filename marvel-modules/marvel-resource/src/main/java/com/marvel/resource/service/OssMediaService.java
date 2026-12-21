package com.marvel.resource.service;

import com.marvel.resource.domain.vo.SysOssVo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public interface OssMediaService {

    /** 只允许受支持的音视频文件。 */
    SysOssVo requireMedia(Long ossId);

    /** 按浏览器请求的单段字节区间传输媒体内容。 */
    void stream(Long ossId, HttpServletRequest request, HttpServletResponse response) throws IOException;
}
