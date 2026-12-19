package com.marvel.resource.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.resource.domain.bo.SysOssConfigBo;
import com.marvel.resource.domain.vo.SysOssConfigVo;

import java.util.Collection;

/** 对象存储配置服务。 */
public interface SysOssConfigService {

    /**
     * 项目启动时，初始化参数到缓存，加载配置类
     */
    void init();

    /**
     * 查询对象存储配置详情。
     *
     * @param ossConfigId 配置主键
     * @return 对象存储配置详情
     */
    SysOssConfigVo queryById(Long ossConfigId);

    /**
     * 分页查询对象存储配置列表。
     *
     * @param bo        配置筛选条件
     * @param pageQuery 分页参数
     * @return 配置分页结果
     */
    PageResult<SysOssConfigVo> queryPageList(SysOssConfigBo bo, PageQuery pageQuery);

    /**
     * 新增对象存储配置并刷新缓存。
     *
     * @param bo 配置业务对象
     * @return 新增成功返回 {@code true}
     */
    Boolean insertByBo(SysOssConfigBo bo);

    /**
     * 更新对象存储配置并刷新缓存。
     *
     * @param bo 配置业务对象
     * @return 更新成功返回 {@code true}
     */
    Boolean updateByBo(SysOssConfigBo bo);

    /**
     * 删除对象存储配置并同步清理缓存。
     *
     * @param ids     主键集合
     * @param isValid 是否执行业务校验
     * @return 删除成功返回 {@code true}
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    /**
     * 启用禁用状态
     *
     * @param bo 配置业务对象
     * @return 更新条数
     */
    int updateOssConfigStatus(SysOssConfigBo bo);
}
