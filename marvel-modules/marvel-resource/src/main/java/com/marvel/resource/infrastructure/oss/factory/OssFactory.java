package com.marvel.resource.infrastructure.oss.factory;

import com.marvel.common.core.utils.SpringUtils;
import com.marvel.resource.service.SysOssConfigService;
import com.marvel.resource.domain.SysOssConfig;
import lombok.extern.slf4j.Slf4j;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.resource.infrastructure.oss.client.DefaultOssClientImpl;
import com.marvel.resource.infrastructure.oss.client.OssClient;
import com.marvel.resource.infrastructure.oss.config.OssClientConfig;
import com.marvel.resource.infrastructure.oss.constant.OssConstant;
import com.marvel.resource.infrastructure.oss.exception.S3StorageException;
import com.marvel.resource.infrastructure.oss.properties.OssProperties;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.common.redis.utils.RedisUtils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * S3存储客户端工厂
 *
 * @author 秋辞未寒
 */
@Slf4j
public class OssFactory {

    private static final Map<String, OssClient> CLIENT_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, ReentrantLock> CLIENT_LOCKS = new ConcurrentHashMap<>();

    /**
     * 获取默认实例
     */
    public static OssClient instance() {
        // 获取redis 默认类型
        String configKey = RedisUtils.getCacheObject(OssConstant.DEFAULT_CONFIG_KEY);
        if (StringUtils.isEmpty(configKey)) {
            SpringUtils.getBean(SysOssConfigService.class).init();
            configKey = RedisUtils.getCacheObject(OssConstant.DEFAULT_CONFIG_KEY);
        }
        if (StringUtils.isEmpty(configKey)) {
            throw S3StorageException.form("文件存储服务类型无法找到!");
        }
        return instance(configKey);
    }

    /**
     * 根据类型获取实例
     */
    public static OssClient instance(String configKey) {
        if (StringUtils.isBlank(configKey)) {
            throw S3StorageException.form("文件存储服务类型无法找到!");
        }
        String json = CacheUtils.get(CacheNames.SYS_OSS_CONFIG, configKey);
        if (json == null) {
            SpringUtils.getBean(SysOssConfigService.class).init();
            json = CacheUtils.get(CacheNames.SYS_OSS_CONFIG, configKey);
        }
        if (json == null) {
            throw S3StorageException.form("系统异常, '" + configKey + "'配置信息不存在!");
        }
        return client(configKey, json);
    }

    public static OssClient forDeletion(SysOssConfig verified) {
        return client(verified.getConfigKey(), JsonUtils.toJsonString(verified));
    }

    private static OssClient client(String configKey, String json) {
        OssProperties properties = JsonUtils.parseObject(json, OssProperties.class);
        OssClientConfig config = OssClientConfig.formProperties(properties);
        ReentrantLock lock = getClientLock(configKey);
        lock.lock();
        try {
            OssClient client = CLIENT_CACHE.get(configKey);
            if (client != null) {
                if (client.verifyConfig(config)) {
                    return client;
                }
                closeClient(configKey, client);
            }
            OssClient newClient = new DefaultOssClientImpl(configKey, config);
            CLIENT_CACHE.put(configKey, newClient);
            return newClient;
        } finally {
            lock.unlock();
        }
    }

    /**
     * 移除实例
     */
    public static boolean remove(String configKey) {
        if (StringUtils.isBlank(configKey)) {
            return false;
        }
        ReentrantLock lock = getClientLock(configKey);
        lock.lock();
        try {
            OssClient client = CLIENT_CACHE.remove(configKey);
            if (client == null) {
                return false;
            }
            closeClient(configKey, client);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /**
     * 获取指定配置键对应的客户端锁。
     *
     * @param configKey 配置键
     * @return 客户端锁
     */
    private static ReentrantLock getClientLock(String configKey) {
        return CLIENT_LOCKS.computeIfAbsent(configKey, key -> new ReentrantLock());
    }

    /**
     * 关闭 OSS 客户端。
     *
     * @param configKey 配置键
     * @param client    OSS 客户端
     */
    private static void closeClient(String configKey, OssClient client) {
        try {
            client.close();
        } catch (Exception e) {
            log.warn("S3存储客户端 [{}] 关闭异常，错误信息: {}", configKey, e.getMessage(), e);
        }
    }

}
