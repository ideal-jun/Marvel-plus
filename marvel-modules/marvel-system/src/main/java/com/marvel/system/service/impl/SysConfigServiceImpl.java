package com.marvel.system.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.ObjectUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.system.domain.SysConfig;
import com.marvel.system.domain.bo.SysConfigBo;
import com.marvel.system.domain.vo.SysConfigVo;
import com.marvel.system.mapper.SysConfigMapper;
import com.marvel.system.service.SysConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
public class SysConfigServiceImpl implements SysConfigService {

    private final SysConfigMapper configMapper;

    @Override
    public PageResult<SysConfigVo> selectPageConfigList(SysConfigBo config, PageQuery pageQuery) {
        LambdaQueryWrapper<SysConfig> lqw = buildQueryWrapper(config);
        Page<SysConfigVo> page = configMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public SysConfigVo selectConfigById(Long configId) {
        return configMapper.selectVoById(configId);
    }

    @Cacheable(cacheNames = CacheNames.SYS_CONFIG, key = "#configKey")
    @Override
    public String selectConfigByKey(String configKey) {
        SysConfig retConfig = configMapper.lambda().eq(SysConfig::getConfigKey, configKey).one();
        return ObjectUtils.notNullGetter(retConfig, SysConfig::getConfigValue, StringUtils.EMPTY);
    }

    @Override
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

    @CachePut(cacheNames = CacheNames.SYS_CONFIG, key = "#bo.configKey")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public String insertConfig(SysConfigBo bo) {
        validateConfig(bo, "新增");
        SysConfig config = MapstructUtils.convert(bo, SysConfig.class);
        int row = configMapper.insert(config);
        if (row > 0) {
            return config.getConfigValue();
        }
        throw new ServiceException("操作失败");
    }

    @CachePut(cacheNames = CacheNames.SYS_CONFIG, key = "#bo.configKey")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public String updateConfig(SysConfigBo bo) {
        if (bo.getConfigId() != null) {
            validateConfig(bo, "修改");
        }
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

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteConfigByIds(Collection<Long> configIds) {
        List<SysConfig> list = configMapper.selectByIds(configIds);
        list.forEach(config -> {
            if (StringUtils.equals(SystemConstants.YES, config.getConfigType())) {
                throw new ServiceException("内置参数【{}】不能删除", config.getConfigKey());
            }
            CacheUtils.evict(CacheNames.SYS_CONFIG, config.getConfigKey());
        });
        if (configMapper.deleteByIds(configIds) != configIds.size()) {
            throw new ServiceException("所选数据已变更，请刷新后重试");
        }
    }

    @Override
    public void resetConfigCache() {
        CacheUtils.clear(CacheNames.SYS_CONFIG);
    }

    private boolean checkConfigKeyUnique(SysConfigBo config) {
        boolean exist = configMapper.lambda()
            .eq(SysConfig::getConfigKey, config.getConfigKey())
            .neIfPresent(SysConfig::getConfigId, config.getConfigId())
            .exists();
        return !exist;
    }

    private void validateConfig(SysConfigBo config, String operation) {
        if (!checkConfigKeyUnique(config)) {
            throw new ServiceException(operation + "参数'" + config.getConfigName() + "'失败，参数键名已存在");
        }
    }
}
