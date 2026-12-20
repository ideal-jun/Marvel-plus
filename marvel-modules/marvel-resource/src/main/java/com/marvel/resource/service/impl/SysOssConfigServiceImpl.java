package com.marvel.resource.service.impl;

import com.marvel.resource.mapper.SysOssMapper;
import com.marvel.resource.mapper.AsyncTaskMapper;
import com.marvel.resource.domain.SysOss;
import com.marvel.resource.domain.AsyncTask;
import com.marvel.resource.service.AsyncTaskService.Target;
import com.marvel.resource.service.AsyncTaskService.OssDelete;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.common.redis.utils.RedisUtils;
import com.marvel.resource.domain.SysOssConfig;
import com.marvel.resource.domain.bo.SysOssConfigBo;
import com.marvel.resource.domain.vo.SysOssConfigVo;
import com.marvel.resource.event.OssConfigChangeEvent;
import com.marvel.resource.infrastructure.oss.constant.OssConstant;
import com.marvel.resource.mapper.SysOssConfigMapper;
import com.marvel.resource.service.SysOssConfigService;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 对象存储配置Service业务层处理
 *
 * @author Lion Li
 * @author 孤舟烟雨
 * @date 2021-08-13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysOssConfigServiceImpl implements SysOssConfigService {

    private final ApplicationEventPublisher events;

    private final SysOssConfigMapper ossConfigMapper;
    private final SysOssMapper files;
    private final AsyncTaskMapper tasks;

    @Override
    @Lock4j(name = "oss:config", keys = "'write'")
    public void init() {
        CacheUtils.clear(CacheNames.SYS_OSS_CONFIG);
        RedisUtils.deleteObject(OssConstant.DEFAULT_CONFIG_KEY);
        for (SysOssConfig config : ossConfigMapper.selectList()) {
            publishOssConfigSaved(config, null);
            if (SystemConstants.YES.equals(config.getStatus())) {
                events.publishEvent(OssConfigChangeEvent.useDefault(config.getConfigKey()));
            }
        }
    }

    @Override
    public SysOssConfigVo queryById(Long ossConfigId) {
        return ossConfigMapper.selectVoById(ossConfigId);
    }

    @Override
    public PageResult<SysOssConfigVo> queryPageList(SysOssConfigBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysOssConfig> lqw = buildQueryWrapper(bo);
        Page<SysOssConfigVo> result = ossConfigMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    /**
     * 构造对象存储配置列表查询条件。
     *
     * @param bo 配置筛选条件
     * @return 包含配置标识、桶名称和状态条件的查询包装器
     */
    private LambdaQueryWrapper<SysOssConfig> buildQueryWrapper(SysOssConfigBo bo) {
        return QueryBuilder.lambda(SysOssConfig.class)
            .eqIfText(SysOssConfig::getConfigKey, bo.getConfigKey())
            .likeIfText(SysOssConfig::getBucketName, bo.getBucketName())
            .eqIfText(SysOssConfig::getStatus, bo.getStatus())
            .orderByAsc(SysOssConfig::getOssConfigId)
            .build();
    }

    @Lock4j(name = "oss:config", keys = "'write'")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public Boolean insertByBo(SysOssConfigBo bo) {
        SysOssConfig config = MapstructUtils.convert(bo, SysOssConfig.class);
        validEntityBeforeSave(config);
        // 默认状态只允许从切换接口变更。
        config.setStatus(SystemConstants.NO);
        boolean flag = ossConfigMapper.insert(config) > 0;
        if (flag) {
            // 从数据库查询完整的数据做缓存
            config = ossConfigMapper.selectById(config.getOssConfigId());
            publishOssConfigSaved(config, null);
        }
        return flag;
    }

    @Lock4j(name = "oss:config", keys = "'write'")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public Boolean updateByBo(SysOssConfigBo bo) {
        SysOssConfig config = MapstructUtils.convert(bo, SysOssConfig.class);
        validEntityBeforeSave(config);
        SysOssConfig oldConfig = ossConfigMapper.selectById(config.getOssConfigId());
        if (oldConfig == null) {
            throw new ServiceException("存储配置不存在");
        }
        config.setStatus(oldConfig.getStatus());
        config.setAccessKey(resolveCredential(config.getAccessKey()));
        config.setSecretKey(resolveCredential(config.getSecretKey()));
        boolean flag = ossConfigMapper.lambda()
            .set(ObjectUtil.isNull(config.getPrefix()), SysOssConfig::getPrefix, "")
            .set(ObjectUtil.isNull(config.getRegion()), SysOssConfig::getRegion, "")
            .set(ObjectUtil.isNull(config.getExt1()), SysOssConfig::getExt1, "")
            .set(ObjectUtil.isNull(config.getRemark()), SysOssConfig::getRemark, "")
            .eq(SysOssConfig::getOssConfigId, config.getOssConfigId())
            .update(config);
        if (flag) {
            // 从数据库查询完整的数据做缓存
            config = ossConfigMapper.selectById(config.getOssConfigId());
            if (!oldConfig.getConfigKey().equals(config.getConfigKey())
                || !Target.of(oldConfig).equals(Target.of(config))) {
                checkUnused(oldConfig);
            }
            publishOssConfigSaved(config, oldConfig.getConfigKey());
            if (SystemConstants.YES.equals(config.getStatus())) {
                events.publishEvent(OssConfigChangeEvent.useDefault(config.getConfigKey()));
            }
        }
        return flag;
    }

    /**
     * 保存前的数据校验
     *
     * @param entity 待保存的对象存储配置实体
     */
    private void checkUnused(SysOssConfig config) {
        String key = config.getConfigKey();
        if (files.lambda().eq(SysOss::getService, key).exists()) {
            throw new ServiceException("存储配置仍有关联文件，不能删除或变更存储目标");
        }
        var pending = tasks.selectList(Wrappers.<AsyncTask>lambdaQuery()
            .select(AsyncTask::getPayload).eq(AsyncTask::getTaskType, "OSS_DELETE")
            .ne(AsyncTask::getStatus, "SUCCESS"));
        for (AsyncTask task : pending) {
            if (key.equals(JsonUtils.parseObject(task.getPayload(), OssDelete.class).destination())) {
                throw new ServiceException("请先处理该配置未完成的文件删除任务");
            }
        }
    }

    private void validEntityBeforeSave(SysOssConfig entity) {
        if (ossConfigMapper.lambda()
            .eq(SysOssConfig::getConfigKey, entity.getConfigKey())
            .neIfPresent(SysOssConfig::getOssConfigId, entity.getOssConfigId())
            .exists()) {
            throw new ServiceException("操作配置'{}'失败, 配置key已存在!", entity.getConfigKey());
        }
    }

    @Lock4j(name = "oss:config", keys = "'write'")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            if (CollUtil.containsAny(ids, OssConstant.SYSTEM_DATA_IDS)) {
                throw new ServiceException("系统内置, 不可删除!");
            }
        }
        List<SysOssConfig> list = ossConfigMapper.selectByIds(ids);
        if (list.size() != ids.size() || list.isEmpty()) {
            throw new ServiceException("存储配置不存在");
        }
        if (list.stream().anyMatch(config -> SystemConstants.YES.equals(config.getStatus()))) {
            throw new ServiceException("请先切换默认存储配置");
        }
        list.forEach(this::checkUnused);
        if (ossConfigMapper.deleteByIds(ids) != list.size()) {
            throw new ServiceException("删除存储配置失败");
        }
        list.forEach(config -> events.publishEvent(OssConfigChangeEvent.remove(config.getConfigKey())));
        return true;
    }

    @Lock4j(name = "oss:config", keys = "'write'")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateOssConfigStatus(SysOssConfigBo bo) {
        Long id = bo.getOssConfigId();
        if (id == null || !SystemConstants.YES.equals(bo.getStatus())) {
            throw new ServiceException("请选择要设为默认的存储配置");
        }
        SysOssConfig target = ossConfigMapper.selectById(id);
        if (target == null) {
            throw new ServiceException("存储配置不存在");
        }
        List<SysOssConfig> previous = ossConfigMapper.lambda()
            .eq(SysOssConfig::getStatus, SystemConstants.YES)
            .ne(SysOssConfig::getOssConfigId, id)
            .list();
        if (!previous.isEmpty()) {
            int cleared = ossConfigMapper.lambda()
                .set(SysOssConfig::getStatus, SystemConstants.NO)
                .eq(SysOssConfig::getStatus, SystemConstants.YES)
                .ne(SysOssConfig::getOssConfigId, id)
                .updateCount();
            if (cleared != previous.size()) {
                throw new ServiceException("默认存储配置已变更，请重试");
            }
            for (SysOssConfig old : previous) {
                old.setStatus(SystemConstants.NO);
                publishOssConfigSaved(old, null);
            }
        }
        if (!SystemConstants.YES.equals(target.getStatus())) {
            int updated = ossConfigMapper.lambda()
                .set(SysOssConfig::getStatus, SystemConstants.YES)
                .eq(SysOssConfig::getOssConfigId, id)
                .updateCount();
            if (updated != 1) {
                throw new ServiceException("设置默认存储失败");
            }
            target.setStatus(SystemConstants.YES);
        }
        publishOssConfigSaved(target, null);
        events.publishEvent(OssConfigChangeEvent.useDefault(target.getConfigKey()));
        return 1;
    }

    /**
     * 发布 OSS 配置保存事件。
     *
     * @param config       当前配置
     * @param oldConfigKey 变更前配置 key
     */
    private void publishOssConfigSaved(SysOssConfig config, String oldConfigKey) {
        events.publishEvent(OssConfigChangeEvent.save(
            config.getConfigKey(),
            oldConfigKey,
            JsonUtils.toJsonString(config)
        ));
    }

    /** 编辑时留空保持原值，非空时与新增使用相同长度限制。 */
    private String resolveCredential(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        if (value.length() < 2 || value.length() > 100) {
            throw new ServiceException("存储凭据长度需在 2 到 100 个字符之间");
        }
        return value;
    }
}
