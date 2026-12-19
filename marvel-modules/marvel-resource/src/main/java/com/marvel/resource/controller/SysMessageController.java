package com.marvel.resource.controller;

import lombok.RequiredArgsConstructor;
import com.marvel.common.core.domain.R;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.common.web.core.BaseController;
import com.marvel.resource.domain.vo.SysMessageBoxVo;
import com.marvel.resource.service.SysMessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 消息记录控制器
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/resource/message")
public class SysMessageController extends BaseController {

    private final SysMessageService messageService;

    /**
     * 查询当前用户消息盒子数据
     *
     * @return 消息盒子数据
     */
    @GetMapping("/box")
    public R<SysMessageBoxVo> getBox() {
        return R.ok(messageService.queryMessageBox(LoginHelper.getUserId()));
    }
}
