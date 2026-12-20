package com.marvel.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.marvel.auth.api.dto.UserOnlineDTO;
import com.marvel.auth.service.SessionService;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.domain.R;
import com.marvel.common.log.annotation.Log;
import com.marvel.common.log.enums.BusinessType;
import com.marvel.common.redis.annotation.RepeatSubmit;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 在线用户监控
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/online")
public class OnlineUserController {

    private final SessionService sessionService;

    /**
     * 获取在线用户监控列表，并按 IP 或用户名条件过滤当前有效会话。
     *
     * @param ipaddr   IP地址
     * @param userName 用户名
     * @return 在线用户分页数据
     */
    @SaCheckPermission("monitor:online:list")
    @GetMapping("/list")
    public R<PageResult<UserOnlineDTO>> list(String ipaddr, String userName) {
        return R.ok(PageResult.build(sessionService.listOnlineUsers(ipaddr, userName)));
    }

    /**
     * 按 token 强制用户下线，适用于管理员踢除异常会话。
     *
     * @param tokenId token值
     * @return 操作结果
     */
    @SaCheckPermission("monitor:online:forceLogout")
    @Log(title = "在线用户", businessType = BusinessType.FORCE, isSaveRequestData = false)
    @RepeatSubmit()
    @DeleteMapping("/{tokenId}")
    public R<Void> forceLogout(@PathVariable String tokenId) {
        sessionService.forceLogout(tokenId);
        return R.ok();
    }

    /**
     * 获取当前登录用户的在线设备列表，仅返回当前账号仍有效的 token 会话。
     *
     * @return 当前用户在线设备列表
     */
    @GetMapping()
    public R<PageResult<UserOnlineDTO>> getInfo() {
        return R.ok(PageResult.build(sessionService.listMyDevices()));
    }

    /**
     * 强退当前账号下指定在线设备，避免误踢其他账号的会话。
     *
     * @param tokenId token值
     * @return 操作结果
     */
    @Log(title = "在线设备", businessType = BusinessType.FORCE, isSaveRequestData = false)
    @RepeatSubmit()
    @DeleteMapping("/myself/{tokenId}")
    public R<Void> remove(@PathVariable("tokenId") String tokenId) {
        sessionService.removeMyDevice(tokenId);
        return R.ok();
    }

}
