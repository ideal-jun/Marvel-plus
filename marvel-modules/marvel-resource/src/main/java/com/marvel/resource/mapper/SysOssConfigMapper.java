package com.marvel.resource.mapper;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.mybatis.core.mapper.BaseMapperPlus;
import com.marvel.resource.domain.SysOssConfig;
import com.marvel.resource.domain.vo.SysOssConfigVo;

/**
 * 对象存储配置Mapper接口
 *
 * @author Lion Li
 * @author 孤舟烟雨
 * @date 2021-08-13
 */
public interface SysOssConfigMapper extends BaseMapperPlus<SysOssConfig, SysOssConfigVo> {
    default SysOssConfig requireByKey(String key) {
        SysOssConfig config = lambda().eq(SysOssConfig::getConfigKey, key).one();
        if (config == null) {
            throw new ServiceException("存储配置不存在");
        }
        return config;
    }

}
