package com.marvel.resource.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.marvel.common.core.domain.PageResult;
import com.marvel.common.core.domain.R;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.common.web.core.BaseController;
import com.marvel.resource.domain.AsyncTask;
import com.marvel.resource.service.AsyncTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/resource/task")
public class AsyncTaskController extends BaseController {
    private final AsyncTaskService tasks;

    @GetMapping("/list")
    @SaCheckPermission("monitor:task:list")
    public R<PageResult<AsyncTask>> list(String type, String status, PageQuery page) {
        return R.ok(tasks.list(type, status, page));
    }

    @PostMapping("/{id}/retry")
    @SaCheckPermission("monitor:task:retry")
    public R<Void> retry(@PathVariable String id) {
        tasks.retry(id);
        return R.ok();
    }

    @DeleteMapping("/completed")
    @SaCheckPermission("monitor:task:clean")
    public R<Integer> clean() {
        return R.ok(tasks.clean(System.currentTimeMillis()));
    }
}
