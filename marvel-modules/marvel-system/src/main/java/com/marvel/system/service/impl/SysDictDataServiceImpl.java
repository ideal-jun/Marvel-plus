package com.marvel.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.system.domain.SysDictData;
import com.marvel.system.domain.bo.SysDictDataBo;
import com.marvel.system.domain.vo.SysDictDataVo;
import com.marvel.system.mapper.SysDictDataMapper;
import com.marvel.system.service.SysDictDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CachePut;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * 字典 业务层处理
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysDictDataServiceImpl implements SysDictDataService {

    private final SysDictDataMapper dictDataMapper;

    @Override
    public PageResult<SysDictDataVo> selectPageDictDataList(SysDictDataBo dictData, PageQuery pageQuery) {
        LambdaQueryWrapper<SysDictData> lqw = buildQueryWrapper(dictData);
        Page<SysDictDataVo> page = dictDataMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<SysDictDataVo> selectDictDataList(SysDictDataBo dictData) {
        LambdaQueryWrapper<SysDictData> lqw = buildQueryWrapper(dictData);
        return dictDataMapper.selectVoList(lqw);
    }

    /**
     * 构造字典数据列表查询条件。
     *
     * @param bo 字典数据筛选条件
     * @return 包含排序号、标签和字典类型条件的查询包装器
     */
    private LambdaQueryWrapper<SysDictData> buildQueryWrapper(SysDictDataBo bo) {
        return QueryBuilder.lambda(SysDictData.class)
            .eqIfPresent(SysDictData::getDictSort, bo.getDictSort())
            .likeIfText(SysDictData::getDictLabel, bo.getDictLabel())
            .eqIfText(SysDictData::getDictType, bo.getDictType())
            .orderByAsc(SysDictData::getDictSort, SysDictData::getDictCode)
            .build();
    }

    @Override
    public String selectDictLabel(String dictType, String dictValue) {
        return dictDataMapper.lambda()
            .select(SysDictData::getDictLabel)
            .eq(SysDictData::getDictType, dictType)
            .eq(SysDictData::getDictValue, dictValue)
            .one()
            .getDictLabel();
    }

    @Override
    public SysDictDataVo selectDictDataById(Long dictCode) {
        return dictDataMapper.selectVoById(dictCode);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteDictDataByIds(Collection<Long> dictCodes) {
        List<SysDictData> list = dictDataMapper.selectByIds(dictCodes);
        if (dictDataMapper.deleteByIds(dictCodes) != dictCodes.size()) {
            throw new ServiceException("所选数据已变更，请刷新后重试");
        }
        list.forEach(x -> CacheUtils.evict(CacheNames.SYS_DICT, x.getDictType()));
    }

    @CachePut(cacheNames = CacheNames.SYS_DICT, key = "#bo.dictType")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<SysDictDataVo> insertDictData(SysDictDataBo bo) {
        validateDictData(bo, "新增");
        SysDictData data = MapstructUtils.convert(bo, SysDictData.class);
        int row = dictDataMapper.insert(data);
        if (row > 0) {
            return dictDataMapper.selectDictDataByType(data.getDictType());
        }
        throw new ServiceException("操作失败");
    }

    @CachePut(cacheNames = CacheNames.SYS_DICT, key = "#bo.dictType")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<SysDictDataVo> updateDictData(SysDictDataBo bo) {
        validateDictData(bo, "修改");
        SysDictData data = MapstructUtils.convert(bo, SysDictData.class);
        SysDictData old = dictDataMapper.selectById(data.getDictCode());
        if (old == null) {
            throw new ServiceException("字典数据不存在");
        }
        if (!old.getDictType().equals(data.getDictType())) {
            CacheUtils.evict(CacheNames.SYS_DICT, old.getDictType());
        }
        int row = dictDataMapper.updateById(data);
        if (row > 0) {
            return dictDataMapper.selectDictDataByType(data.getDictType());
        }
        throw new ServiceException("操作失败");
    }

    private boolean checkDictDataUnique(SysDictDataBo dict) {
        boolean exist = dictDataMapper.lambda()
            .eq(SysDictData::getDictType, dict.getDictType())
            .eq(SysDictData::getDictValue, dict.getDictValue())
            .neIfPresent(SysDictData::getDictCode, dict.getDictCode())
            .exists();
        return !exist;
    }

    private void validateDictData(SysDictDataBo dict, String operation) {
        if (!checkDictDataUnique(dict)) {
            throw new ServiceException(operation + "字典数据'" + dict.getDictValue() + "'失败，字典键值已存在");
        }
    }
}
