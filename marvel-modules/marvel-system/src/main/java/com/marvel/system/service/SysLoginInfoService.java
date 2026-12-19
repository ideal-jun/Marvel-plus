package com.marvel.system.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.log.event.LoginInfoEvent;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.system.domain.bo.SysLoginInfoBo;
import com.marvel.system.domain.vo.SysLoginInfoVo;

import java.util.List;

/** 登录日志服务。 */
public interface SysLoginInfoService {

    /**
     * 记录登录信息
     *
     * @param loginInfoEvent 登录事件
     */
    void recordLoginInfo(LoginInfoEvent loginInfoEvent);

    /**
     * 分页查询登录日志列表
     *
     * @param loginInfo 查询条件
     * @param pageQuery 分页参数
     * @return 登录日志分页列表
     */
    PageResult<SysLoginInfoVo> selectPageLoginInfoList(SysLoginInfoBo loginInfo, PageQuery pageQuery);

    /**
     * 新增系统登录日志
     *
     * @param bo 访问日志对象
     */
    void insertLoginInfo(SysLoginInfoBo bo);

    /**
     * 查询系统登录日志集合
     *
     * @param loginInfo 访问日志对象
     * @return 登录记录集合
     */
    List<SysLoginInfoVo> selectLoginInfoList(SysLoginInfoBo loginInfo);

    /**
     * 批量删除系统登录日志
     *
     * @param infoIds 需要删除的登录日志ID
     * @return 结果
     */
    int deleteLoginInfoByIds(Long[] infoIds);

    /**
     * 清空系统登录日志
     */
    void cleanLoginInfo();
}
