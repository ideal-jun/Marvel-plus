package com.marvel.common.core.utils;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.thread.Threading;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * spring工具类
 *
 * @author Lion Li
 */
@Component
public final class SpringUtils implements ApplicationContextAware, BeanFactoryPostProcessor, DisposableBean {

    private static volatile ApplicationContext current;
    private ApplicationContext owner;

    // 在普通单例创建之前就注册上下文，供依赖静态访问的基础组件使用。
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        current = owner;
    }

    @Override
    public void setApplicationContext(ApplicationContext context) {
        owner = context;
        current = context;
    }

    @Override
    public void destroy() {
        if (current == owner) current = null;
    }

    public static ApplicationContext getApplicationContext() {
        ApplicationContext context = current;
        if (context == null) throw new IllegalStateException("Spring 上下文尚未初始化");
        return context;
    }

    public static BeanFactory getBeanFactory() {
        return getApplicationContext().getAutowireCapableBeanFactory();
    }

    public static <T> T getBean(Class<T> type) {
        return getApplicationContext().getBean(type);
    }

    public static <T> T getBean(String name, Class<T> type) {
        return getApplicationContext().getBean(name, type);
    }

    public static String getProperty(String key) {
        return getApplicationContext().getEnvironment().getProperty(key);
    }

    public static String getProperty(String key, String fallback) {
        return getApplicationContext().getEnvironment().getProperty(key, fallback);
    }

    public static String getApplicationName() {
        return getProperty("spring.application.name");
    }

    /**
     * 获取aop代理对象
     */
    @SuppressWarnings("unchecked")
    public static <T> T getAopProxy(T invoker) {
        return (T) getBean(invoker.getClass());
    }


    /**
     * 获取spring上下文
     */
    public static ApplicationContext context() {
        return getApplicationContext();
    }

    /**
     * 当前是否启用虚拟线程。
     *
     * @return true 启用 false 未启用
     */
    public static boolean isVirtual() {
        return Threading.VIRTUAL.isActive(getBean(Environment.class));
    }

}
