package com.marvel.system.listener;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.core.utils.TreeBuildUtils;
import com.marvel.common.core.utils.TreeNode;
import com.marvel.system.domain.bo.SysDeptBo;
import com.marvel.system.service.SysDeptService;
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;

import java.util.HashMap;
import java.util.Map;

/**
 * Excel 部门转换处理
 *
 * @author AprilWind
 */
public class DeptExcelConverter implements Converter<Long> {

    /**
     * Fesod 在同一个工作簿内共享配置。弱键按实例身份匹配，即使配置内容相同，
     * 不同工作簿也会按当前数据权限重新加载部门，工作簿释放后缓存可回收。
     */
    private static final Cache<GlobalConfiguration, DeptMaps> DEPT_CACHE = Caffeine.newBuilder()
        .weakKeys()
        .build();

    private DeptMaps getDeptMaps(GlobalConfiguration configuration) {
        if (configuration == null) return loadDeptMaps();
        return DEPT_CACHE.get(configuration, ignored -> loadDeptMaps());
    }

    /** 仅查询一次可见部门，同时构建导入和导出所需的双向索引。 */
    private DeptMaps loadDeptMaps() {
        SysDeptService deptService = SpringUtils.getBean(SysDeptService.class);
        Map<String, TreeNode<Long>> deptPathToTreeMap = buildDeptPathMap(deptService);
        Map<Long, String> idToName = new HashMap<>();
        Map<String, Long> nameToId = new HashMap<>();
        deptPathToTreeMap.forEach((name, treeNode) -> {
            Long deptId = treeNode.getId();
            idToName.put(deptId, name);
            nameToId.put(name, deptId);
        });
        return new DeptMaps(idToName, nameToId);
    }

    /**
     * 构建部门路径 → 树节点映射，供 Converter 和 Options 共用
     */
    private Map<String, TreeNode<Long>> buildDeptPathMap(SysDeptService deptService) {
        return TreeBuildUtils.buildTreeNodeMap(
            deptService.selectDeptTreeList(new SysDeptBo()),
            "/",
            TreeNode::getName
        );
    }

    /**
     * 指定 Java 类型：Long（部门ID）
     */
    @Override
    public Class<?> supportJavaTypeKey() {
        return Long.class;
    }

    /**
     * 指定 Excel 类型：字符串
     */
    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    /**
     * 【导入】Excel 填写的部门完整路径 → 转为 ID
     */
    @Override
    public Long convertToJavaData(ReadCellData<?> cellData, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        String deptName = cellData.getStringValue();
        if (StringUtils.isBlank(deptName)) {
            return null;
        }
        Long deptId = getDeptMaps(globalConfiguration).nameToId().get(deptName);
        if (deptId == null) {
            throw new ServiceException("部门不存在：" + deptName);
        }
        return deptId;
    }

    /**
     * 【导出】部门 ID → 转为 Excel 显示的完整路径名称
     */
    @Override
    public WriteCellData<?> convertToExcelData(Long value, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        if (value == null) {
            return new WriteCellData<>("");
        }
        String deptName = getDeptMaps(globalConfiguration).idToName().getOrDefault(value, "");
        return new WriteCellData<>(deptName);
    }

    /**
     * 部门导入导出映射缓存。
     *
     * @param idToName 部门 ID 到部门名称的映射
     * @param nameToId 部门名称到部门 ID 的映射
     */
    private record DeptMaps(Map<Long, String> idToName, Map<String, Long> nameToId) {
    }

}
