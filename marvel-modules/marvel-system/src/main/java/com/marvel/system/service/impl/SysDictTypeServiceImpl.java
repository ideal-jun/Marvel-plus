package com.marvel.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.domain.dto.DictDataDTO;
import com.marvel.common.core.domain.dto.DictTypeDTO;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.MapstructUtils;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.StreamUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.mybatis.core.query.QueryBuilder;
import com.marvel.common.redis.utils.CacheUtils;
import com.marvel.system.domain.SysDictData;
import com.marvel.system.domain.SysDictType;
import com.marvel.system.domain.bo.SysDictTypeBo;
import com.marvel.system.domain.vo.SysDictDataVo;
import com.marvel.system.domain.vo.SysDictTypeVo;
import com.marvel.system.mapper.SysDictDataMapper;
import com.marvel.system.mapper.SysDictTypeMapper;
import com.marvel.system.service.SysDictTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 字典 业务层处理
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysDictTypeServiceImpl implements SysDictTypeService {

    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;

    @Override
    public PageResult<SysDictTypeVo> selectPageDictTypeList(SysDictTypeBo dictType, PageQuery pageQuery) {
        LambdaQueryWrapper<SysDictType> lqw = buildQueryWrapper(dictType);
        Page<SysDictTypeVo> page = dictTypeMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public List<SysDictTypeVo> selectDictTypeList(SysDictTypeBo dictType) {
        LambdaQueryWrapper<SysDictType> lqw = buildQueryWrapper(dictType);
        return dictTypeMapper.selectVoList(lqw);
    }

    /**
     * 构造字典类型列表查询条件。
     *
     * @param bo 字典类型筛选条件
     * @return 包含名称、类型与创建时间区间的查询包装器
     */
    private LambdaQueryWrapper<SysDictType> buildQueryWrapper(SysDictTypeBo bo) {
        return QueryBuilder.lambda(SysDictType.class)
            .likeIfText(SysDictType::getDictName, bo.getDictName())
            .likeIfText(SysDictType::getDictType, bo.getDictType())
            .orderByAsc(SysDictType::getDictId)
            .build();
    }

    @Override
    public List<SysDictTypeVo> selectDictTypeAll() {
        return dictTypeMapper.selectVoList();
    }

    @Cacheable(cacheNames = CacheNames.SYS_DICT, key = "#dictType")
    @Override
    public List<SysDictDataVo> selectDictDataByType(String dictType) {
        List<SysDictDataVo> dictDatas = dictDataMapper.selectDictDataByType(dictType);
        return CollUtil.isNotEmpty(dictDatas) ? dictDatas : Collections.emptyList();
    }

    @Override
    public SysDictTypeVo selectDictTypeById(Long dictId) {
        return dictTypeMapper.selectVoById(dictId);
    }

    @Cacheable(cacheNames = CacheNames.SYS_DICT_TYPE, key = "#dictType")
    @Override
    public SysDictTypeVo selectDictTypeByType(String dictType) {
        return dictTypeMapper.lambda().eq(SysDictType::getDictType, dictType).voOne();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteDictTypeByIds(Collection<Long> dictIds) {
        List<SysDictType> list = dictTypeMapper.selectByIds(dictIds);
        list.forEach(x -> {
            boolean assigned = dictDataMapper.lambda().eq(SysDictData::getDictType, x.getDictType()).exists();
            if (assigned) {
                throw new ServiceException("{}已分配,不能删除", x.getDictName());
            }
        });
        if (dictTypeMapper.deleteByIds(dictIds) != dictIds.size()) {
            throw new ServiceException("所选数据已变更，请刷新后重试");
        }
        list.forEach(x -> {
            CacheUtils.evict(CacheNames.SYS_DICT, x.getDictType());
            CacheUtils.evict(CacheNames.SYS_DICT_TYPE, x.getDictType());
        });
    }

    @Override
    public void resetDictCache() {
        CacheUtils.clear(CacheNames.SYS_DICT);
        CacheUtils.clear(CacheNames.SYS_DICT_TYPE);
    }

    @CachePut(cacheNames = CacheNames.SYS_DICT, key = "#bo.dictType")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<SysDictDataVo> insertDictType(SysDictTypeBo bo) {
        validateDictType(bo, "新增");
        SysDictType dict = MapstructUtils.convert(bo, SysDictType.class);
        int row = dictTypeMapper.insert(dict);
        if (row > 0) {
            // 新增 type 下无 data 数据 返回空防止缓存穿透
            return new ArrayList<>();
        }
        throw new ServiceException("操作失败");
    }

    @CachePut(cacheNames = CacheNames.SYS_DICT, key = "#bo.dictType")
    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<SysDictDataVo> updateDictType(SysDictTypeBo bo) {
        validateDictType(bo, "修改");
        SysDictType dict = MapstructUtils.convert(bo, SysDictType.class);
        SysDictType oldDict = dictTypeMapper.selectById(dict.getDictId());
        if (oldDict == null) {
            throw new ServiceException("字典类型不存在");
        }
        dictDataMapper.lambda()
            .set(SysDictData::getDictType, dict.getDictType())
            .eq(SysDictData::getDictType, oldDict.getDictType())
            .update();
        int row = dictTypeMapper.updateById(dict);
        if (row > 0) {
            CacheUtils.evict(CacheNames.SYS_DICT, oldDict.getDictType());
            CacheUtils.evict(CacheNames.SYS_DICT_TYPE, oldDict.getDictType());
            return dictDataMapper.selectDictDataByType(dict.getDictType());
        }
        throw new ServiceException("操作失败");
    }

    private boolean checkDictTypeUnique(SysDictTypeBo dictType) {
        boolean exist = dictTypeMapper.lambda()
            .eq(SysDictType::getDictType, dictType.getDictType())
            .neIfPresent(SysDictType::getDictId, dictType.getDictId())
            .exists();
        return !exist;
    }

    /**
     * 根据字典类型和字典值获取字典标签
     *
     * @param dictType  字典类型
     * @param dictValue 字典值
     * @param separator 分隔符
     * @return 转换后的字典标签，支持按分隔符批量转换
     */
    @Override
    public String getDictLabel(String dictType, String dictValue, String separator) {
        List<SysDictDataVo> datas = SpringUtils.getAopProxy(this).selectDictDataByType(dictType);
        if (CollUtil.isEmpty(datas)) {
            return StringUtils.EMPTY;
        }
        Map<String, String> map = StreamUtils.toMap(datas, SysDictDataVo::getDictValue, SysDictDataVo::getDictLabel);
        if (StringUtils.containsAny(dictValue, separator)) {
            return Arrays.stream(dictValue.split(separator))
                .map(v -> map.getOrDefault(v, StringUtils.EMPTY))
                .collect(Collectors.joining(separator));
        } else {
            return map.getOrDefault(dictValue, StringUtils.EMPTY);
        }
    }

    /**
     * 根据字典类型和字典标签获取字典值
     *
     * @param dictType  字典类型
     * @param dictLabel 字典标签
     * @param separator 分隔符
     * @return 转换后的字典值，支持按分隔符批量转换
     */
    @Override
    public String getDictValue(String dictType, String dictLabel, String separator) {
        List<SysDictDataVo> datas = SpringUtils.getAopProxy(this).selectDictDataByType(dictType);
        if (CollUtil.isEmpty(datas)) {
            return StringUtils.EMPTY;
        }
        Map<String, String> map = StreamUtils.toMap(datas, SysDictDataVo::getDictLabel, SysDictDataVo::getDictValue);
        if (StringUtils.containsAny(dictLabel, separator)) {
            return Arrays.stream(dictLabel.split(separator))
                .map(l -> map.getOrDefault(l, StringUtils.EMPTY))
                .collect(Collectors.joining(separator));
        } else {
            return map.getOrDefault(dictLabel, StringUtils.EMPTY);
        }
    }

    /**
     * 获取字典下所有的字典值与标签
     *
     * @param dictType 字典类型
     * @return dictValue为key，dictLabel为值组成的Map
     */
    @Override
    public Map<String, String> getAllDictByDictType(String dictType) {
        List<SysDictDataVo> list = SpringUtils.getAopProxy(this).selectDictDataByType(dictType);
        if (CollUtil.isEmpty(list)) {
            return new HashMap<>();
        }
        // 保证顺序
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        for (SysDictDataVo vo : list) {
            map.put(vo.getDictValue(), vo.getDictLabel());
        }
        return map;
    }

    /**
     * 根据字典类型查询详细信息
     *
     * @param dictType 字典类型
     * @return 字典类型详细信息
     */
    @Override
    public DictTypeDTO getDictType(String dictType) {
        SysDictTypeVo vo = SpringUtils.getAopProxy(this).selectDictTypeByType(dictType);
        if (ObjectUtil.isNull(vo)) {
            return null;
        }
        return BeanUtil.toBean(vo, DictTypeDTO.class);
    }

    /**
     * 根据字典类型查询字典数据列表
     *
     * @param dictType 字典类型
     * @return 字典数据列表
     */
    @Override
    public List<DictDataDTO> getDictData(String dictType) {
        List<SysDictDataVo> list = SpringUtils.getAopProxy(this).selectDictDataByType(dictType);
        if (CollUtil.isEmpty(list)) {
            return new ArrayList<>();
        }
        return BeanUtil.copyToList(list, DictDataDTO.class);
    }

    private void validateDictType(SysDictTypeBo dict, String operation) {
        if (!checkDictTypeUnique(dict)) {
            throw new ServiceException(operation + "字典'" + dict.getDictName() + "'失败，字典类型已存在");
        }
    }
}
