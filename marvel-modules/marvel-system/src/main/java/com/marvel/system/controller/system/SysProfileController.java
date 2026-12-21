package com.marvel.system.controller.system;

import com.marvel.common.core.domain.R;
import com.marvel.common.core.utils.BeanCopies;
import com.marvel.common.encrypt.annotation.ApiEncrypt;
import com.marvel.common.log.annotation.Log;
import com.marvel.common.log.enums.BusinessType;
import com.marvel.common.redis.annotation.RepeatSubmit;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.common.web.core.BaseController;
import com.marvel.system.domain.bo.SysUserBo;
import com.marvel.system.domain.bo.SysUserProfileBo;
import com.marvel.system.domain.vo.ProfileUserVo;
import com.marvel.system.domain.vo.SysUserVo;
import com.marvel.system.service.SysUserPreferenceService;
import com.marvel.system.service.SysUserService;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 个人信息 业务处理
 *
 * @author Lion Li
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/user/profile")
public class SysProfileController extends BaseController {

    private final SysUserService userService;
    private final SysUserPreferenceService preferenceService;

    /** 当前账号首页快捷入口，未配置时返回 null。 */
    @GetMapping("/shortcuts")
    public R<List<String>> shortcuts() {
        return R.ok(preferenceService.getShortcuts(LoginHelper.getUserId()));
    }

    @PutMapping("/shortcuts")
    public R<Void> saveShortcuts(@RequestBody List<String> keys) {
        preferenceService.saveShortcuts(LoginHelper.getUserId(), keys);
        return R.ok();
    }

    @DeleteMapping("/shortcuts")
    public R<Void> resetShortcuts() {
        preferenceService.resetShortcuts(LoginHelper.getUserId());
        return R.ok();
    }

    /**
     * 获取当前登录用户的个人中心信息。
     *
     * @return 用户信息、角色组和岗位组
     */
    @GetMapping
    public R<ProfileVo> profile() {
        SysUserVo user = userService.selectUserById(LoginHelper.getUserId());
        String roleGroup = userService.selectUserRoleGroup(user.getUserId());
        String postGroup = userService.selectUserPostGroup(user.getUserId());
        // 单独做一个vo专门给个人中心用 避免数据被脱敏
        ProfileUserVo profileUser = BeanCopies.copy(user, ProfileUserVo.class);
        ProfileVo profileVo = new ProfileVo(profileUser, roleGroup, postGroup);
        return R.ok(profileVo);
    }

    /**
     * 修改当前登录用户的个人资料。
     *
     * @param profile 个人资料参数
     * @return 操作结果
     */
    @RepeatSubmit
    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<Void> updateProfile(@Validated @RequestBody SysUserProfileBo profile) {
        userService.updateUserProfile(BeanCopies.copy(profile, SysUserBo.class));
        return R.ok();
    }

    /**
     * 重置密码
     *
     * @param bo 新旧密码
     * @return 操作结果
     */
    @RepeatSubmit
    @ApiEncrypt
    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    @PutMapping("/updatePwd")
    public R<Void> updatePwd(@Validated @RequestBody SysUserPasswordBo bo) {
        userService.changeOwnPassword(bo.oldPassword(), bo.newPassword());
        return R.ok();
    }

    /**
     * 用户个人信息
     *
     * @param user      用户信息
     * @param roleGroup 用户所属角色组
     * @param postGroup 用户所属岗位组
     */
    public record ProfileVo(ProfileUserVo user, String roleGroup, String postGroup) {
    }

    /**
     * 用户密码修改
     *
     * @param oldPassword 旧密码
     * @param newPassword 新密码
     */
    public record SysUserPasswordBo(
        @NotBlank(message = "旧密码不能为空") String oldPassword,
        @NotBlank(message = "新密码不能为空") String newPassword) {
    }

}
