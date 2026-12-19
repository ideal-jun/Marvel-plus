package com.marvel.resource.runner;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.marvel.resource.service.SysOssConfigService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 初始化资源模块的 OSS 配置缓存
 *
 * @author Lion Li
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class ResourceApplicationRunner implements ApplicationRunner {

    private final SysOssConfigService ossConfigService;

    /**
     * 应用启动后初始化 OSS 配置缓存。
     *
     * @param args 启动参数
     */
    @Override
    public void run(ApplicationArguments args) throws Exception {
        ossConfigService.init();
    }

}
