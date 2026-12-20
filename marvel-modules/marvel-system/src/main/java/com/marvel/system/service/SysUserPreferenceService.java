package com.marvel.system.service;

import java.util.List;

public interface SysUserPreferenceService {

    /** null 表示使用默认入口，空列表表示用户主动清空。 */
    List<String> getShortcuts(Long userId);

    void saveShortcuts(Long userId, List<String> keys);

    void resetShortcuts(Long userId);
}
