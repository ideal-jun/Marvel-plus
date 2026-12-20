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
        Collection<String> keys = RedisUtils.keys(CacheNames.ONLINE_TOKEN_KEY + "*");
        return activeDevices(new ArrayList<>(new LinkedHashSet<>(keys)), ipaddr, userName);
    }

    @Override
    public List<UserOnlineDTO> listMyDevices() {
        return activeDevices(myTokens().stream().map(token -> CacheNames.ONLINE_TOKEN_KEY + token).toList(), null, null);
    }

    private List<String> myTokens() {
        return StpUtil.getTokenValueListByLoginId(StpUtil.getLoginIdAsString());
    }

    private List<UserOnlineDTO> activeDevices(List<String> keys, String ipaddr, String userName) {
        List<UserOnlineDTO> devices = new ArrayList<>();
        for (int start = 0; start < keys.size(); start += 100) {
            var group = keys.subList(start, Math.min(start + 100, keys.size()));
            Map<String, UserOnlineDTO> batch = RedisUtils.getClient().getBuckets().get(group.toArray(String[]::new));
            for (UserOnlineDTO device : batch.values()) {
                if (device == null || StringUtils.isBlank(device.getTokenId())
                    || (StringUtils.isNotEmpty(ipaddr) && !ipaddr.equals(device.getIpaddr()))
                    || (StringUtils.isNotEmpty(userName) && !userName.equals(device.getUserName()))) {
                    continue;
                }
                if (StpUtil.stpLogic.getTokenActiveTimeoutByToken(device.getTokenId()) >= -1) {
                    devices.add(device);
                }
            }
        }
        devices.sort(Comparator.comparing(UserOnlineDTO::getLoginTime, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(UserOnlineDTO::getTokenId));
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
