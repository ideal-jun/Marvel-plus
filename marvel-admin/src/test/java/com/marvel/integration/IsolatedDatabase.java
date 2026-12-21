package com.marvel.integration;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.github.yulichang.injector.MPJSqlInjector;
import com.marvel.auth.api.SessionApi;
import com.marvel.common.core.service.DictService;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.resource.api.MessageApi;
import com.marvel.resource.mapper.*;
import com.marvel.resource.mapper.AsyncTaskMapper;
import com.marvel.resource.service.SysOssConfigService;
import com.marvel.resource.service.impl.SysMessageServiceImpl;
import com.marvel.resource.service.impl.SysOssConfigServiceImpl;
import com.marvel.system.mapper.*;
import com.marvel.system.service.*;
import com.marvel.system.service.impl.*;
import io.github.linpeilie.Converter;
import org.apache.ibatis.mapping.Environment;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.redisson.api.RedissonClient;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import javax.sql.DataSource;

import static org.mockito.Mockito.*;

/** 只装配被测 Service、真实 Mapper 和内存数据库，不读取应用数据源配置。 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
@EnableTransactionManagement
class IsolatedDatabase {
    @Bean
    DataSource dataSource() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build();
    }

    @Bean
    DataSourceTransactionManager transactionManager(DataSource source) {
        return new DataSourceTransactionManager(source);
    }

    @Bean
    JdbcTemplate jdbc(DataSource source) {
        return new JdbcTemplate(source);
    }

    @Bean
    SqlSessionTemplate session(DataSource source) {
        var config = new MybatisConfiguration();
        config.setEnvironment(new Environment("test", new SpringManagedTransactionFactory(), source));
        GlobalConfigUtils.setGlobalConfig(config, new GlobalConfig()
            .setDbConfig(new GlobalConfig.DbConfig()).setSqlInjector(new MPJSqlInjector()));
        List.of(SysOssMapper.class, AsyncTaskMapper.class, SysOssConfigMapper.class, SysNoticeMapper.class, SysMessageMapper.class,
            SysUserMapper.class, SysUserRoleMapper.class, SysUserPostMapper.class, SysRoleMapper.class,
            SysRoleMenuMapper.class, SysRoleDeptMapper.class, SysMenuMapper.class, SysDeptMapper.class, SysConfigMapper.class).forEach(config::addMapper);
        return new SqlSessionTemplate(new MybatisSqlSessionFactoryBuilder().build(config));
    }

    @Bean
    SpringUtils springUtil() {
        return new SpringUtils();
    }

    @Bean
    Converter converter() {
        return new Converter();
    }

    @Bean
    LocalValidatorFactoryBean validator() {
        return new LocalValidatorFactoryBean();
    }

    @Bean
    JsonMapper jsonMapper() {
        return JsonMapper.builder().build();
    }

    @Bean
    IdentifierGenerator ids() {
        AtomicLong sequence = new AtomicLong(100);
        return ignored -> sequence.incrementAndGet();
    }

    @Bean
    SysOssConfigService storage(SqlSessionTemplate sql, ApplicationEventPublisher events) {
        return new SysOssConfigServiceImpl(events, sql.getMapper(SysOssConfigMapper.class),
            sql.getMapper(SysOssMapper.class), sql.getMapper(AsyncTaskMapper.class));
    }

    @Bean
    MessageApi messages(SqlSessionTemplate sql) {
        return new SysMessageServiceImpl(sql.getMapper(SysMessageMapper.class), Optional.empty());
    }

    @Bean
    SysNoticeService notices(SqlSessionTemplate sql, MessageApi messages, SysDeptService departments, SysRoleService roles) {
        DictService dict = mock(DictService.class);
        when(dict.getDictLabel("sys_notice_type", "1")).thenReturn("通知");
        return new SysNoticeServiceImpl(dict, messages, sql.getMapper(SysNoticeMapper.class),
            sql.getMapper(SysUserMapper.class), sql.getMapper(SysUserRoleMapper.class), departments, roles);
    }

    @Bean
    SysMenuService menus(SqlSessionTemplate sql) {
        return new SysMenuServiceImpl(sql.getMapper(SysMenuMapper.class), sql.getMapper(SysRoleMapper.class),
            sql.getMapper(SysRoleMenuMapper.class));
    }

    @Bean
    SysRoleService roles(SqlSessionTemplate sql, ApplicationEventPublisher events) {
        return new SysRoleServiceImpl(events, sql.getMapper(SysRoleMapper.class), sql.getMapper(SysRoleMenuMapper.class),
            sql.getMapper(SysUserRoleMapper.class), sql.getMapper(SysRoleDeptMapper.class));
    }

    @Bean
    SysDeptService departments(SqlSessionTemplate sql, ApplicationEventPublisher events) {
        return new SysDeptServiceImpl(mock(SysPostService.class), sql.getMapper(SysDeptMapper.class),
            sql.getMapper(SysRoleMapper.class), sql.getMapper(SysUserMapper.class), events);
    }

    @Bean
    SysUserService users(SqlSessionTemplate sql, ApplicationEventPublisher events, SysRoleService roles, SysDeptService departments) {
        return new SysUserServiceImpl(events, departments, roles, mock(SysPostService.class), mock(SessionApi.class),
            sql.getMapper(SysUserMapper.class), mock(SysDeptMapper.class), sql.getMapper(SysRoleMapper.class),
            mock(SysPostMapper.class), sql.getMapper(SysUserRoleMapper.class), sql.getMapper(SysUserPostMapper.class));
    }

    @Bean
    SysConfigService configs(SqlSessionTemplate sql) {
        return new SysConfigServiceImpl(sql.getMapper(SysConfigMapper.class));
    }

    @Bean
    CacheManager cacheManager() {
        return new TransactionAwareCacheManagerProxy(new ConcurrentMapCacheManager());
    }

    @Bean
    RedissonClient redis() {
        return mock(RedissonClient.class);
    }
}
