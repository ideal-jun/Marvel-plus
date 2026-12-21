package org.dromara.warm.flow.orm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.dromara.warm.flow.core.entity.RootEntity;

import java.util.Collection;

/**
 * Warm-Flow 2.1.3 的 WarmDaoImpl 仍以旧方法名调用批量删除。
 * 同名接口保留其二进制入口，实际删除交给 MyBatis-Plus 3.5.19。
 * 上游改用 deleteByIds 后移除此兼容接口。
 */
public interface WarmMapper<T extends RootEntity> extends BaseMapper<T> {

    default int deleteBatchIds(Collection<?> ids) {
        return deleteByIds(ids);
    }
}
