package com.marvel.system.service;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.system.domain.vo.RouterVo;
import com.marvel.system.mapper.SysUserPreferenceMapper;
import com.marvel.system.service.impl.SysUserPreferenceServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SysUserPreferenceServiceTest {
    private final SysUserPreferenceMapper mapper = mock(SysUserPreferenceMapper.class);
    private final SysMenuService menus = mock(SysMenuService.class);
    private final SysUserPreferenceService service = new SysUserPreferenceServiceImpl(mapper, menus);

    @Test
    void defaultAndResetAreScopedToTheCurrentAccount() {
        assertNull(service.getShortcuts(42L));
        verify(mapper).findValue(42L, "home.shortcuts");
        service.resetShortcuts(42L);
        verify(mapper).remove(42L, "home.shortcuts");
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void rejectsDuplicatesAndExcessBeforeMenuLookup() {
        assertThrows(ServiceException.class, () -> service.saveShortcuts(42L, List.of("user-center", "user-center")));
        var keys = IntStream.range(0, 10).mapToObj(i -> "menu:" + i).toList();
        assertThrows(ServiceException.class, () -> service.saveShortcuts(42L, keys));
        verifyNoInteractions(mapper, menus);
    }

    @Test
    void rejectsHiddenSubtreesDirectoriesAndUnknownPages() {
        RouterVo child = new RouterVo();
        child.setName("child");
        RouterVo folder = new RouterVo();
        folder.setName("folder");
        folder.setChildren(List.of(child));
        when(menus.buildMenus(anyList())).thenReturn(List.of(folder));
        assertThrows(ServiceException.class, () -> service.saveShortcuts(42L, List.of("menu:folder")));
        assertThrows(ServiceException.class, () -> service.saveShortcuts(42L, List.of("menu:unknown")));
        folder.setHidden(true);
        assertThrows(ServiceException.class, () -> service.saveShortcuts(42L, List.of("menu:child")));
        verifyNoInteractions(mapper);
    }
}
