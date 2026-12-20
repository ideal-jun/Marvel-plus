package com.marvel.resource.controller;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.domain.R;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.common.web.core.BaseController;
import com.marvel.resource.domain.vo.SysMessageBoxVo;
import com.marvel.resource.domain.vo.SysMessageCountVo;
import com.marvel.resource.domain.vo.SysMessageVo;
import com.marvel.resource.service.SysMessageService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    @GetMapping("/inbox")
    public R<PageResult<SysMessageVo>> inbox(@RequestParam(defaultValue = "all") String filter,
                                              @RequestParam(required = false) String category,
                                              @RequestParam(defaultValue = "1") int page) {
        return R.ok(messageService.inbox(LoginHelper.getUserId(), category, filter, page));
    }

    @GetMapping("/unread")
    public R<Long> unread() {
        return R.ok(messageService.unread(LoginHelper.getUserId()));
    }

    @GetMapping("/unreadByCategory")
    public R<Map<String, Long>> unreadByCategory() {
        return R.ok(messageService.unreadByCategory(LoginHelper.getUserId()));
    }

    @GetMapping("/summary")
    public R<List<SysMessageCountVo>> summary() {
        return R.ok(messageService.summary(LoginHelper.getUserId()));
    }

    @PutMapping("/clear/{scope}")
    public R<Void> clear(@PathVariable String scope, @RequestParam String filter, @RequestParam long lastId,
                         @RequestParam long total, @RequestParam long unread) {
        messageService.clear(LoginHelper.getUserId(), scope, filter, lastId, total, unread);
        return R.ok();
    }

    @PutMapping("/{id}/read")
    public R<Void> mark(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean hide) {
        messageService.mark(LoginHelper.getUserId(), id, hide);
        return R.ok();
    }

    @PutMapping({"/read-all", "/read-all/{category}"})
    public R<Void> readAll(@PathVariable(required = false) String category) {
        messageService.readAll(LoginHelper.getUserId(), category);
        return R.ok();
    }
}
