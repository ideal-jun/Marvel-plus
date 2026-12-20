package com.marvel.system.service.impl;

import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.json.utils.JsonUtils;
import com.marvel.system.domain.SysUserPreference;
import com.marvel.system.domain.vo.RouterVo;
import com.marvel.system.mapper.SysUserPreferenceMapper;
import com.marvel.system.service.SysMenuService;
import com.marvel.system.service.SysUserPreferenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SysUserPreferenceServiceImpl implements SysUserPreferenceService {

    private static final String SHORTCUTS = "home.shortcuts";
    private final SysUserPreferenceMapper preferenceMapper;
    private final SysMenuService menuService;

    @Override
    public List<String> getShortcuts(Long userId) {
        String value = preferenceMapper.findValue(userId, SHORTCUTS);
        return value == null ? null : JsonUtils.parseArray(value, String.class);
    }

    @Override
    public void saveShortcuts(Long userId, List<String> keys) {
        if (keys.size() > 9 || new HashSet<>(keys).size() != keys.size()) {
            throw new ServiceException("快捷入口最多选择 9 个，且不能重复");
        }
        if (!keys.isEmpty()) {
            Set<String> allowed = new HashSet<>();
            allowed.add("user-center");
            collectPages(menuService.buildMenus(menuService.selectMenuTreeByUserId(userId)), allowed);
            if (!allowed.containsAll(keys)) {
                throw new ServiceException("快捷入口包含不可用的菜单，请刷新后重新选择");
            }
        }
        SysUserPreference preference = new SysUserPreference(userId, SHORTCUTS, JsonUtils.toJsonString(keys));
        if (preferenceMapper.update(preference) == 0) {
            try {
                preferenceMapper.insert(preference);
            } catch (DuplicateKeyException e) {
                // 其他设备同时首次保存时，沿用同一条偏好记录。
                preferenceMapper.update(preference);
            }
        }
    }

    private void collectPages(List<RouterVo> routes, Set<String> allowed) {
        for (RouterVo route : routes) {
            if (Boolean.TRUE.equals(route.getHidden())) {
                continue;
            }
            if (route.getChildren() != null && !route.getChildren().isEmpty()) {
                collectPages(route.getChildren(), allowed);
            } else if (!"Layout".equals(route.getComponent()) && !"ParentView".equals(route.getComponent())) {
                allowed.add("menu:" + route.getName());
            }
        }
    }

    @Override
    public void resetShortcuts(Long userId) {
        preferenceMapper.remove(userId, SHORTCUTS);
    }
}
