package com.marvel.system.listener;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.TreeNode;
import com.marvel.common.excel.utils.ExcelBuilder;
import com.marvel.system.domain.bo.SysDeptBo;
import com.marvel.system.service.SysDeptService;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.metadata.GlobalConfiguration;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class DeptExcelConverterTest {

    @Test
    @DisplayName("同一工作簿多行复用部门映射，不同工作簿重新查询可见部门")
    void shouldIsolateWorkbooks() throws IOException {
        SysDeptService service = mock(SysDeptService.class);
        try (var spring = mockStatic(SpringUtils.class)) {
            spring.when(() -> SpringUtils.getBean(SysDeptService.class)).thenReturn(service);
            when(service.selectDeptTreeList(any(SysDeptBo.class)))
                .thenReturn(List.of(new TreeNode<Long>().setId(1L).setName("甲部")))
                .thenReturn(List.of(new TreeNode<Long>().setId(1L).setName("乙部")));
            assertExport("甲部");
            assertExport("乙部");
            verify(service, times(2)).selectDeptTreeList(any(SysDeptBo.class));
        }
    }

    private void assertExport(String expected) throws IOException {
        Row row = new Row();
        row.setDeptId(1L);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ExcelBuilder.of(List.of(row, row), Row.class).toStream(out);
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(expected, sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals(expected, sheet.getRow(2).getCell(0).getStringCellValue());
        }
    }

    @Test
    @DisplayName("导入按完整路径查找，后续工作簿不能使用上次可见的部门")
    void shouldRespectVisiblePaths() {
        SysDeptService service = mock(SysDeptService.class);
        var root = new TreeNode<Long>().setId(1L).setName("总部")
            .setChildren(List.of(new TreeNode<Long>().setId(2L).setName("研发")));
        try (var spring = mockStatic(SpringUtils.class)) {
            spring.when(() -> SpringUtils.getBean(SysDeptService.class)).thenReturn(service);
            when(service.selectDeptTreeList(any(SysDeptBo.class))).thenReturn(List.of(root)).thenReturn(List.of());
            var converter = new DeptExcelConverter();
            var cell = new ReadCellData<>("总部/研发");
            var config = new GlobalConfiguration();
            assertEquals(2L, converter.convertToJavaData(cell, null, config));
            assertEquals("总部/研发", converter.convertToExcelData(2L, null, config).getStringValue());
            assertThrows(ServiceException.class, () -> converter.convertToJavaData(cell, null, new GlobalConfiguration()));
        }
    }

    @Data
    public static class Row {
        @ExcelProperty(value = "部门", converter = DeptExcelConverter.class)
        private Long deptId;
    }
}
