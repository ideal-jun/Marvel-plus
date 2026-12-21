package com.marvel.resource.translation;

import com.marvel.common.core.utils.Convert;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.translation.annotation.TranslationType;
import com.marvel.common.translation.constant.TransConstant;
import com.marvel.common.translation.core.TranslationInterface;
import com.marvel.resource.domain.vo.SysOssVo;
import com.marvel.resource.service.SysOssService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * OSS翻译实现
 *
 * @author Lion Li
 */
@AllArgsConstructor
@Component
@TranslationType(type = TransConstant.OSS_ID_TO_URL)
public class OssUrlTranslationImpl implements TranslationInterface<String> {

    private final SysOssService ossService;

    /**
     * 将 OSS ID 或 ID 集合翻译为访问地址。
     *
     * @param key   OSS ID 或逗号分隔的 ID 字符串
     * @param other 额外参数
     * @return 访问地址
     */
    @Override
    public String translation(Object key, String other) {
        if (key instanceof String || key instanceof Long) {
            return translationBatch(Set.of(key), other).get(key);
        }
        return null;
    }

    /**
     * 批量将 OSS ID 翻译为访问地址。
     *
     * @param keys  OSS ID 集合
     * @param other 额外参数
     * @return OSS ID 与访问地址映射
     */
    @Override
    public Map<Object, String> translationBatch(Set<Object> keys, String other) {
        Set<Long> ossIds = collectLongIds(keys);
        if (ossIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> ossUrls = new LinkedHashMap<>(StreamUtils.toMap(ossService.listByIds(ossIds), SysOssVo::getOssId, SysOssVo::getUrl));
        Map<Object, String> result = new LinkedHashMap<>(keys.size());
        for (Object key : keys) {
            result.put(key, buildValue(key, ossUrls));
        }
        return result;
    }

    /**
     * 根据原始键构建 OSS 地址翻译值。
     *
     * @param source  原始键
     * @param ossUrls OSS ID 与访问地址映射
     * @return OSS 访问地址
     */
    private String buildValue(Object source, Map<Long, String> ossUrls) {
        if (source instanceof String ids) {
            return joinMappedValues(ids, ossUrls::get);
        }
        return source == null ? null : ossUrls.get(Convert.toLong(source));
    }
}
