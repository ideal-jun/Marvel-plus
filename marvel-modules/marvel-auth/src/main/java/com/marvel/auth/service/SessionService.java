package com.marvel.auth.service;

import com.marvel.auth.api.SessionApi;
import com.marvel.auth.api.dto.UserOnlineDTO;

import java.util.Collection;
import java.util.List;

public interface SessionService extends SessionApi {

    List<UserOnlineDTO> listOnlineUsers(String ipaddr, String userName);

    List<UserOnlineDTO> listMyDevices();

    void forceLogout(String tokenId);

    void removeMyDevice(String tokenId);

    void logoutByRole(Long roleId);

    void logoutByUsers(Collection<Long> userIds);
}
