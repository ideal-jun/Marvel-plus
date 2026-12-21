package com.marvel.system.listener;

import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.TreeBuildUtils;
import com.marvel.common.core.utils.TreeNode;
import com.marvel.common.excel.core.ExcelOptionsProvider;
import com.marvel.system.domain.bo.SysDeptBo;
import com.marvel.system.service.SysDeptService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Excel 部门下拉选项数据源
 *
 * @author AprilWind
 */
@Component
@RequiredArgsConstructor
public class DeptExcelOptions implements ExcelOptionsProvider {

    /**
     * 获取下拉选项数据
     *
     * @return 下拉选项列表
     */
    @Override
    public Set<String> getOptions() {
        SysDeptService deptService = SpringUtils.getBean(SysDeptService.class);
        List<TreeNode<Long>> trees = deptService.selectDeptTreeList(new SysDeptBo());
        return TreeBuildUtils.buildTreeNodeMap(trees, "/", TreeNode::getName).keySet();
    }

}
