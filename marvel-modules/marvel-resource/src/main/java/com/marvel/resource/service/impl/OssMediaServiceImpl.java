package com.marvel.resource.service.impl;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.resource.domain.vo.SysOssVo;
import com.marvel.resource.infrastructure.oss.client.OssClient;
import com.marvel.resource.infrastructure.oss.factory.OssFactory;
import com.marvel.resource.service.OssMediaService;
import com.marvel.resource.service.SysOssService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.commons.io.FilenameUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static java.util.Map.entry;

@Service
@RequiredArgsConstructor
public class OssMediaServiceImpl implements OssMediaService {

    private static final Map<String, String> TYPES = Map.ofEntries(
        entry("mp3", "audio/mpeg"), entry("wav", "audio/wav"), entry("flac", "audio/flac"),
        entry("m4a", "audio/mp4"), entry("ogg", "audio/ogg"), entry("aac", "audio/aac"),
        entry("mp4", "video/mp4"), entry("m4v", "video/mp4"), entry("webm", "video/webm"),
        entry("mov", "video/quicktime"), entry("avi", "video/x-msvideo"), entry("mkv", "video/x-matroska")
    );

    private final SysOssService ossService;

    @Override
    public SysOssVo requireMedia(Long ossId) {
        SysOssVo file = ossService.getById(ossId);
        if (file == null) {
            throw new ServiceException("文件不存在");
        }
        if (!TYPES.containsKey(extension(file))) {
            throw new ServiceException("不支持预览该文件类型");
        }
        return file;
    }

    private String extension(SysOssVo file) {
        return FilenameUtils.getExtension(file.getOriginalName()).toLowerCase(Locale.ROOT);
    }

    @Override
    public void stream(Long ossId, HttpServletRequest request, HttpServletResponse response) throws IOException {
        SysOssVo file = requireMedia(ossId);
        OssClient client = OssFactory.instance(file.getService());
        String key = file.getFileName();
        long size = client.contentLength(key);
        response.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
        response.setContentType(TYPES.get(extension(file)));
        if ("HEAD".equals(request.getMethod())) {
            response.setContentLengthLong(size);
            return;
        }

        String range = request.getHeader(HttpHeaders.RANGE);
        String storageRange = null;
        long length = size;
        if (range != null && request.getHeader(HttpHeaders.IF_RANGE) == null) {
            try {
                List<HttpRange> ranges = HttpRange.parseRanges(range);
                if (ranges.size() != 1) {
                    throw new IllegalArgumentException();
                }
                long start = ranges.getFirst().getRangeStart(size);
                long end = ranges.getFirst().getRangeEnd(size);
                if (size == 0 || start >= size || end < start) {
                    throw new IllegalArgumentException();
                }
                storageRange = "bytes=" + start + "-" + end;
                length = end - start + 1;
                response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
                response.setHeader(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + size);
            } catch (IllegalArgumentException ex) {
                response.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
                response.setHeader(HttpHeaders.CONTENT_RANGE, "bytes */" + size);
                response.setContentLengthLong(0);
                return;
            }
        }
        response.setContentLengthLong(length);
        if (length == 0) return;
        try (InputStream stream = client.openStream(key, storageRange)) {
            stream.transferTo(response.getOutputStream());
        } catch (AsyncRequestNotUsableException ignored) {
            // 播放器跳转或关闭时会取消旧请求，响应已无法写入。
        }
    }
}
