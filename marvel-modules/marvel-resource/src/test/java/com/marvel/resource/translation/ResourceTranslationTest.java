package com.marvel.resource.translation;

import java.util.Set;
import com.marvel.resource.domain.vo.SysOssVo;
import com.marvel.resource.service.SysOssService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("内置翻译实现单元测试")
class ResourceTranslationTest {

    @Test
    @DisplayName("批量翻译 OSS 地址")
    void shouldTranslateOssUrlsInBatch() {
        SysOssService service = mock(SysOssService.class);
        when(service.listByIds(Set.of(1L))).thenReturn(List.of(oss(1L, "https://file/1")));
        when(service.listByIds(Set.of(2L, 1L))).thenReturn(List.of(
            oss(1L, "https://file/1"), oss(2L, "https://file/2")));
        OssUrlTranslationImpl translation = new OssUrlTranslationImpl(service);

        assertEquals("https://file/1", translation.translation(1L, null));
        assertNull(translation.translation(1, null));
        assertEquals(Map.of("2,1", "https://file/2,https://file/1", 1L, "https://file/1"),
            translation.translationBatch(new LinkedHashSet<>(List.of("2,1", 1L)), null));
        verify(service).listByIds(Set.of(2L, 1L));
    }

    private static SysOssVo oss(Long id, String url) {
        SysOssVo oss = new SysOssVo();
        oss.setOssId(id);
        oss.setUrl(url);
        return oss;
    }
}
