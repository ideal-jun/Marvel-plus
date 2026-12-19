package com.marvel.auth.service.impl;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import com.marvel.auth.api.dto.UserOnlineDTO;
import com.marvel.auth.service.SessionService;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.core.utils.ThreadUtils;
import com.marvel.common.redis.utils.RedisUtils;
import com.marvel.common.security.model.LoginUser;
import com.marvel.common.security.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

@Service
public class SessionServiceImpl implements SessionService {

    @Override
    public void unlock(String username) {
        RedisUtils.deleteObject(CacheNames.PWD_ERR_CNT_KEY + username);
    }

    @Override
    public List<UserOnlineDTO> listOnlineUsers(String ipaddr, String userName) {
        List<String> tokens = RedisUtils.keys(CacheNames.ONLINE_TOKEN_KEY + "*").stream()
            .map(key -> StringUtils.substringAfterLast(key, StringUtils.COLON))
            .toList();
        return activeDevices(tokens).stream()
            .filter(user -> StringUtils.isEmpty(ipaddr) || ipaddr.equals(user.getIpaddr()))
            .filter(user -> StringUtils.isEmpty(userName) || userName.equals(user.getUserName()))
            .toList();
    }

    @Override
    public List<UserOnlineDTO> listMyDevices() {
        return activeDevices(myTokens());
    }

    private List<String> myTokens() {
        return StpUtil.getTokenValueListByLoginId(StpUtil.getLoginIdAsString());
    }

    private List<UserOnlineDTO> activeDevices(List<String> tokens) {
        List<Supplier<UserOnlineDTO>> queries = tokens.stream().<Supplier<UserOnlineDTO>>map(token -> () -> {
            if (StpUtil.stpLogic.getTokenActiveTimeoutByToken(token) < -1) {
                return null;
            }
            return RedisUtils.getCacheObject(CacheNames.ONLINE_TOKEN_KEY + token);
        }).toList();
        List<UserOnlineDTO> devices = new ArrayList<>(ThreadUtils.virtualSubmitAll(queries));
        devices.removeIf(Objects::isNull);
        Collections.reverse(devices);
        return devices;
    }

    @Override
    public void forceLogout(String tokenId) {
        try {
            StpUtil.kickoutByTokenValue(tokenId);
        } catch (NotLoginException ignored) {
            // 设备已下线
        }
    }

    @Override
    public void removeMyDevice(String tokenId) {
        if (myTokens().contains(tokenId)) {
            forceLogout(tokenId);
        }
    }

    @Override
    public void logoutByRole(Long roleId) {
        logoutMatching(user -> user.getRoles() != null &&
            user.getRoles().stream().anyMatch(role -> roleId.equals(role.getRoleId())));
    }

    @Override
    public void logoutByUsers(Collection<Long> userIds) {
        Set<Long> ids = new HashSet<>(userIds);
        logoutMatching(user -> ids.contains(user.getUserId()));
    }

    private void logoutMatching(Predicate<LoginUser> matches) {
        List<String> keys = StpUtil.searchTokenValue("", 0, -1, false);
        keys.parallelStream().forEach(key -> {
            String token = StringUtils.substringAfterLast(key, StringUtils.COLON);
            if (StpUtil.stpLogic.getTokenActiveTimeoutByToken(token) < -1) {
                return;
            }
            try {
                LoginUser user = LoginHelper.getLoginUser(token);
                if (user != null && matches.test(user)) {
                    StpUtil.logoutByTokenValue(token);
                }
            } catch (NotLoginException ignored) {
                // 扫描期间会话已失效
            }
        });
    }
}
