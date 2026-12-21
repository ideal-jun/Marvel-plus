package com.marvel.resource.service.impl;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.resource.domain.vo.SysOssVo;
import com.marvel.resource.infrastructure.oss.client.OssClient;
import com.marvel.resource.infrastructure.oss.factory.OssFactory;
import com.marvel.resource.service.SysOssService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OssMediaServiceTest {
    private final SysOssService files = mock(SysOssService.class);
    private final OssMediaServiceImpl service = new OssMediaServiceImpl(files);
    private final OssClient storage = mock(OssClient.class);
    private final SysOssVo file = new SysOssVo();

    OssMediaServiceTest() {
        file.setService("minio");
        file.setOriginalName("test.MP4");
        file.setFileName("private/key");
        when(files.getById(1L)).thenReturn(file);
        when(storage.contentLength("private/key")).thenReturn(10L);
    }

    private MockHttpServletResponse request(String method, String range) throws IOException {
        var request = new MockHttpServletRequest(method, "/resource/oss/media/1/stream");
        if (range != null) request.addHeader("Range", range);
        var response = new MockHttpServletResponse();
        try (var factory = mockStatic(OssFactory.class)) {
            factory.when(() -> OssFactory.instance("minio")).thenReturn(storage);
            service.stream(1L, request, response);
        }
        return response;
    }

    @Test
    void closesStorageStreamOnSeekButPropagatesStorageFailures() throws IOException {
        var stream = mock(java.io.InputStream.class);
        when(storage.openStream("private/key", "bytes=0-9")).thenReturn(stream);
        when(stream.transferTo(any())).thenThrow(new AsyncRequestNotUsableException("Broken pipe"))
            .thenThrow(new IOException("storage failure"));
        assertEquals(206, request("GET", "bytes=0-").getStatus());
        verify(stream).close();
        assertThrows(IOException.class, () -> request("GET", "bytes=0-"));
    }

    @ParameterizedTest
    @CsvSource({"bytes=2-4,2-4,234", "bytes=-3,7-9,789", "bytes=8-,8-9,89", "bytes=7-50,7-9,789"})
    void readsOnlyRequestedBytes(String header, String expected, String body) throws IOException {
        var stream = spy(new ByteArrayInputStream(body.getBytes(StandardCharsets.US_ASCII)));
        when(storage.openStream("private/key", "bytes=" + expected)).thenReturn(stream);
        var response = request("GET", header);
        assertEquals(206, response.getStatus());
        assertEquals("bytes " + expected + "/10", response.getHeader("Content-Range"));
        assertEquals("video/mp4", response.getContentType());
        assertEquals(body.length(), response.getContentLengthLong());
        assertEquals(body, response.getContentAsString());
        verify(stream).close();
    }

    @ParameterizedTest
    @ValueSource(strings = {"bytes=10-", "bytes=8-1", "bytes=-0", "bytes=abc", "bytes=1-2,5-6"})
    void rejectsInvalidOrUnsupportedRanges(String header) throws IOException {
        var response = request("GET", header);
        assertEquals(416, response.getStatus());
        assertEquals("bytes */10", response.getHeader("Content-Range"));
        verify(storage, never()).openStream(any(), any());
    }

    @Test
    void handlesHeadAndWholeFile() throws IOException {
        file.setOriginalName("voice.mp3");
        var head = request("HEAD", null);
        assertEquals("audio/mpeg", head.getContentType());
        assertEquals(10, head.getContentLengthLong());
        assertEquals("bytes", head.getHeader("Accept-Ranges"));
        verify(storage, never()).openStream(any(), any());
        when(storage.openStream("private/key", null)).thenReturn(new ByteArrayInputStream(new byte[10]));
        var response = request("GET", null);
        assertEquals(200, response.getStatus());
        assertEquals(10, response.getContentAsByteArray().length);
    }

    @Test
    void rejectsMissingAndNonMediaFiles() {
        file.setOriginalName("movie.mp4.html");
        assertThrows(ServiceException.class, () -> service.requireMedia(1L));
        assertThrows(ServiceException.class, () -> service.requireMedia(2L));
    }
}
