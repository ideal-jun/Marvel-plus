package com.marvel.resource.sse;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 统一消息推送配置。
 *
 * @author Lion Li
 */
@Data
@ConfigurationProperties("message")
public class MessageProperties {

    /**
     * 是否启用消息推送。
     */
    private Boolean enabled = true;

    /**
     * 统一访问路径。
     */
    private String path = "/resource/message";

    /**
     * SSE 连接超时时间，单位毫秒。
     */
    private long sseTimeout = 86_400_000L;

    /**
     * 本地连接心跳检测间隔，单位秒。
     */
    private long heartbeatInterval = 60L;
}
