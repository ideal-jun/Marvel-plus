package com.marvel.auth.service.impl;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import com.marvel.auth.api.dto.UserOnlineDTO;
import com.marvel.auth.service.SessionService;
import com.marvel.common.core.constant.CacheNames;
import com.marvel.common.core.enums.UserType;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.common.redis.utils.RedisUtils;
import com.marvel.common.security.model.LoginUser;
import com.marvel.common.security.utils.LoginHelper;
import java.util.*;
import org.springframework.stereotype.Service;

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
        List<UserOnlineDTO> devices = new ArrayList<>();
        for (int start = 0; start < tokens.size(); start += 100) {
            var group = tokens.subList(start, Math.min(start + 100, tokens.size()));
            String[] keys = group.stream().map(t -> CacheNames.ONLINE_TOKEN_KEY + t).toArray(String[]::new);
            Map<String, UserOnlineDTO> batch = RedisUtils.getClient().getBuckets().get(keys);
            for (String token : group) {
                UserOnlineDTO device = batch.get(CacheNames.ONLINE_TOKEN_KEY + token);
                if (device != null && StpUtil.stpLogic.getTokenActiveTimeoutByToken(token) >= -1) {
                    devices.add(device);
                }
            }
        }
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
    public void logoutByUsers(Collection<Long> userIds, long cutoff) {
        for (Long id : new LinkedHashSet<>(userIds)) {
            for (UserType type : UserType.values()) {
                for (String separator : List.of(LoginUser.LOGIN_ID_SEPARATOR, ":")) {
                    String loginId = type.getUserType() + separator + id;
                    for (String token : StpUtil.getTokenValueListByLoginId(loginId)) {
                        try {
                            LoginUser user = LoginHelper.getLoginUser(token);
                            if (user != null && id.equals(user.getUserId())
                                && (user.getLoginTime() == null || user.getLoginTime() <= cutoff)) {
                                StpUtil.logoutByTokenValue(token);
                            }
                        } catch (NotLoginException ignored) {
                            // 设备已经下线
                        }
                    }
                }
            }
        }
    }
}
