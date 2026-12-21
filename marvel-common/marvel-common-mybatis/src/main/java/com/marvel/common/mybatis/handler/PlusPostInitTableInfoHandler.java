package com.marvel.common.mybatis.handler;

import com.baomidou.mybatisplus.core.handlers.PostInitTableInfoHandler;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.marvel.common.core.utils.Convert;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.reflect.ReflectUtils;
import org.apache.ibatis.session.Configuration;

/**
 * 修改表信息初始化方式
 * 目前用于全局修改是否使用逻辑删除
 *
 * @author junge
 */
public class PlusPostInitTableInfoHandler implements PostInitTableInfoHandler {

    /**
     * 表信息初始化后统一调整逻辑删除开关。
     *
     * @param tableInfo     表信息
     * @param configuration MyBatis 配置
     * @return 调整后的表信息
     */
    @Override
    public TableInfo postTableInfo(TableInfo tableInfo, Configuration configuration) {
        String flag = SpringUtils.getProperty("mybatis-plus.enableLogicDelete", "true");
        // 只有关闭时 统一设置false 为true时mp自动判断不处理
        if (!Convert.toBool(flag, false)) {
            ReflectUtils.setFieldValue(tableInfo, "withLogicDelete", false);
        }
        return tableInfo;
    }

}
