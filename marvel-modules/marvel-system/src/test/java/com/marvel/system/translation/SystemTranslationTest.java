package com.marvel.system.translation;

import com.marvel.common.core.service.DictService;
import com.marvel.system.api.dto.UserDTO;
import com.marvel.system.service.SysDeptService;
import com.marvel.system.service.SysUserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("内置翻译实现单元测试")
class SystemTranslationTest {

    @Test
    @DisplayName("翻译部门名称")
    void shouldTranslateDepartmentNames() {
        SysDeptService service = mock(SysDeptService.class);
        when(service.selectDeptNameByIds("1")).thenReturn("研发部");
        when(service.selectDeptNameByIds("1,2")).thenReturn("研发部,财务部");
        when(service.selectDeptNamesByIds(Set.of(1L, 2L))).thenReturn(Map.of(1L, "研发部", 2L, "财务部"));
        DeptNameTranslationImpl translation = new DeptNameTranslationImpl(service);

        assertEquals("研发部", translation.translation(1L, null));
        assertEquals("研发部,财务部", translation.translation("1,2", null));
        assertNull(translation.translation(1, null));
        assertEquals(Map.of(1L, "研发部", "2,1", "财务部,研发部"),
            translation.translationBatch(new LinkedHashSet<>(List.of(1L, "2,1")), null));
    }

    @Test
    @DisplayName("批量翻译用户昵称")
    void shouldTranslateNicknamesInBatch() {
        SysUserService service = mock(SysUserService.class);
        when(service.selectNicknameById(1L)).thenReturn("管理员");
        when(service.selectNicknameByIds("2,1")).thenReturn("访客,管理员");
        when(service.selectUserNicksByIds(Set.of(1L, 2L))).thenReturn(Map.of(1L, "管理员", 2L, "访客"));
        NicknameTranslationImpl translation = new NicknameTranslationImpl(service);

        assertEquals("管理员", translation.translation(1L, null));
        assertEquals("访客,管理员", translation.translation("2,1", null));
        assertNull(translation.translation(1, null));
        assertEquals(Map.of("2,1", "访客,管理员", 1L, "管理员"),
            translation.translationBatch(new LinkedHashSet<>(List.of("2,1", 1L)), null));
    }

    @Test
    @DisplayName("批量翻译用户名")
    void shouldTranslateUserNamesFromDtoList() {
        SysUserService service = mock(SysUserService.class);
        when(service.selectUserNameById(1L)).thenReturn("admin");
        when(service.selectListByIds(Set.of(1L, 2L, 3L))).thenReturn(List.of(
            user(1L, "admin"), user(2L, "guest")));
        UserNameTranslationImpl translation = new UserNameTranslationImpl(service);

        assertEquals("admin", translation.translation("1", null));
        assertEquals(Map.of("1,3,2", "admin,guest", 2L, "guest"),
            translation.translationBatch(new LinkedHashSet<>(List.of("1,3,2", 2L)), null));
        assertEquals(Map.of(), translation.translationBatch(Set.of(), null));
        verify(service).selectListByIds(Set.of(1L, 2L, 3L));
    }

    @Test
    @DisplayName("批量翻译字典标签")
    void shouldTranslateDictionaryLabelsInBatch() {
        DictService service = mock(DictService.class);
        when(service.getDictLabel("status", "1")).thenReturn("启用");
        when(service.getAllDictByDictType("status")).thenReturn(Map.of("0", "停用", "1", "启用"));
        DictTypeTranslationImpl translation = new DictTypeTranslationImpl(service);

        assertEquals("启用", translation.translation("1", "status"));
        assertNull(translation.translation(1L, "status"));
        assertNull(translation.translation("1", " "));
        assertEquals(Map.of("1, ,0", "启用,停用", "0", "停用"),
            translation.translationBatch(new LinkedHashSet<>(List.of("1, ,0", "0")), "status"));
        assertEquals(Map.of(), translation.translationBatch(Set.of("1"), " "));
    }

    private static UserDTO user(Long id, String userName) {
        UserDTO user = new UserDTO();
        user.setUserId(id);
        user.setUserName(userName);
        return user;
    }
}
