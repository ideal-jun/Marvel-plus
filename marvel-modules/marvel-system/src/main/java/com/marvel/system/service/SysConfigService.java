package com.marvel.system.service;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.ObjectUtils;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.system.domain.SysConfig;
import com.marvel.system.domain.bo.SysConfigBo;
import com.marvel.system.domain.vo.SysConfigVo;
import com.marvel.system.mapper.SysConfigMapper;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 参数配置 服务层实现
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysConfigService {

    private final SysConfigMapper configMapper;

    /**
     * 分页查询参数配置列表
     *
     * @param config    查询条件
     * @param pageQuery 分页参数
     * @return 参数配置分页列表
     */
    public PageResult<SysConfigVo> selectPageConfigList(SysConfigBo config, PageQuery pageQuery) {
        LambdaQueryWrapper<SysConfig> lqw = buildQueryWrapper(config);
        Page<SysConfigVo> page = configMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 查询参数配置信息
     *
     * @param configId 参数配置ID
     * @return 参数配置信息
     */
    public SysConfigVo selectConfigById(Long configId) {
        return configMapper.selectVoById(configId);
    }

    /**
     * 根据键名查询参数配置信息
     *
     * @param configKey 参数key
     * @return 参数键值
     */
    @Cacheable(cacheNames = CacheNames.SYS_CONFIG, key = "#configKey")
    public String selectConfigByKey(String configKey) {
        SysConfig retConfig = configMapper.lambda().eq(SysConfig::getConfigKey, configKey).one();
        return ObjectUtils.notNullGetter(retConfig, SysConfig::getConfigValue, StringUtils.EMPTY);
    }

    /**
     * 获取注册开关
     *
     * @return true开启，false关闭
     */
    public boolean selectRegisterEnabled() {
        return Convert.toBool(SpringUtils.getAopProxy(this).selectConfigByKey("sys.account.registerUser"));
    }

    /**
     * 查询参数配置列表
     *
     * @param config 参数配置信息
     * @return 参数配置集合
     */
    public List<SysConfigVo> selectConfigList(SysConfigBo config) {
        LambdaQueryWrapper<SysConfig> lqw = buildQueryWrapper(config);
        return configMapper.selectVoList(lqw);
    }

    /**
     * 构造参数配置列表查询条件。
     *
     * @param bo 参数配置筛选条件
     * @return 包含名称、键名、类型与时间区间的查询包装器
     */
    private LambdaQueryWrapper<SysConfig> buildQueryWrapper(SysConfigBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(SysConfig.class)
            .likeIfText(SysConfig::getConfigName, bo.getConfigName())
            .eqIfText(SysConfig::getConfigType, bo.getConfigType())
            .likeIfText(SysConfig::getConfigKey, bo.getConfigKey())
            .betweenParams(SysConfig::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(SysConfig::getConfigId)
            .build();
    }

    /**
     * 新增参数配置
     *
     * @param bo 参数配置信息
     * @return 结果
     */
    @CachePut(cacheNames = CacheNames.SYS_CONFIG, key = "#bo.configKey")
    public String insertConfig(SysConfigBo bo) {
        SysConfig config = MapstructUtils.convert(bo, SysConfig.class);
        int row = configMapper.insert(config);
        if (row > 0) {
            return config.getConfigValue();
        }
        throw new ServiceException("操作失败");
    }

    /**
     * 修改参数配置
     *
     * @param bo 参数配置信息
     * @return 结果
     */
    @CachePut(cacheNames = CacheNames.SYS_CONFIG, key = "#bo.configKey")
    public String updateConfig(SysConfigBo bo) {
        int row;
        SysConfig config = MapstructUtils.convert(bo, SysConfig.class);
        if (config.getConfigId() != null) {
            SysConfig temp = configMapper.selectById(config.getConfigId());
            if (ObjectUtil.isNotNull(temp) && !StringUtils.equals(temp.getConfigKey(), config.getConfigKey())) {
                CacheUtils.evict(CacheNames.SYS_CONFIG, temp.getConfigKey());
            }
            row = configMapper.updateById(config);
        } else {
            CacheUtils.evict(CacheNames.SYS_CONFIG, config.getConfigKey());
            row = configMapper.lambda()
                .eq(SysConfig::getConfigKey, config.getConfigKey())
                .updateCount(config);
        }
        if (row > 0) {
            return config.getConfigValue();
        }
        throw new ServiceException("操作失败");
    }

    /**
     * 批量删除参数信息
     *
     * @param configIds 需要删除的参数ID
     */
    public void deleteConfigByIds(Collection<Long> configIds) {
        List<SysConfig> list = configMapper.selectByIds(configIds);
        list.forEach(config -> {
            if (StringUtils.equals(SystemConstants.YES, config.getConfigType())) {
                throw new ServiceException("内置参数【{}】不能删除", config.getConfigKey());
            }
            CacheUtils.evict(CacheNames.SYS_CONFIG, config.getConfigKey());
        });
        configMapper.deleteByIds(configIds);
    }

    /**
     * 重置参数缓存数据
     */
    public void resetConfigCache() {
        CacheUtils.clear(CacheNames.SYS_CONFIG);
    }

    /**
     * 校验参数键名是否唯一
     *
     * @param config 参数配置信息
     * @return 结果
     */
    public boolean checkConfigKeyUnique(SysConfigBo config) {
        boolean exist = configMapper.lambda()
            .eq(SysConfig::getConfigKey, config.getConfigKey())
            .neIfPresent(SysConfig::getConfigId, config.getConfigId())
            .exists();
        return !exist;
    }
}
