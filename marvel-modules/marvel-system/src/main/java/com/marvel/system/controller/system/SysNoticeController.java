package com.marvel.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.domain.R;
import com.marvel.common.log.annotation.Log;
import com.marvel.common.log.enums.BusinessType;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.redis.annotation.RepeatSubmit;
import com.marvel.common.web.core.BaseController;
import com.marvel.system.domain.bo.SysNoticeBo;
import com.marvel.system.domain.vo.SysNoticeVo;
import com.marvel.system.service.SysNoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 公告 信息操作处理
 *
 * @author Lion Li
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/notice")
public class SysNoticeController extends BaseController {

    private final SysNoticeService noticeService;

    @SaCheckPermission("system:notice:edit")
    @Log(title = "发布通知公告", businessType = BusinessType.UPDATE)
    @PutMapping("/{noticeId}/publish")
    public R<Void> publish(@PathVariable Long noticeId) {
        noticeService.publish(noticeId);
        return R.ok();
    }

    private void checkAudience(SysNoticeBo notice) {
        switch (notice.getNoticeScope()) {
            case DEPT -> StpUtil.checkPermission("system:dept:query");
            case ROLE -> StpUtil.checkPermission("system:role:query");
            case ALL -> { }
        }
    }

    @SaCheckPermission("system:notice:edit")
    @Log(title = "取消发布通知公告", businessType = BusinessType.UPDATE)
    @PutMapping("/{noticeId}/unpublish")
    public R<Void> unpublish(@PathVariable Long noticeId) {
        noticeService.unpublish(noticeId);
        return R.ok();
    }

    /**
     * 分页查询通知公告列表。
     *
     * @param notice    查询条件
     * @param pageQuery 分页参数
     * @return 公告分页结果
     */
    @SaCheckPermission("system:notice:list")
    @GetMapping("/list")
    public R<PageResult<SysNoticeVo>> list(SysNoticeBo notice, PageQuery pageQuery) {
        return R.ok(noticeService.selectPageNoticeList(notice, pageQuery));
    }

    /**
     * 根据通知公告编号获取详细信息
     *
     * @param noticeId 公告ID
     * @return 公告详情
     */
    @SaCheckPermission("system:notice:query")
    @GetMapping(value = "/{noticeId}")
    public R<SysNoticeVo> getInfo(@PathVariable Long noticeId) {
        return R.ok(noticeService.selectNoticeById(noticeId));
    }

    /**
     * 新增通知公告，并向在线用户广播公告摘要。
     *
     * @param notice 公告参数
     * @return 操作结果
     */
    @SaCheckPermission("system:notice:add")
    @Log(title = "通知公告", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody SysNoticeBo notice) {
        checkAudience(notice);
        noticeService.insertNotice(notice);
        return R.ok();
    }

    /**
     * 修改通知公告。
     *
     * @param notice 公告参数
     * @return 操作结果
     */
    @SaCheckPermission("system:notice:edit")
    @Log(title = "通知公告", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody SysNoticeBo notice) {
        checkAudience(notice);
        return toAjax(noticeService.updateNotice(notice));
    }

    /**
     * 删除通知公告
     *
     * @param noticeIds 公告ID串
     * @return 操作结果
     */
    @SaCheckPermission("system:notice:remove")
    @Log(title = "通知公告", businessType = BusinessType.DELETE)
    @DeleteMapping("/{noticeIds}")
    public R<Void> remove(@PathVariable Long[] noticeIds) {
        return toAjax(noticeService.deleteNoticeByIds(noticeIds));
    }
}
