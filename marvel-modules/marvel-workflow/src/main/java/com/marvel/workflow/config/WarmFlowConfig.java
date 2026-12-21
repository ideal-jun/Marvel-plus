package com.marvel.workflow.config;

import cn.dev33.satoken.stp.StpUtil;
import com.marvel.common.core.utils.ServletUtils;
import com.marvel.workflow.common.ConditionalOnEnable;
import org.dromara.warm.flow.ui.service.DesignerAuthHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerMapping;

/**
 * WarmFlow 工作流配置入口，在工作流开关开启时注册相关组件。
 *
 * @author may
 */
@ConditionalOnEnable
@Configuration
public class WarmFlowConfig {

    // 只开放嵌入式设计器使用的接口。任务办理仍走本项目的业务接口。
    @Bean
    DesignerAuthHandler designerAuthHandler() {
        return () -> {
            if (!StpUtil.isLogin() || !StpUtil.hasPermission("workflow:definition:query")) {
                return false;
            }
            var request = ServletUtils.getRequest();
            String mapping = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
            if ("/warm-flow/save-json".equals(mapping)) {
                return StpUtil.hasPermission("workflow:definition:edit");
            }
            return "GET".equals(request.getMethod()) && !mapping.startsWith("/warm-flow/execute/");
        };
    }

}

